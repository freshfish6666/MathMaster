package com.freshfish.mathmaster.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/** Four's hard-mode damage before armor, absorption and other mitigation. */
final class FourDamage {
    static final float RAILGUN = 22, ARMED_RAILGUN = 24;
    static final float PALM = 12, SOUL_KICK = 17, CLAW_TICK = 3.75F;
    static final float STORM_BOLT = 8, PORTAL = 10, ARMED_PORTAL = 12;
    static final float PLASMA_BURST = 30, PLASMA_CHARGE = 12;
    static final float TRIDENT_SWEEP = 18, TRIDENT_WAVE = 16, DISC = 20;
    static final float THRUST = 32, THRUST_AFTER_LIFT = 24, UPPERCUT = 12, SLAM = 24;
    static final float PARRY_FIRST = 8, PARRY_SECOND = 10, PARRY_LAST = 18;
    static final float TEMPEST_LIGHTNING = 12, TEMPEST_BEAM = 16, VOLLEY = 10;
    static final float TRANSFORMATION_PULSE = 2;
    static final int CLAW_HITS = 8, STORM_HITS = 5, PLASMA_CHARGES = 3, TEMPEST_STRIKES = 3, VOLLEY_HITS = 4;

    private FourDamage() {}

    static boolean melee(FourEntity owner, Player target, float hard) {
        return hurt(target, owner.damageSources().mobAttack(owner), hard);
    }

    static boolean hurt(Player target, DamageSource source, float hard) {
        Difficulty difficulty = target.level().getDifficulty();
        if (difficulty == Difficulty.PEACEFUL) return false;
        float scaled = switch (difficulty) {
            case EASY -> hard * .55F;
            case NORMAL -> hard * .75F;
            default -> hard;
        };
        // Mob and mob-projectile sources apply a second difficulty multiplier in Player.hurt.
        if (source.scalesWithDifficulty()) {
            if (difficulty == Difficulty.HARD) scaled /= 1.5F;
            if (difficulty == Difficulty.EASY && scaled > 2F) scaled = (scaled - 1F) * 2F;
        }
        return target.hurt(source, scaled);
    }

    /** One cast, with a separate hit count for each victim. Projectiles share the cast's instance. */
    static final class HitLimit {
        private final Map<UUID, Integer> landed = new HashMap<>();

        boolean available(Player player, int maximum) {
            return landed.getOrDefault(player.getUUID(), 0) < maximum;
        }

        void record(Player player) { landed.merge(player.getUUID(), 1, Integer::sum); }

        void clear() { landed.clear(); }
    }
}
