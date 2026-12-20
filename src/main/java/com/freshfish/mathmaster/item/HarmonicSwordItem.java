package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.init.ModItems;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;

public final class HarmonicSwordItem extends SwordItem {
    public static final int MAX_CHARGE = 1000;
    public static final int MAX_SPECIES = 4;
    private static final String CHARGE = "mathmaster_harmonic_charge";
    private static final String SPECIES = "mathmaster_harmonic_species";
    private static final String TOOLTIP = "tooltip.mathmaster.harmonic_sword.";

    public HarmonicSwordItem(Properties properties) {
        super(Tiers.DIAMOND, properties.attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.4F)));
    }

    private static CustomData data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
    }

    public static ItemStack waveSource(Player player) {
        var weapon = player.getMainHandItem();
        if (weapon.is(ModItems.HARMONIC_SWORD.get())) return weapon;
        var offhand = player.getOffhandItem();
        return offhand.is(ModItems.HARMONIC_SWORD.get())
                && (weapon.is(Tags.Items.MELEE_WEAPON_TOOLS) || weapon.canPerformAction(ItemAbilities.SWORD_SWEEP)
                    || weapon.canPerformAction(ItemAbilities.AXE_DIG))
                ? offhand : ItemStack.EMPTY;
    }

    public static int charge(ItemStack stack) {
        return Math.clamp(data(stack).copyTag().getInt(CHARGE), 0, MAX_CHARGE);
    }

    public static void setCharge(ItemStack stack, int charge) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(CHARGE, Math.clamp(charge, 0, MAX_CHARGE)));
    }

    public static List<ResourceLocation> species(ItemStack stack) {
        var ids = new LinkedHashSet<ResourceLocation>();
        for (var entry : data(stack).copyTag().getList(SPECIES, Tag.TAG_STRING)) {
            var id = ResourceLocation.tryParse(entry.getAsString());
            if (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id)
                    && !id.equals(EntityType.getKey(EntityType.PLAYER))) ids.add(id);
            if (ids.size() == MAX_SPECIES) break;
        }
        return List.copyOf(ids);
    }

    public static boolean record(ItemStack stack, EntityType<?> type) {
        if (!stack.is(ModItems.HARMONIC_SWORD.get()) || type == EntityType.PLAYER) return false;
        var current = species(stack);
        var id = EntityType.getKey(type);
        if (current.size() >= MAX_SPECIES || current.contains(id)) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            var entries = new ListTag();
            for (var existing : current) entries.add(StringTag.valueOf(existing.toString()));
            entries.add(StringTag.valueOf(id.toString()));
            data.put(SPECIES, entries);
        });
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || species(stack).isEmpty()) return super.use(level, player, hand);
        if (!level.isClientSide) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(SPECIES));
            player.getInventory().setChanged();
            player.displayClientMessage(Component.translatable(TOOLTIP + "cleared"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(TOOLTIP + "attack").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(TOOLTIP + "block_tap").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(TOOLTIP + "offhand").withStyle(ChatFormatting.GRAY));
        int charge = charge(stack);
        lines.add(Component.translatable(TOOLTIP + "charge", charge, MAX_CHARGE)
                .withStyle(charge == MAX_CHARGE ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        var species = species(stack);
        lines.add(Component.translatable(TOOLTIP + "species", species.size(), MAX_SPECIES).withStyle(ChatFormatting.GRAY));
        for (var id : species) lines.add(Component.literal("  ").append(BuiltInRegistries.ENTITY_TYPE.get(id).getDescription())
                .withStyle(ChatFormatting.DARK_AQUA));
        if (!species.isEmpty()) lines.add(Component.translatable(TOOLTIP + "clear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
