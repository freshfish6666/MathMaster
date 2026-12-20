package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Independent delayed summon alongside the mutually exclusive charge/fireball channel. */
final class AlgebraCondemnedSkills {
    static final double DEMON_BLOCK_RADIUS = 36;
    static final int SUMMON_COOLDOWN = 900, FAILED_RETRY = 20;
    static final int SUMMON_WINDUP = 160;
    static final int CHARGE_COOLDOWN = 240, ORDINARY_GAP = 20;
    static final int FIREBALL_COOLDOWN = 240;
    private static final int INITIAL_CHARGE_COOLDOWN = 80, INITIAL_FIREBALL_COOLDOWN = 120;
    private final AlgebraCondemnedEntity boss;
    private int summonCooldown;
    private int summonRemaining;
    private Player summonTarget;
    private int chargeCooldown = INITIAL_CHARGE_COOLDOWN, ordinaryGap;
    private int fireballCooldown = INITIAL_FIREBALL_COOLDOWN;

    AlgebraCondemnedSkills(AlgebraCondemnedEntity boss) { this.boss = boss; }

    void onChargeCompleted(Player target, int consecutiveCharges) {
        if (!boss.isSecondPhase() || !boss.canFlyNormally()) return;
        // After n completed dives, the next dive has probability 2^-n: 50%, 25%, 12.5%, ...
        if (boss.getRandom().nextDouble() < Math.scalb(1D, -consecutiveCharges)) {
            Player next = boss.pickAttackTarget(p -> p.position().subtract(boss.position()).horizontalDistanceSqr() >= 4);
            if (next != null && boss.startChainedCharge(next, consecutiveCharges + 1)) {
                chargeCooldown = CHARGE_COOLDOWN;
                ordinaryGap = ORDINARY_GAP;
                return;
            }
        }
        if (consecutiveCharges >= 2) boss.startChargeRest();
    }

    void tick() {
        if (summonCooldown > 0) summonCooldown--;
        if (chargeCooldown > 0) chargeCooldown--;
        if (fireballCooldown > 0) fireballCooldown--;
        if (ordinaryGap > 0) ordinaryGap--;
        // This channel advances even during another ordinary windup/dive or an active roar.
        if (boss.level() instanceof ServerLevel level) tickSummon(level);
        if (ordinaryGap > 0 || boss.isRestingAfterCharge() || boss.chargePhase() != 0 || boss.isChargingFireball() || boss.isChargingSentenceServed()
                || !(boss.level() instanceof ServerLevel level)
                || !boss.canFlyNormally()) return;
        Player target = boss.isThirdPhase() ? boss.pickAttackTarget(p ->
                AlgebraCondemnedSentenceServed.contains(boss.sentenceCenter(), p.getBoundingBox())) : null;
        if (target != null && boss.startSentenceServed(target)) { ordinaryGap = ORDINARY_GAP; return; }
        target = chargeCooldown == 0 ? boss.pickAttackTarget(p ->
                p.position().subtract(boss.position()).horizontalDistanceSqr() >= 4) : null;
        if (target != null && boss.startCharge(target)) {
            chargeCooldown = CHARGE_COOLDOWN; ordinaryGap = ORDINARY_GAP;
            return;
        }
        target = fireballCooldown == 0 ? boss.pickAttackTarget(p -> true) : null;
        if (target != null && boss.startFireball(target)) {
            fireballCooldown = FIREBALL_COOLDOWN; ordinaryGap = ORDINARY_GAP;
        }
    }

    private boolean validSummonTarget(Player target) {
        return BossCombat.valid(boss, target, AlgebraCondemnedEntity.SKILL_TARGET_RADIUS);
    }

    private boolean nearbyDemon(ServerLevel level) {
        // All origins count; use current feet positions and recheck at the actual release.
        return !level.getEntitiesOfClass(SkeletonDemonEntity.class,
                boss.getBoundingBox().inflate(DEMON_BLOCK_RADIUS),
                demon -> demon.isAlive() && boss.distanceToSqr(demon)
                        <= DEMON_BLOCK_RADIUS * DEMON_BLOCK_RADIUS).isEmpty();
    }

    private void tickSummon(ServerLevel level) {
        if (!boss.isAlive() || boss.isNoAi() || boss.isPassenger()) { cancelSummon(); return; }
        if (summonTarget != null) {
            if (!validSummonTarget(summonTarget)) { cancelSummon(); return; }
            if (--summonRemaining > 0) return;
            Player target = summonTarget;
            cancelSummon();
            if (!nearbyDemon(level)) summonCooldown = summon(level, target) ? SUMMON_COOLDOWN : FAILED_RETRY;
            return;
        }
        if (summonCooldown == 0 && !boss.isRoaring() && !boss.isRestingAfterCharge() && !nearbyDemon(level)) {
            Player target = boss.pickAttackTarget(p -> true);
            if (target == null) return;
            summonTarget = target;
            summonRemaining = SUMMON_WINDUP;
            AlgebraCondemnedAudio.Cue.SUMMON_WINDUP.play(boss);
        }
    }

    void cancelSummon() { summonTarget = null; summonRemaining = 0; }

    void resetAfterLoad() {
        cancelSummon();
        // Unsaved timers must match a newly loaded entity, including /data on the same object.
        summonCooldown = ordinaryGap = 0;
        chargeCooldown = INITIAL_CHARGE_COOLDOWN;
        fireballCooldown = INITIAL_FIREBALL_COOLDOWN;
    }

    private boolean summon(ServerLevel level, Player target) {
        // Choose the variant at release, including a phase transition during the windup.
        int count = boss.isThirdPhase() ? 2 : 1;
        var summoned = new java.util.ArrayList<SkeletonDemonEntity>(count);
        for (int i = 0; i < count; i++) {
            SkeletonDemonEntity demon = summonOne(level, target, summoned);
            if (demon == null) {
                // A failed second spawn must not leave a partial pair blocking the retry.
                summoned.forEach(SkeletonDemonEntity::discard);
                return false;
            }
            summoned.add(demon);
        }
        AlgebraCondemnedAudio.Cue.SUMMON_RELEASE.play(boss);
        return true;
    }

    private SkeletonDemonEntity summonOne(ServerLevel level, Player target,
            java.util.List<SkeletonDemonEntity> summoned) {
        SkeletonDemonEntity demon = ModEntities.SKELETON_DEMON.get().create(level);
        if (demon == null) return null;
        double start = boss.getRandom().nextDouble() * Math.PI * 2;
        // Try nearby air space without loading chunks, moving blocks or spawning inside terrain.
        for (double height : new double[] {1, 0, 2, -1}) {
            for (int i = 0; i < 12; i++) {
                double angle = start + i * Math.PI / 6;
                Vec3 feet = boss.position().add(Math.cos(angle) * 3, height, Math.sin(angle) * 3);
                demon.setPos(feet);
                var box = demon.getBoundingBox();
                if (summoned.stream().anyMatch(existing -> existing.getBoundingBox().intersects(box))) continue;
                if (box.minY < level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight()
                        || !level.getWorldBorder().isWithinBounds(box)
                        || !level.hasChunksAt(net.minecraft.core.BlockPos.containing(box.minX, box.minY, box.minZ),
                                net.minecraft.core.BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                        || !level.noCollision(demon, box)
                        || !level.getBlockStates(box).allMatch(state -> state.getFluidState().isEmpty())) continue;
                demon.setTarget(target);
                // Constructor equipment/attributes are authoritative; vanilla skeleton randomization
                // must not overwrite this demon's approved bow or combat values.
                return level.addFreshEntity(demon) ? demon : null;
            }
        }
        return null;
    }
}
