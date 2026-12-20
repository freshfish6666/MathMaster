package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModMobEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Source ownership and damage rules for Four's Arc Mark. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class FourArcMark {
    private static final int DURATION = 15 * 20;
    private static final int MAX_STACKS = 2;
    private static final float BONUS_PER_STACK = .15F;

    private FourArcMark() {}

    static boolean hurtEnergy(FourEntity owner, Player target, DamageSource source, float amount) {
        return FourDamage.hurt(target, source, energyDamage(owner, target, amount));
    }

    static boolean palm(FourEntity owner, Player target, DamageSource source, float amount) {
        return hurtAndMark(owner, target, source, amount, MAX_STACKS);
    }

    static void plasmaBurst(FourEntity owner, Player target, float amount) {
        hurtAndMark(owner, target, owner.damageSources().mobAttack(owner), energyDamage(owner, target, amount), 1);
    }

    static boolean parryFinisher(FourEntity owner, Player target, float amount) {
        return hurtAndMark(owner, target, owner.damageSources().mobAttack(owner), amount, 1);
    }

    private static float energyDamage(FourEntity owner, Player target, float amount) {
        var effect = target.getEffect(ModMobEffects.ARC_MARK);
        if (effect == null || !target.hasData(ModAttachments.ARC_MARK_SOURCE)
                || !owner.getUUID().equals(target.getData(ModAttachments.ARC_MARK_SOURCE))) return amount;
        int stacks = Math.clamp(effect.getAmplifier(), 0, MAX_STACKS - 1) + 1;
        return amount * (1F + stacks * BONUS_PER_STACK);
    }

    private static boolean hurtAndMark(FourEntity owner, Player target, DamageSource source, float amount, int stacks) {
        float health = target.getHealth();
        float absorption = target.getAbsorptionAmount();
        boolean hit = FourDamage.hurt(target, source, amount);
        if (hit && target.isAlive() && (target.getHealth() < health || target.getAbsorptionAmount() < absorption)) {
            apply(owner, target, stacks);
        }
        return hit;
    }

    private static void apply(FourEntity owner, Player target, int stacks) {
        var current = target.getEffect(ModMobEffects.ARC_MARK);
        int amplifier = stacks - 1;
        if (current != null && current.getAmplifier() > amplifier) return;
        var next = new MobEffectInstance(ModMobEffects.ARC_MARK, DURATION, amplifier, false, false, true);
        // Replace the effect as a unit so a weaker mark never reappears when a stronger one expires.
        target.forceAddEffect(next, owner);
        if (target.getEffect(ModMobEffects.ARC_MARK) == next) target.setData(ModAttachments.ARC_MARK_SOURCE, owner.getUUID());
    }

    @SubscribeEvent
    public static void afterPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.hasData(ModAttachments.ARC_MARK_SOURCE)
                && !player.hasEffect(ModMobEffects.ARC_MARK)) {
            player.removeData(ModAttachments.ARC_MARK_SOURCE);
        }
    }
}
