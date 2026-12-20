package com.freshfish.mathmaster.entity.ai;

import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.freshfish.mathmaster.entity.AlgebraCondemnedTerrain;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Flight only: acquiring a player never schedules an ordinary attack or another roar. */
public final class AlgebraCondemnedFlightGoal extends Goal {
    private final AlgebraCondemnedEntity boss;
    private LivingEntity previousTarget;
    private Vec3 idleAnchor, destination;
    private int scanTicks, moveTicks, unseenTicks, direction = 1;
    private boolean detouring;

    public AlgebraCondemnedFlightGoal(AlgebraCondemnedEntity boss) {
        this.boss = boss;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }
    @Override public boolean canUse() { return boss.canFlyNormally(); }
    @Override public boolean canContinueToUse() { return canUse(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void stop() {
        boss.getNavigation().stop();
        // Clear a pending MOVE_TO too; a paused goal must not leave stale thrust behind.
        boss.getMoveControl().setWantedPosition(boss.getX(), boss.getY(), boss.getZ(), 0);
        // Skill/roar pauses must not erase occlusion, or repeated windups prevent disengagement.
        destination = null; moveTicks = 0; detouring = false;
    }
    @Override public void tick() {
        if (idleAnchor == null) idleAnchor = hoverAnchor();
        LivingEntity target = boss.getTarget();
        if (target != null && (!valid(target) || boss.distanceToSqr(target) > square(AlgebraCondemnedEntity.FLIGHT_RELEASE_RADIUS))) {
            boss.setTarget(null); target = null;
        }
        if (target == null && --scanTicks <= 0) {
            scanTicks = 10;
            double best = square(AlgebraCondemnedEntity.FLIGHT_ACQUIRE_RADIUS);
            for (Player player : boss.level().players()) {
                double distance = boss.distanceToSqr(player);
                if (valid(player) && distance <= best && boss.getSensing().hasLineOfSight(player)) {
                    target = player; best = distance;
                }
            }
            if (target != null) boss.setTarget(target);
        }
        if (previousTarget != target) {
            stop(); unseenTicks = 0; previousTarget = target; idleAnchor = hoverAnchor();
            direction = boss.getRandom().nextBoolean() ? 1 : -1;
        }
        if (target == null) {
            if (boss.hasEngagedPlayers()) { stop(); boss.setDeltaMovement(Vec3.ZERO); }
            else idle();
            return;
        }
        unseenTicks = boss.getSensing().hasLineOfSight(target) ? 0 : unseenTicks + 1;
        if (unseenTicks >= 100) {
            boss.setTarget(null); previousTarget = null; scanTicks = 10;
            stop(); unseenTicks = 0; idleAnchor = hoverAnchor(); return;
        }
        face(target.position());
        boss.getLookControl().setLookAt(target, 12F, 8F);
        if (--moveTicks <= 0) { moveTicks = 10; chooseOrbit(target); }
        steer(1);
    }
    private boolean valid(LivingEntity target) {
        return target instanceof Player p && p.isAlive() && !p.isRemoved() && p.level() == boss.level()
                && !p.isCreative() && !p.isSpectator() && boss.canAttack(p);
    }
    private void face(Vec3 point) {
        Vec3 offset = point.subtract(boss.position());
        if (offset.horizontalDistanceSqr() < 1e-6) return;
        float yaw = (float)(Mth.atan2(offset.z, offset.x) * Mth.RAD_TO_DEG) - 90;
        boss.setYRot(Mth.approachDegrees(boss.getYRot(), yaw, 12));
        boss.yBodyRot = boss.getYRot();
    }
    private void chooseOrbit(LivingEntity target) {
        // Keep a reachable escape route until finished; do not reverse it at every scan.
        if (detouring && destination != null && boss.position().distanceToSqr(destination) > .36
                && safe(destination) && !boss.getNavigation().isDone()) return;
        double angle = Math.atan2(boss.getZ() - target.getZ(), boss.getX() - target.getX()) + direction * .32;
        for (double offset : new double[]{0, direction * .65, -direction * .65, direction * 1.3, Math.PI}) {
            double a = angle + offset;
            for (double height = AlgebraCondemnedEntity.FLIGHT_HEIGHT; height >= .25; height -= .25) {
                Vec3 candidate = new Vec3(target.getX() + Math.cos(a) * AlgebraCondemnedEntity.FLIGHT_ORBIT_RADIUS,
                        target.getY() + height, target.getZ() + Math.sin(a) * AlgebraCondemnedEntity.FLIGHT_ORBIT_RADIUS);
                if (!safe(candidate)) continue;
                if (direct(candidate)) {
                    destination = candidate; detouring = false; boss.getNavigation().stop(); return;
                }
                Path path = boss.getNavigation().createPath(BlockPos.containing(candidate), 0);
                if (path != null && path.canReach()) {
                    destination = candidate; detouring = true; boss.getNavigation().moveTo(path, 1); return;
                }
                break;
            }
        }
        destination = null; boss.getNavigation().stop();
    }
    private Vec3 hoverAnchor() {
        // Lift ground spawns, but keep an already airborne saved location as its anchor.
        // No saved offset is added on reload, and idle destinations never accumulate height.
        Vec3 feet = boss.position();
        for (double down = 0; down <= 2; down += .25) {
            if (!boss.level().noCollision(boss, boss.getBoundingBox().move(0, -down - .05, 0))) {
                for (double lift = 2 - down; lift >= 0; lift -= .25) {
                    Vec3 candidate = feet.add(0, lift, 0);
                    if (safe(candidate) && direct(candidate)) return candidate;
                }
                break;
            }
        }
        return feet;
    }
    private void idle() {
        if (--moveTicks <= 0) {
            moveTicks = 60;
            Vec3 candidate = idleAnchor.add((boss.getRandom().nextDouble() - .5) * 4,
                    (boss.getRandom().nextDouble() - .5) * .5, (boss.getRandom().nextDouble() - .5) * 4);
            destination = safe(candidate) && direct(candidate) ? candidate : safe(idleAnchor) && direct(idleAnchor) ? idleAnchor : null;
            boss.getNavigation().stop();
        }
        if (destination != null) {
            face(destination);
            boss.getLookControl().setLookAt(destination.x, destination.y + boss.getEyeHeight(), destination.z, 8F, 5F);
        }
        steer(.5);
    }
    private void steer(double speed) {
        if (destination != null && direct(destination)) {
            boss.getNavigation().stop();
            boss.getMoveControl().setWantedPosition(destination.x, destination.y, destination.z, speed);
        }
    }
    private boolean safe(Vec3 feet) {
        AABB box = boss.getBoundingBox().move(feet.subtract(boss.position()));
        return box.minY >= boss.level().getMinBuildHeight() && box.maxY < boss.level().getMaxBuildHeight()
                && boss.level().getWorldBorder().isWithinBounds(box)
                && boss.level().hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                && boss.level().noCollision(boss, box)
                && boss.level().getBlockStates(box).allMatch(s -> AlgebraCondemnedTerrain.flightFluidPassable(s.getFluidState()));
    }
    private boolean direct(Vec3 feet) {
        AABB swept = boss.getBoundingBox().expandTowards(feet.subtract(boss.position()));
        return boss.level().hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ), BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                && boss.level().noCollision(boss, swept)
                && boss.level().getBlockStates(swept).allMatch(s -> AlgebraCondemnedTerrain.flightFluidPassable(s.getFluidState()));
    }
    private static double square(double x) { return x * x; }
}
