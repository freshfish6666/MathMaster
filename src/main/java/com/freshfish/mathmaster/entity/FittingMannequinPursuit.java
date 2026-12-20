package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.event.MannequinJoint;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class FittingMannequinPursuit {
    static final int RANGE = 18;
    private static final int SIGHT_INTERVAL = 3;
    private static final int MEMORY_TICKS = 16;
    private static final int PATH_INTERVAL = 9;
    private static final double HORIZONTAL_LIMIT = Math.tan(Math.toRadians(35));
    private static final double VERTICAL_LIMIT = Math.tan(Math.toRadians(25));
    private final FittingMannequin mob;
    private int sightDelay = -1;
    private int memory;
    private int pathDelay;
    private int blockedTicks;
    private int stalledTicks;
    private float speed;
    private ServerPlayer candidate;
    private ServerPlayer target;
    private Vec3 destination;
    private Vec3 plannedDestination;

    FittingMannequinPursuit(FittingMannequin mob) { this.mob = mob; }

    boolean drive(ServerLevel level) {
        if (memory > 0) memory--;
        if (target != null && (!FittingMannequin.canPursue(target) || target.level() != level)) clearTarget();
        if (sightDelay < 0) sightDelay = 1 + mob.getId() % SIGHT_INTERVAL;
        if (--sightDelay <= 0) {
            sightDelay = SIGHT_INTERVAL;
            refreshSight(level);
        }
        if (target == null || memory == 0) {
            clearTarget();
            return false;
        }
        if (mob.getBoundingBox().intersects(target.getBoundingBox())) {
            stopRouting();
            return false;
        }

        Vec3 offset = destination.subtract(mob.position());
        if (offset.horizontalDistanceSqr() < .35 * .35 && Math.abs(offset.y) < .45) {
            stopRouting();
            return false;
        }
        if (pathDelay > 0) pathDelay--;
        var navigation = mob.getNavigation();
        Vec3 waypoint;
        boolean direct = mob.onGround() && offset.horizontalDistanceSqr() <= 6.5 * 6.5
                && clearLane(destination, List.of());
        if (direct) {
            navigation.stop();
            plannedDestination = null;
            pathDelay = 0;
            waypoint = destination;
        } else {
            boolean shifted = plannedDestination == null || plannedDestination.distanceToSqr(destination) >= 2.25;
            if (pathDelay == 0 && (shifted || navigation.isDone() || blockedTicks >= 8)) {
                if (blockedTicks >= 8) navigation.stop();
                pathDelay = PATH_INTERVAL + mob.getId() % 3;
                plannedDestination = destination;
                navigation.moveTo(destination.x, destination.y, destination.z, 0, mob.variant().dashSpeed());
                blockedTicks = 0;
            }
            var path = navigation.getPath();
            if (path == null || path.isDone()) return false;
            waypoint = onPathFloor(path.getNextEntityPos(mob));
            if (mob.onGround()) {
                // Only skip nodes if the whole swept body stays on a clear, supported surface.
                int next = path.getNextNodeIndex();
                int end = Math.min(next + 2, path.getNodeCount() - 1);
                for (int index = end; index > next; index--) {
                    Vec3 lookAhead = onPathFloor(path.getEntityPosAtNode(mob, index));
                    if (lookAhead.distanceToSqr(mob.position()) <= 3.2 * 3.2 && clearLane(lookAhead, List.of())) {
                        path.setNextNodeIndex(index);
                        waypoint = lookAhead;
                        break;
                    }
                }
            }
        }
        return steer(level, waypoint);
    }

    void noteMovement(boolean moved) {
        blockedTicks = moved ? 0 : blockedTicks + 1;
        stalledTicks = moved ? 0 : stalledTicks + 1;
    }

    boolean routeObstructed(ServerPlayer viewer) {
        if (target != viewer || plannedDestination == null || mob.distanceToSqr(viewer) <= 2.5 * 2.5) return false;
        var path = mob.getNavigation().getPath();
        return path == null || path.isDone() || !path.canReach() || stalledTicks >= 12;
    }

    void resetAfterBlink() {
        clearTarget();
        candidate = null;
    }

    private Vec3 onPathFloor(Vec3 waypoint) {
        BlockPos at = BlockPos.containing(waypoint);
        return mob.level().getBlockState(at.below()).isAir() ? waypoint
                : new Vec3(waypoint.x, WalkNodeEvaluator.getFloorLevel(mob.level(), at), waypoint.z);
    }

    private void refreshSight(ServerLevel level) {
        ServerPlayer viewer = target != null && inFieldOfView(target) ? target : nearestViewer(level);
        if (viewer != null && (viewer == candidate || viewer == target)) {
            if (viewer != target) stopRouting();
            target = viewer;
            destination = viewer.position();
            // Include the confirmation tick in addition to the configured pursuit grace.
            memory = MEMORY_TICKS + 1;
        } else if (memory > 0 && target != null && clearSight(target, target.getEyePosition(), mob.getEyePosition())) {
            destination = target.position();
        }
        candidate = viewer;
    }

    private ServerPlayer nearestViewer(ServerLevel level) {
        ServerPlayer closest = null;
        double best = RANGE * RANGE;
        for (ServerPlayer player : level.players()) {
            double distance = mob.distanceToSqr(player);
            if (player == target || !FittingMannequin.canPursue(player) || distance > best
                    || !MannequinJoint.withinSight(mob, player, RANGE) || !canSeeMannequin(player)) continue;
            closest = player;
            best = distance;
        }
        return closest;
    }

    private boolean inFieldOfView(ServerPlayer player) {
        return mob.distanceToSqr(player) <= RANGE * RANGE && canSeeMannequin(player);
    }

    boolean canSeeMannequin(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 view = player.getViewVector(1);
        Vec3 side = Vec3.directionFromRotation(0, player.getYRot() - 90);
        Vec3 up = view.cross(side);
        Vec3 chest = mob.position().add(0, mob.getBbHeight() * .65, 0);
        Vec3 shoulder = side.scale(mob.getBbWidth() * .45);
        Vec3[] samples = {chest, chest.add(shoulder), chest.subtract(shoulder),
                mob.getEyePosition(), mob.position().add(0, mob.getBbHeight() * .28, 0)};
        for (Vec3 point : samples) {
            if (inViewCone(point.subtract(eye), view, side, up, 0) && clearSight(player, eye, point)) return true;
        }
        return false;
    }

    static boolean outsideView(ServerPlayer player, AABB bounds) {
        Vec3 eye = player.getEyePosition();
        Vec3 view = player.getViewVector(1);
        Vec3 side = Vec3.directionFromRotation(0, player.getYRot() - 90);
        Vec3 up = view.cross(side);
        Vec3 center = bounds.getCenter();
        double margin = Math.sqrt(center.distanceToSqr(bounds.getMinPosition()));
        return !inViewCone(center.subtract(eye), view, side, up, margin);
    }

    private static boolean inViewCone(Vec3 delta, Vec3 view, Vec3 side, Vec3 up, double margin) {
        double depth = delta.dot(view) + margin;
        return depth > 0 && Math.abs(delta.dot(side)) <= depth * HORIZONTAL_LIMIT + margin
                && Math.abs(delta.dot(up)) <= depth * VERTICAL_LIMIT + margin;
    }

    static boolean clearSight(ServerPlayer player, Vec3 eye, Vec3 point) {
        var line = new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player) {
            @Override
            public VoxelShape getBlockShape(BlockState state, BlockGetter world, BlockPos pos) {
                if (state.is(BlockTags.IMPERMEABLE) || state.is(Blocks.GLASS_PANE)
                        || state.getBlock() instanceof StainedGlassPaneBlock) return Shapes.empty();
                return super.getBlockShape(state, world, pos);
            }
        };
        return player.level().clip(line).getType() == HitResult.Type.MISS;
    }

    private boolean steer(ServerLevel level, Vec3 waypoint) {
        Vec3 delta = waypoint.subtract(mob.position());
        if (delta.horizontalDistanceSqr() < 1e-7) return false;
        Vec3 forward = new Vec3(delta.x, 0, delta.z).normalize();
        List<FittingMannequin> neighbors = level.getEntitiesOfClass(FittingMannequin.class,
                mob.getBoundingBox().inflate(1.8, .15, 1.8), other -> other != mob && other.isAlive());
        AABB ahead = mob.getBoundingBox().move(forward.scale(.68));
        if (neighbors.stream().anyMatch(other -> ahead.intersects(other.getBoundingBox()))) {
            double preferred = (mob.getId() & 1) == 0 ? 1 : -1;
            Vec3 side = new Vec3(-forward.z, 0, forward.x).scale(.88 * preferred);
            Vec3 step = mob.position().add(forward.scale(.36));
            if (clearLane(step.add(side), neighbors)) waypoint = step.add(side);
            else if (clearLane(step.subtract(side), neighbors)) waypoint = step.subtract(side);
            else {
                // No side lane at this width. Hold the route while the next mannequin leaves the doorway.
                speed = .55F;
                return false;
            }
        }

        delta = waypoint.subtract(mob.position());
        float heading = (float) (Mth.atan2(delta.z, delta.x) * 180 / Math.PI) - 90;
        float turn = Math.abs(Mth.wrapDegrees(heading - mob.getYRot()));
        float dash = mob.variant().dashSpeed();
        float desired = turn > 50 || Math.abs(delta.y) > .45 ? dash * .68F : dash;
        speed = Mth.approach(speed, desired, .35F);
        mob.getMoveControl().setWantedPosition(waypoint.x, waypoint.y, waypoint.z, speed);
        return true;
    }

    private boolean clearLane(Vec3 end, List<FittingMannequin> neighbors) {
        Vec3 offset = end.subtract(mob.position());
        if (Math.abs(offset.y) > .35) return false;
        int steps = Math.max(1, Mth.ceil(offset.horizontalDistance() / .50));
        for (int i = 1; i <= steps; i++) {
            Vec3 shift = offset.multiply((double) i / steps, 0, (double) i / steps);
            AABB body = mob.getBoundingBox().move(shift).deflate(.015);
            AABB toes = new AABB(body.minX, body.minY - .27, body.minZ, body.maxX, body.minY, body.maxZ);
            if (mob.level().getBlockCollisions(mob, body).iterator().hasNext()
                    || !mob.level().getBlockCollisions(mob, toes).iterator().hasNext()) return false;
            for (FittingMannequin other : neighbors) {
                if (body.intersects(other.getBoundingBox())) return false;
            }
        }
        return true;
    }

    private void clearTarget() {
        if (target != null) stopRouting();
        target = null;
        memory = 0;
    }

    private void stopRouting() {
        mob.getNavigation().stop();
        plannedDestination = null;
        pathDelay = 0;
        blockedTicks = 0;
        stalledTicks = 0;
        speed = 0;
    }
}
