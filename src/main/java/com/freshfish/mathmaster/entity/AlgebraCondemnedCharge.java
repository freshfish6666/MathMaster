package com.freshfish.mathmaster.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Tracks during the first windup window, then commits to the telegraphed dive. */
public final class AlgebraCondemnedCharge {
    public static final int WINDUP_TICKS = 40;
    public static final int TRACKING_TICKS = 30;
    public static final double HORIZONTAL_SPEED = .75;
    public static final double OVERSHOOT_DISTANCE = 8;
    private final AlgebraCondemnedEntity boss;
    private Player target;
    private Path path;
    private int elapsed;
    private int consecutiveCharges;

    AlgebraCondemnedCharge(AlgebraCondemnedEntity boss) { this.boss = boss; }

    boolean start(Player player) {
        return start(player, 1);
    }

    boolean start(Player player, int consecutiveCharges) {
        if (!boss.canFlyNormally() || !valid(player)) return false;
        Vec3 offset = player.position().subtract(boss.position());
        double distance = offset.horizontalDistance();
        if (distance < 2) return false;
        path = aim(player, boss.position(), boss.level().getGameTime());
        if (path == null) return false;
        elapsed = 0; target = player;
        this.consecutiveCharges = consecutiveCharges;
        boss.getNavigation().stop(); boss.setDeltaMovement(Vec3.ZERO);
        boss.syncCharge(path.tag(1)); face(Vec3.ZERO);
        return true;
    }

    private Path aim(Player player, Vec3 origin, long start) {
        Vec3 offset = player.position().subtract(origin);
        double distance = offset.horizontalDistance();
        // Directly overhead/below has no horizontal heading; retain the last valid warning.
        if (distance < 1e-4) return null;
        // Stop eight horizontal blocks beyond the tracked target; no minimum may extend that tail.
        double length = distance + OVERSHOOT_DISTANCE;
        double fraction = Mth.clamp(distance / length, 1e-4, 1 - 1e-4);
        double depth = Mth.clamp((origin.y - player.getY()) / (4 * fraction * (1 - fraction)), 1, 8);
        depth = Math.min(depth, origin.y - boss.level().getMinBuildHeight() - .1);
        if (depth <= 0) return null;
        return new Path(origin, new Vec3(offset.x / distance, 0, offset.z / distance),
                length, depth, (int)Math.ceil(length / HORIZONTAL_SPEED), start);
    }

    void beforeTick() {
        if (path == null) return;
        if (!boss.isAlive() || boss.isNoAi() || boss.isPassenger() || !boss.isNoGravity()
                || boss.isRoaring() || (boss.chargePhase() == 1 && !valid(target))) { cancel(); return; }
        elapsed++;
        if (elapsed <= TRACKING_TICKS) {
            Path updated = aim(target, path.origin(), path.start());
            if (updated != null && !updated.equals(path)) {
                path = updated;
                // Same existing snapshot/field layout; clients draw the authoritative live warning.
                boss.syncCharge(path.tag(1));
            }
        }
        if (elapsed < WINDUP_TICKS) { boss.setDeltaMovement(Vec3.ZERO); face(Vec3.ZERO); return; }
        if (elapsed == WINDUP_TICKS) {
            boss.syncCharge(path.tag(2));
            AlgebraCondemnedAudio.Cue.CHARGE_RELEASE.play(boss);
        }
        int step = elapsed - WINDUP_TICKS + 1;
        if (step > path.ticks()) {
            Player completedTarget = target;
            int completedCount = consecutiveCharges;
            cancel();
            // Only a completed dive can chain; interruptions use cancel() without this callback.
            boss.onChargeCompleted(completedTarget, completedCount);
            return;
        }
        Vec3 velocity = path.point(step / (double)path.ticks()).subtract(boss.position());
        AABB swept = boss.getBoundingBox().expandTowards(velocity);
        if (!AlgebraCondemnedTerrain.loadedAndInside(boss, swept)) { cancel(); return; }
        // A protected ordinary wall must stop the attack instead of accumulating a teleport-sized
        // catch-up displacement on the next tick. Immune blocks are filtered by the collision mixin.
        if (boss.position().distanceToSqr(path.point((step - 1) / (double)path.ticks())) > .0025) { cancel(); return; }
        boss.setDeltaMovement(velocity); face(velocity);
    }

    void afterMove(Vec3 intended, Vec3 actual) {
        if (path != null && boss.chargePhase() == 2 && actual.subtract(intended).lengthSqr() > 1e-6) cancel();
    }
    void orientForTravel() { if (path != null) face(boss.getDeltaMovement()); }
    void cancel() {
        if (path == null) return;
        path = null; target = null; elapsed = 0; consecutiveCharges = 0;
        boss.syncCharge(new CompoundTag()); boss.setDeltaMovement(Vec3.ZERO); boss.setXRot(0);
    }
    private boolean valid(Player player) {
        return BossCombat.valid(boss, player, AlgebraCondemnedEntity.FLIGHT_RELEASE_RADIUS);
    }
    private void face(Vec3 velocity) {
        float yaw = (float)Math.toDegrees(Math.atan2(-path.direction().x, path.direction().z));
        boss.setYRot(yaw); boss.yBodyRot = yaw; boss.setYHeadRot(yaw);
        boss.setXRot((float)-Math.toDegrees(Math.atan2(velocity.y, Math.max(.01, velocity.horizontalDistance()))));
    }

    /** Server motion and client warning use this same parabola; endpoints share the starting height. */
    public record Path(Vec3 origin, Vec3 direction, double length, double depth, int ticks, long start) {
        public Vec3 point(double progress) {
            double t = Mth.clamp(progress, 0, 1);
            return origin.add(direction.scale(length * t)).add(0, -4 * depth * t * (1 - t), 0);
        }
        CompoundTag tag(int phase) {
            CompoundTag tag = new CompoundTag(); tag.putInt("Phase", phase); tag.putLong("Start", start);
            tag.putDouble("X", origin.x); tag.putDouble("Y", origin.y); tag.putDouble("Z", origin.z);
            tag.putDouble("DX", direction.x); tag.putDouble("DZ", direction.z);
            tag.putDouble("Length", length); tag.putDouble("Depth", depth); tag.putInt("Ticks", ticks);
            return tag;
        }
        static Path read(CompoundTag tag) {
            return new Path(new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                    new Vec3(tag.getDouble("DX"), 0, tag.getDouble("DZ")), tag.getDouble("Length"),
                    tag.getDouble("Depth"), tag.getInt("Ticks"), tag.getLong("Start"));
        }
    }
}
