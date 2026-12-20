package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import top.theillusivec4.curios.api.CuriosApi;

public final class ValleyTrinkets {
    private static final int OVERLOAD = 10 * 20;
    private static final int COOLDOWN = 90 * 20;
    private static final AttributeModifier SHIELD = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "mechanical_heart"),
            6, AttributeModifier.Operation.ADD_VALUE);

    private ValleyTrinkets() {}

    public static int maskTier(int pollution) {
        return pollution < 1 || pollution >= 300 ? 0 : 1 + pollution / 100;
    }

    /** Called before reconciling potion and equipment effects so the mask and dial share a single grant. */
    static int tick(Player player) {
        long now = player.level().getGameTime();
        long ready = player.hasData(ModAttachments.MECHANICAL_HEART_READY_AT)
                ? player.getData(ModAttachments.MECHANICAL_HEART_READY_AT) : 0;
        if (ready > 0) {
            if (now >= ready - COOLDOWN + OVERLOAD
                    && player.getAttribute(Attributes.MAX_ABSORPTION).removeModifier(SHIELD.id())) {
                // Preserve any absorption still supported by potions or the triangular box.
                player.setAbsorptionAmount(Math.min(player.getAbsorptionAmount(), player.getMaxAbsorption()));
            }
            if (now >= ready) player.removeData(ModAttachments.MECHANICAL_HEART_READY_AT);
        }
        if (!player.isAlive() || player.isSpectator()) return 0;
        var inventory = CuriosApi.getCuriosInventory(player).orElse(null);
        if (inventory == null) return 0;
        var slot = inventory.getStacksHandler("trinkets").orElse(null);
        if (slot == null) return 0;
        var stacks = slot.getStacks();
        int tier = 0;
        boolean heart = false;
        for (int i = 0; i < stacks.getSlots(); i++) {
            var stack = stacks.getStackInSlot(i);
            if (stack.isEmpty() || !inventory.isSlotActive("trinkets", i)) continue;
            if (stack.is(ModItems.FLOWER_MASK.get())) {
                tier = maskTier(player.getData(ModAttachments.DIGITAL_POLLUTION).getValue());
            } else if (stack.is(ModItems.MECHANICAL_HEART.get())) {
                heart = true;
            }
        }
        if (heart && now >= ready && player.getHealth() < player.getMaxHealth() * 0.3F) {
            player.setData(ModAttachments.MECHANICAL_HEART_READY_AT, now + COOLDOWN);
            player.getCooldowns().addCooldown(ModItems.MECHANICAL_HEART.get(), COOLDOWN);
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, OVERLOAD, 1));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, OVERLOAD, 1));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, OVERLOAD, 1));
            // The vanilla effect comes in multiples of four. Isolate exactly six extra points.
            player.getAttribute(Attributes.MAX_ABSORPTION).addOrUpdateTransientModifier(SHIELD);
            player.setAbsorptionAmount(player.getAbsorptionAmount() + (float) SHIELD.amount());
            player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, .65F, .8F);
        }
        return tier;
    }
}
