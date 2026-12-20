package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** An ordinary windup; a released fireball owns its own lifetime and continues through roar. */
final class AlgebraCondemnedFireballSkill {
    static final int WINDUP_TICKS = 40;
    private final AlgebraCondemnedEntity boss;
    private Player target;
    private int elapsed;

    AlgebraCondemnedFireballSkill(AlgebraCondemnedEntity boss) { this.boss = boss; }

    boolean start(Player player) {
        if (!boss.canFlyNormally() || !valid(player)) return false;
        target = player;
        elapsed = 0;
        boss.getNavigation().stop();
        boss.setDeltaMovement(Vec3.ZERO);
        faceTarget();
        boss.syncFireball(boss.level().getGameTime());
        return true;
    }

    private boolean valid(Player player) {
        return BossCombat.valid(boss, player, AlgebraCondemnedEntity.SKILL_TARGET_RADIUS);
    }

    void beforeTick() {
        if (!boss.isChargingFireball()) { if (target != null) cancel(); return; }
        if (!boss.isAlive() || boss.isNoAi() || !boss.isNoGravity() || boss.isPassenger()
                || boss.isRoaring() || !valid(target)) { cancel(); return; }
        boss.setDeltaMovement(Vec3.ZERO);
        faceTarget();
        Vec3 chest = boss.fireballChest();
        float progress = (float)++elapsed / WINDUP_TICKS;
        if (boss.level() instanceof ServerLevel level) {
            double spread = .08 + .35 * progress;
            level.sendParticles(ParticleTypes.FLAME, chest.x, chest.y, chest.z,
                    2 + (int)(16 * progress * progress), spread, spread, spread, .015);
            level.sendParticles(ParticleTypes.SMALL_FLAME, chest.x, chest.y, chest.z,
                    1 + (int)(8 * progress), spread * .5, spread * .5, spread * .5, .005);
        }
    }

    void afterTick() {
        if (!boss.isChargingFireball() || elapsed < WINDUP_TICKS) return;
        if (valid(target) && boss.level() instanceof ServerLevel level) {
            // Release after native AI/travel so the final windup frame stays at the chest origin.
            faceTarget();
            Vec3 chest = boss.fireballChest();
            Vec3 direction = target.getBoundingBox().getCenter().subtract(chest).normalize();
            var projectile = ModEntities.ALGEBRA_FIREBALL.get().create(level);
            if (projectile != null && direction.lengthSqr() > .99) {
                projectile.setOwner(boss);
                // Snapshot the phase at release; later roars/healing never resize an airborne shot.
                projectile.setSecondPhase(boss.isSecondPhase());
                // Entity position is the box bottom; render/collision share the chest center.
                projectile.setPos(chest.subtract(0, projectile.cubeSize() / 2, 0));
                projectile.setDeltaMovement(direction.scale(AlgebraFireballEntity.SPEED));
                projectile.hasImpulse = true;
                if (projectile.loadedAndInside(projectile.getBoundingBox()) && level.addFreshEntity(projectile))
                    AlgebraCondemnedAudio.Cue.FIREBALL_RELEASE.play(boss, chest);
            }
        }
        cancel();
    }

    void faceTarget() {
        if (target == null) return;
        Vec3 direction = target.getBoundingBox().getCenter().subtract(boss.fireballChest());
        if (direction.horizontalDistanceSqr() > 1e-8) {
            float yaw = (float)(Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90;
            boss.setYRot(yaw);
            boss.yBodyRot = boss.yHeadRot = yaw;
        }
        boss.setXRot((float)(-Mth.atan2(direction.y, direction.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    void cancel() {
        if (target == null && !boss.isChargingFireball()) return;
        target = null;
        elapsed = 0;
        boss.syncFireball(Long.MIN_VALUE);
        boss.setDeltaMovement(Vec3.ZERO);
        boss.setXRot(0);
    }
}
