package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.reward.SteveRewardData;
import java.util.HashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.event.CurioCanEquipEvent;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

/** Enforce actual equipment uniqueness, rather than merely suppressing stacked effects. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class AccessoryRules {
    private static final AttributeModifier FOUR_POWER_SLOT = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_power_trinket"),
            1, AttributeModifier.Operation.ADD_VALUE);
    private static final AttributeModifier STEVE_POWER_SLOT = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "steve_power_trinket"),
            1, AttributeModifier.Operation.ADD_VALUE);

    private AccessoryRules() {}

    public static void syncPowerSlots(ServerPlayer player) {
        CuriosApi.getCuriosInventory(player).ifPresent(inventory -> syncPowerSlots(player, inventory));
    }

    private static void syncPowerSlots(ServerPlayer player, ICuriosItemHandler inventory) {
        var slots = inventory.getCurios().get("trinkets");
        if (slots == null) return;
        boolean changed = syncSlot(slots, FOUR_POWER_SLOT, player.getExistingData(ModAttachments.FOUR_POWER).orElse(false));
        changed |= syncSlot(slots, STEVE_POWER_SLOT, SteveRewardData.hasAbsorbed(player));
        if (changed) slots.update();
    }

    private static boolean syncSlot(ICurioStacksHandler slots, AttributeModifier modifier, boolean unlocked) {
        if (unlocked == slots.getModifiers().containsKey(modifier.id())) return false;
        // Store the extra capacity with the Curios inventory so equipped items survive a reload.
        if (unlocked) slots.addPermanentModifier(modifier);
        else slots.removeModifier(modifier.id());
        return true;
    }

    private static boolean ours(ItemStack stack) {
        return !stack.isEmpty() && MathMaster.MODID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void equip(CurioCanEquipEvent event) {
        if (!ours(event.getStack())) return;
        var context = event.getSlotContext();
        CuriosApi.getCuriosInventory(context.entity()).ifPresent(h -> {
            for (var entry : h.getCurios().entrySet()) {
                for (boolean cosmetic : new boolean[] {false, true}) {
                    var stacks = cosmetic ? entry.getValue().getCosmeticStacks() : entry.getValue().getStacks();
                    for (int i = 0; i < stacks.getSlots(); i++) {
                        if (entry.getKey().equals(context.identifier()) && i == context.index() && cosmetic == context.cosmetic()) continue;
                        if (stacks.getStackInSlot(i).is(event.getStack().getItem())) { event.setEquipResult(TriState.FALSE); return; }
                    }
                }
            }
        });
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        CuriosApi.getCuriosInventory(player).ifPresent(h -> {
            // Old saves and fresh player clones may already have the power without the slot.
            syncPowerSlots(player, h);
            var seen = new HashSet<Item>(); boolean returned = false;
            // Functional slots win over cosmetic slots; deterministic order across reloads.
            for (boolean cosmetic : new boolean[] {false, true}) for (String key : h.getCurios().keySet().stream().sorted().toList()) {
                var slots = h.getCurios().get(key);
                var stacks = cosmetic ? slots.getCosmeticStacks() : slots.getStacks();
                for (int i = 0; i < stacks.getSlots(); i++) {
                    ItemStack stack = stacks.getStackInSlot(i);
                    if (!ours(stack)) continue;
                    if (!seen.add(stack.getItem())) {
                        player.getData(ModAttachments.ACCESSORY_RETURNS).add(stack);
                        stacks.setStackInSlot(i, ItemStack.EMPTY); returned = true;
                    } else if (stack.getCount() > 1) {
                        player.getData(ModAttachments.ACCESSORY_RETURNS).add(stack.copyWithCount(stack.getCount() - 1));
                        stacks.setStackInSlot(i, stack.copyWithCount(1)); returned = true;
                    }
                }
            }
            if (returned) player.displayClientMessage(Component.translatable("message.mathmaster.accessory.returned"), true);
        });
        if (player.hasData(ModAttachments.ACCESSORY_RETURNS)) player.getData(ModAttachments.ACCESSORY_RETURNS).deliver(player);
    }
}
