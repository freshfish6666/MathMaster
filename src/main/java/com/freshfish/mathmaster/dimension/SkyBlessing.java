package com.freshfish.mathmaster.dimension;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** Only visit loaded entities, sampling the existing height map rather than the terrain. */
enum SkyBlessing {
    SUN, MOON, CRIMSON;

    private static final int DURATION = 1200;

    void apply(ServerLevel level, List<ServerPlayer> players) {
        apply(level, players, DURATION);
    }

    static void crimsonPulse(ServerLevel level, List<ServerPlayer> players, int age) {
        if (CrimsonMoon.active(age) && (age - CrimsonMoon.START) % 20 == 0) {
            // A small overlap prevents the effect expiring and reapplying every second.
            CRIMSON.apply(level, players, Math.min(24, CrimsonMoon.END - age));
        }
    }

    private void apply(ServerLevel level, List<ServerPlayer> players, int duration) {
        for (var entity : level.getAllEntities()) {
            if (entity instanceof LivingEntity living && !(living instanceof ServerPlayer)) grant(level, living, duration);
        }
        for (var player : players) {
            if (grant(level, player, duration) && this == SUN) {
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.WEATHER, .85F, .8F);
            }
        }
    }

    private boolean grant(ServerLevel level, LivingEntity living, int duration) {
        if (living.level() != level || !living.isAlive() || living.isSpectator()) return false;
        int surface = ZenithEvents.surfaceY(level, living);
        if (living.getEyeY() < surface) return false;
        // A normal jump in lunar gravity should not miss the wave. The Sun's Blessing still requires contact.
        if (!living.onGround() && (this == SUN || living.getY() - surface > (this == MOON ? 2 : 3))) return false;
        if (this == MOON) give(living, MobEffects.NIGHT_VISION, duration, 0);
        if (this != SUN) give(living, MobEffects.MOVEMENT_SPEED, duration, this == CRIMSON ? 1 : 0);
        if (this != MOON) give(living, MobEffects.DAMAGE_BOOST, duration, this == CRIMSON ? 1 : 0);
        return true;
    }

    private static void give(LivingEntity living, Holder<MobEffect> effect, int duration, int amplifier) {
        var current = living.getEffect(effect);
        if (current == null || current.getAmplifier() < amplifier || current.endsWithin(duration - 1)) {
            // Vanilla queues a weaker effect behind a shorter, stronger one and counts both down.
            living.addEffect(new MobEffectInstance(effect, duration, amplifier, current != null && current.isAmbient(),
                    current == null || current.isVisible(), current == null || current.showIcon()));
        }
    }
}
