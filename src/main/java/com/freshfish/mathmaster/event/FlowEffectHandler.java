package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.dimension.CelestialDial;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.init.ModMobEffects;
import com.freshfish.mathmaster.item.PrimeArmorItem;
import com.freshfish.mathmaster.mixin.PollutionEffectAccess;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class FlowEffectHandler {
    private static final int GRANTED_EFFECT_DURATION_TICKS = 10;
    private static final int REFRESH_THRESHOLD_TICKS = 5;
    // NeoForge persists cures with the effect. An ordinary potion with the same duration and
    // particle flags must never be mistaken for an equipment grant after a save and reload.
    private static final EffectCure UNEQUIP = EffectCure.get("mathmaster:unequip");
    private static final EffectCure DIAL_OFF = EffectCure.get("mathmaster:celestial_dial_off");

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;
        int phase = CelestialDial.equippedPhase(player);
        int mask = ValleyTrinkets.tick(player);
        updateGrant(player, MobEffects.DIG_SPEED, mask == 1 ? 1 : 0, 0);
        updateGrant(player, MobEffects.MOVEMENT_SPEED, mask == 2 ? 1 : 0, 0);
        updateDefenses(player, mask, MannequinJoint.tick(player, mask));
        updateGrant(player, MobEffects.DAMAGE_BOOST, mask >= 2 ? mask : 0, phase == CelestialDial.SUN ? 1 : 0);
        updateGrant(player, ModMobEffects.FLOW, equipmentFlow(player), phase == CelestialDial.MOON ? 2 : 0);
        var flow = player.getEffect(ModMobEffects.FLOW);
        updateGrant(player, ModMobEffects.MENTAL_RAMPAGE, level(flow) / 5, 0);
    }

    static void updateDefenses(Player player, int mask, boolean still) {
        updateGrant(player, MobEffects.DAMAGE_RESISTANCE, still ? 2 : mask == 3 ? 1 : 0, 0);
        updateGrant(player, MobEffects.MOVEMENT_SLOWDOWN, still ? 2 : 0, 0);
    }

    @SubscribeEvent
    public void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity livingEntity
                && !(livingEntity instanceof Player) && !livingEntity.level().isClientSide()) {
            updateGrant(livingEntity, ModMobEffects.FLOW, equipmentFlow(livingEntity), 0);
        }
    }

    private static int equipmentFlow(LivingEntity entity) {
        int heldToolCount = (isLingxuTool(entity.getMainHandItem()) ? 1 : 0)
                + (isLingxuTool(entity.getOffhandItem()) ? 1 : 0);
        int grantedLevel = heldToolCount;
        if (entity instanceof Player player) {
            int lingxu = countLingxuArmor(player);
            int prime = PrimeArmorItem.wornPieces(player);
            grantedLevel += lingxu + (lingxu == 4 ? 1 : 0) + 2 * prime + (prime == 4 ? 2 : 0);
        }
        return grantedLevel;
    }

    private static int level(MobEffectInstance effect) {
        return effect == null ? 0 : effect.getAmplifier() + 1;
    }

    private static boolean granted(MobEffectInstance effect) {
        return effect != null && (effect.getCures().contains(UNEQUIP) || effect.getCures().contains(DIAL_OFF));
    }

    private static MobEffectInstance external(MobEffectInstance effect) {
        // Vanilla ticks the entire hidden chain, including effects that expire while hidden.
        while (effect != null && (granted(effect) || effect.endsWithin(0))) {
            effect = ((PollutionEffectAccess) (Object) effect).mathmaster$getHiddenEffect();
        }
        return effect;
    }

    private static MobEffectInstance grant(Holder<MobEffect> type, int desired, int bonus, MobEffectInstance external) {
        var result = new MobEffectInstance(type, GRANTED_EFFECT_DURATION_TICKS, desired - 1, true, false, true, external);
        result.getCures().add(bonus == 0 ? UNEQUIP : DIAL_OFF);
        return result;
    }

    private static void updateGrant(LivingEntity entity, Holder<MobEffect> type, int minimum, int bonus) {
        var current = entity.getEffect(type);
        if (minimum == 0 && bonus == 0 && !granted(current)) return;
        var external = external(current);
        int desired = Math.min(256, Math.max(minimum, level(external)) + bonus);
        if (desired == level(external)) {
            if (current == external) return;
            if (external == null) entity.removeEffect(type);
            else entity.forceAddEffect(external, null);
        } else if (!granted(current) || level(current) != desired || current.getDuration() <= REFRESH_THRESHOLD_TICKS
                || current.getCures().contains(DIAL_OFF) != (bonus > 0)) {
            entity.forceAddEffect(grant(type, desired, bonus, external), null);
        }
    }

    /** A newly consumed potion merges with the underlying potion, never the boosted display level. */
    public static boolean mergeExternal(MobEffectInstance current, MobEffectInstance added) {
        if (!granted(current) || granted(added) || !added.is(current.getEffect())) return false;
        var external = external(current);
        if (external == null) external = added;
        else external.update(added);
        int bonus = current.getCures().contains(DIAL_OFF) ? (current.is(ModMobEffects.FLOW) ? 2 : 1) : 0;
        int desired = Math.min(256, Math.max(level(current), level(external) + bonus));
        var combined = desired == level(external) ? external : grant(current.getEffect(), desired, bonus, external);
        var access = (PollutionEffectAccess) (Object) current;
        access.mathmaster$setDetailsFrom(combined);
        access.mathmaster$setHiddenEffect(((PollutionEffectAccess) (Object) combined).mathmaster$getHiddenEffect());
        return true;
    }

    private static int countLingxuArmor(LivingEntity entity) {
        int count = 0;
        count += entity.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.LINGXU_HELMET.get()) ? 1 : 0;
        count += entity.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.LINGXU_CHESTPLATE.get()) ? 1 : 0;
        count += entity.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.LINGXU_LEGGINGS.get()) ? 1 : 0;
        count += entity.getItemBySlot(EquipmentSlot.FEET).is(ModItems.LINGXU_BOOTS.get()) ? 1 : 0;
        return count;
    }

    private static boolean isLingxuTool(ItemStack stack) {
        return stack.is(ModItems.LINGXU_SWORD.get())
                || stack.is(ModItems.LINGXU_PICKAXE.get())
                || stack.is(ModItems.LINGXU_AXE.get())
                || stack.is(ModItems.LINGXU_SHOVEL.get())
                || stack.is(ModItems.LINGXU_HOE.get());
    }
}
