package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/** Owns the pause between the first-form health threshold and the armed model swap. */
public final class FourTransformation {
    public static final int LEAP = 1, COLUMN = 2, REVEAL = 3;
    static final int STRIDE = 128;
    public static final int COLUMN_TICKS = 80, REVEAL_TICKS = 8;
    public static final double SHAKE_RANGE = 32;
    private static final int MAX_LEAP_TICKS = 24;
    private static final int FIRST_PULSE = 5, PULSE_INTERVAL = 10;
    private static final double PULSE_RADIUS = 8;
    private static final double PULSE_PUSH = .64, PULSE_LIFT = .16;

    private final FourEntity owner;
    private final FourDuel duel;
    private int stage;
    private int frame;

    FourTransformation(FourEntity owner, FourDuel duel) {
        this.owner = owner;
        this.duel = duel;
    }

    void start(LivingEntity attacker) {
        enter(LEAP);
        owner.stopForTransformation();
        duel.stopForTransition();
        FourSoulLock.releaseSouls(owner);
        discardAttacks();
        Player focus = attacker instanceof Player player && BossCombat.valid(owner, player, FourDuel.TARGET_RANGE + 8)
                ? player : owner.level().players().stream()
                .filter(player -> BossCombat.valid(owner, player, FourDuel.TARGET_RANGE))
                .min(Comparator.comparingDouble(owner::distanceToSqr)).orElse(null);
        duel.startTransitionLeap(focus);
        if (owner.hasCombatSupport() && owner.duelMotion() != FourDuel.LEAP_PLANT) startColumn();
    }

    void tick() {
        if (stage == 0) return;
        if (!owner.isAlive()) {
            enter(0);
            return;
        }
        ++frame;
        if (stage == LEAP) {
            if (frame >= MAX_LEAP_TICKS) duel.finishTransitionLeap();
            if (!duel.tickTransitionLeap()) startColumn();
        } else {
            owner.setDeltaMovement(Vec3.ZERO);
            if (stage == COLUMN && frame >= COLUMN_TICKS) {
                owner.finishArming();
                enter(REVEAL);
                owner.playSkillSound(ModSounds.FOUR_COLUMN_REVEAL.get(), 2F);
            } else if (stage == COLUMN && frame >= FIRST_PULSE && (frame - FIRST_PULSE) % PULSE_INTERVAL == 0) {
                pulseColumn();
            } else if (stage == REVEAL && frame >= REVEAL_TICKS) {
                enter(0);
            }
        }
        publish();
    }

    private void startColumn() {
        duel.finishTransitionLeap();
        owner.setDeltaMovement(Vec3.ZERO);
        owner.resetFallDistance();
        enter(COLUMN);
        owner.playSkillSound(ModSounds.FOUR_COLUMN_START.get(), 1.55F);
    }

    private void pulseColumn() {
        owner.playSkillSound(ModSounds.FOUR_COLUMN_PULSE.get(), .75F);
        Vec3 center = owner.position();
        for (Player player : owner.level().getEntitiesOfClass(Player.class, owner.getBoundingBox().inflate(PULSE_RADIUS),
                target -> BossCombat.valid(owner, target, PULSE_RADIUS))) {
            Vec3 motion = player.getDeltaMovement();
            if (!FourDamage.melee(owner, player, FourDamage.TRANSFORMATION_PULSE) || !player.isAlive()) continue;
            Vec3 away = player.position().subtract(center).multiply(1, 0, 1).normalize();
            if (away.lengthSqr() == 0) away = Vec3.directionFromRotation(0, owner.getYRot());
            double force = 1 - player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            double lift = player.onGround() ? PULSE_LIFT * force : 0;
            player.setDeltaMovement(motion.add(away.scale(PULSE_PUSH * force)).add(0, lift, 0));
            player.hurtMarked = true;
        }
    }

    private void discardAttacks() {
        if (!(owner.level() instanceof ServerLevel level)) return;
        var attacks = new ArrayList<Projectile>();
        level.getEntities(EntityTypeTest.forClass(Projectile.class),
                shot -> (shot instanceof FourStormBolt || shot instanceof FourPlasmaCharge) && shot.getOwner() == owner,
                attacks);
        attacks.forEach(Projectile::discard);
    }

    private void enter(int next) {
        stage = next;
        frame = 0;
        publish();
    }

    private void publish() { owner.setTransformationFrame(stage * STRIDE + frame); }
}
