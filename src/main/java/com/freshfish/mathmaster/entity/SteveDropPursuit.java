package com.freshfish.mathmaster.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class SteveDropPursuit {
    private static final double MIN_TARGET_DROP = 3.0;
    private static final double MIN_LEDGE_DROP = 1.2;
    private static final int SEARCH_RADIUS = 16;
    private static final int PLAN_RETRY = 16;
    private static final double REPLAN_DISTANCE = 3;
    private static final double EDGE = .002;
    private static final double ARRIVAL = .09;

    private final SteveEntity steve;
    private LivingEntity target;
    private List<Vec3> route = List.of();
    private int nextStep;
    private int nextPlanTick;
    private int stalledTicks;
    private boolean launched;
    private boolean airborne;
    private Vec3 lastPosition = Vec3.ZERO;
    private Vec3 plannedTarget = Vec3.ZERO;

    SteveDropPursuit(SteveEntity steve) {
        this.steve = steve;
    }

    boolean active() {
        return target != null;
    }

    private boolean isBelow(LivingEntity opponent) {
        return steve.getY() - opponent.getY() >= MIN_TARGET_DROP;
    }

    boolean tick(LivingEntity opponent) {
        return tick(opponent, Vec3.ZERO);
    }

    boolean tick(LivingEntity opponent, Vec3 visibleTrend) {
        if (active()) {
            if (target != opponent || !steve.canAttack(opponent) || steve.isPassenger() || steve.isInWater()
                    || (!launched && (!steve.onGround() || !isBelow(opponent)))) {
                stop();
                return false;
            }
            // Replan for a moving target at the normal cadence, or immediately before committing.
            if (launched || opponent.distanceToSqr(plannedTarget) < REPLAN_DISTANCE * REPLAN_DISTANCE
                    || (steve.tickCount < nextPlanTick && nextStep < route.size() - 1)) {
                return true;
            }
        } else if (!isBelow(opponent) || !steve.onGround() || steve.isPassenger() || steve.isInWater()
                || steve.tickCount < nextPlanTick) {
            return false;
        }

        if (!(steve.level() instanceof ServerLevel level)) {
            stop();
            return false;
        }
        nextPlanTick = steve.tickCount + PLAN_RETRY;
        List<Vec3> nextRoute = findRoute(level, opponent, visibleTrend);
        if (nextRoute.isEmpty()) {
            stop();
            return false;
        }
        route = nextRoute;
        nextStep = 0;
        target = opponent;
        plannedTarget = opponent.position();
        lastPosition = steve.position();
        stalledTicks = 0;
        launched = false;
        airborne = false;
        return true;
    }

    void drive() {
        Vec3 next = route.get(nextStep);
        if (!launched) {
            boolean takeoff = nextStep == route.size() - 1;
            if (!(steve.level() instanceof ServerLevel level) || !validStep(level, next, takeoff)) {
                stop();
                return;
            }
            if (takeoff) {
                launched = true;
                steve.jumpFromGround();
            }
        }

        Vec3 offset = next.subtract(steve.position()).multiply(1, 0, 1);
        if (offset.horizontalDistanceSqr() > ARRIVAL * ARRIVAL) {
            float yaw = (float) (Mth.atan2(offset.z, offset.x) * Mth.RAD_TO_DEG) - 90.0F;
            steve.setYRot(yaw);
            steve.setYBodyRot(yaw);
        }
        double speed = .28;
        Vec3 motion = offset.lengthSqr() > speed * speed ? offset.normalize().scale(speed) : offset;
        steve.setDeltaMovement(motion.x, steve.getDeltaMovement().y, motion.z);
    }

    void afterTravel() {
        if (steve.isInWater()) {
            stop();
            return;
        }
        if (launched) {
            if (airborne && steve.onGround()) {
                stop();
                return;
            }
            airborne |= !steve.onGround();
        } else if (route.get(nextStep).subtract(steve.position()).horizontalDistanceSqr() <= ARRIVAL * ARRIVAL) {
            nextStep++;
        }

        if (!steve.onGround() || steve.position().distanceToSqr(lastPosition) > .01 * .01) {
            stalledTicks = 0;
        } else if (++stalledTicks >= 10) {
            stop();
            return;
        }
        lastPosition = steve.position();
    }

    void stop() {
        if (active()) {
            target = null;
            route = List.of();
            nextPlanTick = steve.tickCount + 4;
        }
    }

    private boolean validStep(ServerLevel level, Vec3 next, boolean takeoff) {
        // The plan consists of adjacent cells on a single level. A shove can invalidate the run-up.
        if (!steve.onGround() || Math.abs(steve.getY() - next.y) > ARRIVAL
                || next.subtract(steve.position()).horizontalDistance() > 1 + ARRIVAL) {
            return false;
        }
        AABB body = steve.getBoundingBox().deflate(EDGE);
        AABB approach = sweep(body, next);
        BlockPos pos = BlockPos.containing(next);
        if (!hasLoadedFootprint(level, approach) || !level.getWorldBorder().isWithinBounds(pos)
                || !SteveEntity.isInForest(level, pos) || !level.noBlockCollision(steve, approach)) {
            return false;
        }
        AABB destination = at(body, next);
        return takeoff ? Double.isFinite(landingMismatch(level, destination, next, target))
                : supported(level, destination);
    }

    private List<Vec3> findRoute(ServerLevel level, LivingEntity opponent, Vec3 visibleTrend) {
        BlockPos start = steve.blockPosition();
        AABB body = steve.getBoundingBox().deflate(EDGE);
        double y = steve.getY();
        AABB centered = at(body, center(start, y));
        if (!level.noBlockCollision(steve, centered) || !supported(level, centered)
                || !level.noBlockCollision(steve, sweep(body, center(start, y)))) {
            return List.of();
        }

        // Ordinary drops retain their existing shortest-route cost. For a
        // possible smash, compare where each jump would end against one bounded
        // forecast. Neither the jump nor the actual damage uses a homing target.
        double height = y - opponent.getY();
        boolean smash = height >= SteveMaceUse.MIN_TAKEOFF_GAP && steve.canTrackMaceDrop();
        Vec3 expected = smash ? SteveIntercept.projectedFeet(level, opponent, visibleTrend,
                6 + Math.sqrt(2 * height / .08)) : opponent.position();
        var queue = new ArrayDeque<Stand>();
        var routeBack = new HashMap<BlockPos, BlockPos>();
        routeBack.put(start, start);
        queue.add(new Stand(start, 0));
        Ledge best = null;
        while (!queue.isEmpty()) {
            Stand stand = queue.remove();
            double travelCost = stand.steps * 1.25;
            if (best != null && travelCost >= best.score) {
                break;
            }
            AABB from = at(body, center(stand.pos, y));
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos adjacent = stand.pos.relative(direction);
                if (routeBack.containsKey(adjacent) || adjacent.distManhattan(start) > SEARCH_RADIUS
                        || !level.hasChunkAt(adjacent) || !level.getWorldBorder().isWithinBounds(adjacent)
                        || !SteveEntity.isInForest(level, adjacent)) {
                    continue;
                }
                Vec3 edge = center(adjacent, y);
                AABB approach = sweep(from, edge);
                if (!hasLoadedFootprint(level, approach) || !level.noBlockCollision(steve, approach)) {
                    continue;
                }
                AABB next = at(body, edge);
                if (supported(level, next)) {
                    routeBack.put(adjacent, stand.pos);
                    queue.add(new Stand(adjacent, stand.steps + 1));
                    continue;
                }
                double mismatch = landingMismatch(level, next, edge, opponent);
                if (!Double.isFinite(mismatch)) {
                    continue;
                }
                double score = travelCost + edge.subtract(expected).horizontalDistance() + mismatch;
                if (smash && !smashOpening(level, approach, edge, expected, opponent, mismatch)) {
                    // Walk a few more steps for a clear dive when possible.
                    // If none exists, a normal jump can still close the gap.
                    score += 6;
                }
                if (best == null || score < best.score) {
                    best = new Ledge(stand.pos, edge, score);
                }
            }
        }
        if (best == null) {
            return List.of();
        }
        var routeToEdge = new ArrayList<Vec3>();
        routeToEdge.add(best.exit);
        for (BlockPos pos = best.takeoff; !pos.equals(start); pos = routeBack.get(pos)) {
            routeToEdge.add(center(pos, y));
        }
        if (center(start, y).subtract(steve.position()).horizontalDistanceSqr() > ARRIVAL * ARRIVAL) {
            routeToEdge.add(center(start, y));
        }
        Collections.reverse(routeToEdge);
        return routeToEdge;
    }

    private boolean smashOpening(ServerLevel level, AABB approach, Vec3 edge, Vec3 expected,
                                 LivingEntity opponent, double mismatch) {
        if (mismatch >= 1) {
            return false;
        }
        Vec3 contact = new Vec3(edge.x, expected.y + steve.getEyeHeight() + .4, edge.z);
        Vec3 futureEye = expected.add(0, opponent.getEyeHeight(), 0);
        AABB futureBody = opponent.getBoundingBox().move(expected.subtract(opponent.position()));
        double reach = steve.meleeReach();
        return futureBody.distanceToSqr(contact) <= reach * reach
                && level.noBlockCollision(steve, approach.expandTowards(0, 1.25, 0))
                && !level.containsAnyLiquid(steve.getBoundingBox().move(contact.subtract(steve.getEyePosition())))
                && StevePearlTrajectory.loadedBetween(level, contact, futureEye)
                && level.clip(new ClipContext(contact, futureEye, ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, steve)).getType() == HitResult.Type.MISS;
    }

    private double landingMismatch(ServerLevel level, AABB body, Vec3 edge, LivingEntity opponent) {
        double floor = landingY(level, body, edge.y);
        double mismatch = Math.abs(floor - opponent.getY());
        if (edge.y - floor < MIN_LEDGE_DROP || mismatch >= edge.y - opponent.getY()
                || !SteveEntity.isInForest(level, BlockPos.containing(edge.x, floor + .01, edge.z))) {
            return Double.POSITIVE_INFINITY;
        }
        return mismatch;
    }

    private double landingY(ServerLevel level, AABB body, double y) {
        Vec3 down = new Vec3(0, level.getMinBuildHeight() - y, 0);
        Vec3 clipped = Entity.collideBoundingBox(steve, down, body, level, List.of());
        return clipped.y <= down.y + EDGE ? Double.NEGATIVE_INFINITY : y + clipped.y;
    }

    private boolean supported(ServerLevel level, AABB body) {
        var feet = new AABB(body.minX, body.minY - .06, body.minZ, body.maxX, body.minY, body.maxZ);
        return !level.noBlockCollision(steve, feet);
    }

    private static Vec3 center(BlockPos pos, double y) {
        return new Vec3(pos.getX() + .5, y, pos.getZ() + .5);
    }

    private static AABB at(AABB box, Vec3 point) {
        Vec3 center = box.getCenter();
        return box.move(point.x - center.x, 0, point.z - center.z);
    }

    private static AABB sweep(AABB box, Vec3 point) {
        Vec3 center = box.getCenter();
        return box.expandTowards(point.x - center.x, 0, point.z - center.z);
    }

    private static boolean hasLoadedFootprint(ServerLevel level, AABB box) {
        return level.hasChunksAt(BlockPos.containing(box.minX - EDGE, box.minY, box.minZ - EDGE),
                BlockPos.containing(box.maxX + EDGE, box.maxY, box.maxZ + EDGE));
    }

    private record Stand(BlockPos pos, int steps) {}
    private record Ledge(BlockPos takeoff, Vec3 exit, double score) {}
}
