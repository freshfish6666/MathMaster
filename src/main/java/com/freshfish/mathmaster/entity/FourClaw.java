package com.freshfish.mathmaster.entity;

import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A swept close-range strike followed by a server-driven lift and release. */
public final class FourClaw {
    public static final int WINDUP = 30, SWEEP = 5, HOLD = 80, RECOVERY = 10;
    public static final int WINDUP_STAGE = 1, SWEEP_STAGE = 2, HOLD_STAGE = 3, RECOVERY_STAGE = 4;
    public static final double REACH = 3.5;
    private static final int COOLDOWN = 240, RECENTER_INTERVAL = 5;
    private static final float HALF_SWEEP = 50;
    private static final double LIFT = 2, GRIP_RADIUS = 7;

    private final FourEntity owner;
    private Player aim;
    private ServerPlayer victim;
    private Vec3 gripFeet;
    private int stage;
    private int age;
    private int cooldown;
    private int landedDamage;
    private boolean right;
    private float yaw;

    FourClaw(FourEntity owner) { this.owner = owner; }

    private boolean available(Player target) {
        return target instanceof ServerPlayer player && !FourSoulLock.controlled(player)
                && Math.abs(player.getY() - owner.getY()) <= 1.5
                && player.position().subtract(owner.position()).horizontalDistanceSqr() <= REACH * REACH;
    }

    float weight(Player target, boolean rightBusy, boolean leftBusy) {
        return stage == 0 && cooldown == 0 && !(rightBusy && leftBusy) && available(target) ? 4.5F : 0;
    }

    boolean start(Player target, boolean rightBusy, boolean leftBusy) {
        if (!owner.canStartDuelAction() || weight(target, rightBusy, leftBusy) == 0) return false;
        right = leftBusy || !rightBusy && owner.getRandom().nextBoolean();
        aim = target;
        landedDamage = 0;
        yaw = heading(target.position().subtract(owner.position()), owner.getYRot());
        owner.stopForDuelMotion();
        face();
        enter(WINDUP_STAGE);
        owner.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.05F, .66F);
        return true;
    }

    boolean tick() {
        if (cooldown > 0 && stage == 0) cooldown = Math.max(0, cooldown - owner.attackCooldownStep());
        if (stage == 0) return false;
        if (!owner.canDuel() || ((stage == WINDUP_STAGE || stage == SWEEP_STAGE) && !owner.hasCombatSupport())) {
            cancel();
            return false;
        }
        owner.setDeltaMovement(0, owner.getDeltaMovement().y, 0);
        ++age;
        switch (stage) {
            case WINDUP_STAGE -> {
                if (age <= WINDUP - 5 && BossCombat.valid(owner, aim, 8)) {
                    yaw = Mth.approachDegrees(yaw, heading(aim.position().subtract(owner.position()), yaw), 16);
                }
                face();
                if (age >= WINDUP) {
                    enter(SWEEP_STAGE);
                    owner.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.18F, .64F);
                }
            }
            case SWEEP_STAGE -> {
                ServerPlayer hit = firstInSweep();
                if (hit != null && FourSoulLock.grip(hit, owner)) {
                    victim = hit;
                    gripFeet = hit.position();
                    hit.setDeltaMovement(Vec3.ZERO);
                    FourSoulLock.syncGrip(hit, owner, true);
                    enter(HOLD_STAGE);
                    owner.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, .65F, 1.6F);
                } else if (age >= SWEEP) enter(RECOVERY_STAGE);
            }
            case HOLD_STAGE -> hold();
            case RECOVERY_STAGE -> {
                if (age >= RECOVERY) {
                    cancel();
                    return false;
                }
            }
            default -> throw new IllegalStateException("Unexpected claw stage " + stage);
        }
        publish();
        return true;
    }

    public static float sweepYaw(float aimYaw, boolean right, float progress) {
        return aimYaw + (right ? 1 : -1) * Mth.lerp(Mth.clamp(progress, 0, 1), HALF_SWEEP, -HALF_SWEEP);
    }

    public static float sweepPitch(float progress) {
        return Mth.lerp(Mth.clamp(progress, 0, 1), -18, 0);
    }

    public static Vec3 sweepOrigin(Vec3 feet) { return feet.add(0, 1.52, 0); }

    public static float lift(float progress) {
        float t = Mth.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private ServerPlayer firstInSweep() {
        Vec3 origin = sweepOrigin(owner.position());
        float previous = sweepYaw(yaw, right, (age - 1F) / SWEEP);
        float current = sweepYaw(yaw, right, age / (float) SWEEP);
        var candidates = owner.level().getEntitiesOfClass(ServerPlayer.class,
                new AABB(origin, origin).inflate(REACH + .5, 2, REACH + .5),
                player -> BossCombat.valid(owner, player, REACH + 1) && !FourSoulLock.controlled(player));
        for (int sample = 0; sample <= 4; sample++) {
            Vec3 axis = Vec3.directionFromRotation(0, Mth.rotLerp(sample / 4F, previous, current));
            Vec3 end = FourRailgunPath.straightEnd(owner, origin, origin.add(axis.scale(REACH)));
            ServerPlayer first = candidates.stream().filter(player -> contact(origin, end, player))
                    .min(Comparator.comparingDouble(player -> player.distanceToSqr(owner))).orElse(null);
            if (first != null) return first;
        }
        return null;
    }

    private boolean contact(Vec3 origin, Vec3 end, ServerPlayer player) {
        AABB body = player.getBoundingBox();
        Vec3 focus = body.getCenter();
        if (focus.subtract(origin).horizontalDistanceSqr() > REACH * REACH) return false;
        AABB sweepBox = body.inflate(.28, .72, .28);
        return (sweepBox.contains(origin) || sweepBox.clip(origin, end).isPresent())
                && FourRailgunPath.straightEnd(owner, origin, focus).distanceToSqr(focus) < 1e-5;
    }

    private void hold() {
        if (!BossCombat.valid(owner, victim, GRIP_RADIUS) || !FourSoulLock.gripped(victim)) {
            release(Vec3.ZERO);
            enter(RECOVERY_STAGE);
            return;
        }
        yaw = heading(victim.position().subtract(owner.position()), yaw);
        face();
        moveVictim(gripFeet.add(0, LIFT * lift(age / (float) HOLD), 0));
        Vec3 origin = sweepOrigin(owner.position());
        Vec3 center = victim.getBoundingBox().getCenter();
        if (FourRailgunPath.straightEnd(owner, origin, center).distanceToSqr(center) > 1e-5) {
            release(Vec3.ZERO);
            enter(RECOVERY_STAGE);
            return;
        }
        if (landedDamage < FourDamage.CLAW_HITS
                && FourArcMark.hurtEnergy(owner, victim, owner.damageSources().mobAttack(owner), FourDamage.CLAW_TICK)) {
            landedDamage++;
        }
        if (age % 20 == 0) owner.heal(owner.getMaxHealth() * .01F);
        if (age % 10 == 1) {
            owner.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, .42F, 1.8F);
        }
        if (age >= HOLD || !victim.isAlive()) {
            Vec3 direction = victim.position().subtract(owner.position()).multiply(1, 0, 1).normalize();
            if (direction.lengthSqr() < .1) direction = Vec3.directionFromRotation(0, yaw);
            release(direction.scale(.95).add(0, .24, 0));
            enter(RECOVERY_STAGE);
        } else FourSoulLock.syncGrip(victim, owner, age % RECENTER_INTERVAL == 0);
    }

    private void moveVictim(Vec3 desired) {
        Vec3 step = desired.subtract(victim.position());
        AABB swept = victim.getBoundingBox().expandTowards(step);
        if (owner.level().hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                && owner.level().getWorldBorder().isWithinBounds(swept)) {
            victim.move(MoverType.SELF, step);
        }
        victim.setDeltaMovement(Vec3.ZERO);
        victim.resetFallDistance();
    }

    private void release(Vec3 velocity) {
        if (victim == null) return;
        FourSoulLock.releaseGrip(victim, owner, velocity);
        victim = null;
        gripFeet = null;
    }

    void cancel() {
        if (stage == 0) return;
        release(Vec3.ZERO);
        aim = null;
        cooldown = COOLDOWN;
        enter(0);
    }

    private void enter(int next) {
        stage = next;
        age = 0;
        publish();
    }

    private void publish() {
        owner.setClaw(stage, age, right, yaw, victim == null ? 0 : victim.getId());
    }

    private void face() {
        if (owner.isRailgunBracing()) return;
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
        owner.setXRot(0);
    }

    private static float heading(Vec3 offset, float fallback) {
        return offset.horizontalDistanceSqr() < 1e-5 ? fallback : (float) Math.toDegrees(Math.atan2(-offset.x, offset.z));
    }
}
