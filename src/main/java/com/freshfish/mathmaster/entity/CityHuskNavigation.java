package com.freshfish.mathmaster.entity;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

final class CityHuskNavigation {
    private static final double PATROL_SPEED = .45;
    private static final double APPROACH_SPEED = .65;
    private static final double PURSUIT_SPEED = 1.1;
    private static final double HUNT_SPEED = 1.25;
    private static final double BACK_TURNED_FACTOR = .85;
    private static final double DIRECT_RANGE = 12;
    private final CityHusk husk;
    private BlockPos lastTarget;
    private int recalculate;
    private int patrolDirection = -1;
    private double speed;

    CityHuskNavigation(CityHusk husk) {
        this.husk = husk;
    }

    static MoveControl steering(CityHusk husk) {
        return new MoveControl(husk) {
            @Override
            public void tick() {
                if (operation != Operation.MOVE_TO) {
                    super.tick();
                    return;
                }
                double dx = wantedX - husk.getX(), dz = wantedZ - husk.getZ();
                double distance = Math.hypot(dx, dz);
                double requestedSpeed = speedModifier;
                if (distance > .001) {
                    float heading = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
                    float angleAfterTurn = Math.max(0, Math.abs(Mth.wrapDegrees(heading - husk.getYRot())) - turnLimit());
                    // Turning at full speed makes a small waypoint fall behind the body's turning circle.
                    double alignment = Mth.clamp((70 - angleAfterTurn) / 55F, 0, 1);
                    speedModifier *= alignment * Math.min(1, distance / .55);
                }
                super.tick();
                speedModifier = requestedSpeed;
            }

            @Override
            protected float rotlerp(float current, float wanted, float limit) {
                return super.rotlerp(current, wanted, Math.min(limit, turnLimit()));
            }

            private int turnLimit() {
                return husk.isAggressive() ? 24 : 12;
            }
        };
    }

    static GroundPathNavigation ground(CityHusk husk, Level level) {
        return new GroundPathNavigation(husk, level) {
            @Override
            protected PathFinder createPathFinder(int maxVisitedNodes) {
                nodeEvaluator = new WalkNodeEvaluator() {
                    private final LongOpenHashSet nodesToClear = new LongOpenHashSet();
                    private boolean allowClearing;

                    @Override
                    public void prepare(PathNavigationRegion region, Mob mob) {
                        super.prepare(region, mob);
                        nodesToClear.clear();
                        allowClearing = EventHooks.canEntityGrief(level, husk);
                    }

                    @Override
                    public int getNeighbors(Node[] neighbors, Node node) {
                        int count = super.getNeighbors(neighbors, node);
                        for (int i = 0; i < count; i++) {
                            var next = neighbors[i];
                            if (nodesToClear.contains(BlockPos.asLong(next.x, next.y, next.z))) {
                                next.costMalus = Math.max(2, next.costMalus);
                            }
                        }
                        return count;
                    }

                    @Override
                    public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob) {
                        double center = waypointOffset(husk);
                        var feet = new Vec3(x + center, y, z + center);
                        var body = husk.getDimensions(Pose.STANDING).makeBoundingBox(feet);
                        if (!CityHuskBoundary.contains(husk, body)) return PathType.BLOCKED;
                        PathType type = super.getPathTypeOfMob(context, x, y, z, mob);
                        boolean ordinary = type == PathType.BLOCKED || type == PathType.WALKABLE || type == PathType.OPEN;
                        if (!ordinary && (!allowClearing || (type != PathType.FENCE && type != PathType.TRAPDOOR))) return type;
                        double floor = supportHeight(context.level(), husk, feet);
                        if (Double.isNaN(floor)) {
                            // The node above a tread is also queried for upward movement, even without footing at that height.
                            var above = body.deflate(.001);
                            if (type == PathType.WALKABLE || (allowClearing && ordinary
                                    && (context.level().noBlockCollision(husk, above)
                                    || CityHuskTerrain.isObstructedByTrim(context.level(), husk, above, y)))) return PathType.OPEN;
                            return type;
                        }
                        if (floor != y) {
                            body = body.move(0, floor - y, 0);
                            if (!CityHuskBoundary.contains(husk, body)) return PathType.BLOCKED;
                        }
                        var box = body.deflate(.001);
                        if (ordinary && context.level().noBlockCollision(husk, box)) return PathType.WALKABLE;
                        if (allowClearing && CityHuskTerrain.isObstructedByTrim(context.level(), husk, box, floor)) {
                            nodesToClear.add(BlockPos.asLong(x, y, z));
                            return PathType.WALKABLE;
                        }
                        return ordinary ? PathType.BLOCKED : type;
                    }

                    @Override
                    protected double getFloorLevel(BlockPos node) {
                        double center = waypointOffset(husk);
                        double floor = supportHeight(currentContext.level(), husk,
                                new Vec3(node.getX() + center, node.getY(), node.getZ() + center));
                        return Double.isNaN(floor) ? super.getFloorLevel(node) : floor;
                    }
                };
                nodeEvaluator.setCanPassDoors(true);
                return new PathFinder(nodeEvaluator, maxVisitedNodes);
            }

            @Override
            protected double getGroundY(Vec3 feet) {
                double floor = supportHeight(level, husk, feet);
                return Double.isNaN(floor) ? super.getGroundY(feet) : floor;
            }

            @Override
            public void tick() {
                var path = getPath();
                boolean duck = lowCeiling(husk.position());
                if (!duck && path != null && !path.isDone()) {
                    var next = path.getNextEntityPos(husk);
                    next = new Vec3(next.x, getGroundY(next), next.z);
                    duck = next.distanceToSqr(husk.position()) <= 6.25 && lowCeiling(next);
                }
                husk.setPose(duck ? Pose.CROUCHING : Pose.STANDING);
                super.tick();
            }

            @Override
            protected void followThePath() {
                var waypoint = path.getNextEntityPos(husk);
                // Center on the landing before turning in a passage only two blocks wide.
                maxDistanceToWaypoint = turnsAtNextNode(path) ? .13F : .38F;
                if (Math.abs(waypoint.x - husk.getX()) <= maxDistanceToWaypoint
                        && Math.abs(waypoint.z - husk.getZ()) <= maxDistanceToWaypoint
                        && Math.abs(getGroundY(waypoint) - husk.getY()) < .9) {
                    path.advance();
                }
                doStuckDetection(getTempMobPos());
            }

            private boolean lowCeiling(Vec3 feet) {
                var box = husk.getDimensions(Pose.STANDING).makeBoundingBox(feet);
                var headroom = new AABB(box.minX, box.maxY, box.minZ, box.maxX,
                        feet.y + CityHusk.MODEL_HEIGHT, box.maxZ);
                return !level.noBlockCollision(husk, headroom);
            }
        };
    }

    private static double supportHeight(CollisionGetter level, CityHusk husk, Vec3 feet) {
        return supportHeight(level, husk, feet, .5);
    }

    static double supportHeight(CollisionGetter level, CityHusk husk, Vec3 feet, double depth) {
        double half = husk.getBbWidth() * .5 - .002;
        var probe = new AABB(feet.x - half, feet.y - depth - .001, feet.z - half,
                feet.x + half, feet.y + .001, feet.z + half);
        double floor = Double.NEGATIVE_INFINITY;
        for (var shape : level.getBlockCollisions(husk, probe)) {
            // Individual stair boxes can have different heights over this footprint.
            for (var face : shape.toAabbs()) {
                if (face.intersects(probe) && face.maxY <= feet.y + .001) floor = Math.max(floor, face.maxY);
            }
        }
        return Double.isFinite(floor) ? floor : Double.NaN;
    }

    private static boolean turnsAtNextNode(Path path) {
        int index = path.getNextNodeIndex();
        if (index == 0 || index + 1 >= path.getNodeCount()) return false;
        var before = path.getNode(index - 1);
        var corner = path.getNode(index);
        var after = path.getNode(index + 1);
        return corner.x - before.x != after.x - corner.x || corner.z - before.z != after.z - corner.z;
    }

    /** Follow the occupied streets in short legs. Never path to the exact player or hunt up a stairwell. */
    void roam(ServerLevel level, ServerPlayer nearby) {
        var navigation = husk.getNavigation();
        // Assembly suspends travel. The first gravity step establishes ground contact for pathfinding.
        if (!husk.onGround() || --recalculate > 0) return;
        recalculate = 24 + husk.getRandom().nextInt(17);
        if (!navigation.isDone()) return;
        var direction = nearby.position().subtract(husk.position()).multiply(1, 0, 1);
        double distance = direction.horizontalDistance();
        var stops = new LinkedHashSet<BlockPos>();
        if (distance > 20) {
            var step = direction.normalize().scale(Math.min(16, distance - 9));
            for (float angle : new float[] {-.28F, .28F, -.68F, .68F, 0}) {
                var offset = step.yRot(angle);
                addGround(level, stops, husk.getX() + offset.x, husk.getY(), husk.getZ() + offset.z);
            }
        } else {
            // Vary which side of the player the patrol passes, even while they stand still indoors.
            double start = husk.getRandom().nextDouble() * Math.PI * 2;
            for (int i = 0; i < 8; i++) {
                double angle = start + i * Math.PI / 4;
                double x = nearby.getX() + 10 * Math.cos(angle), z = nearby.getZ() + 10 * Math.sin(angle);
                if (husk.distanceToSqr(x, husk.getY(), z) > 36) addGround(level, stops, x, husk.getY(), z);
            }
        }
        var path = stops.isEmpty() ? null : navigation.createPath(stops, 0);
        if (!advances(path)) path = detour(level, nearby);
        if (advances(path)) navigation.moveTo(path, distance > 20 ? APPROACH_SPEED : PATROL_SPEED);
    }

    private boolean backTurned(ServerPlayer target) {
        // Compare the direction away from the husk with the target's yaw, ignoring pitch and floors.
        double dx = target.getX() - husk.getX(), dz = target.getZ() - husk.getZ();
        double distance = Math.hypot(dx, dz);
        float yaw = target.getYRot() * Mth.DEG_TO_RAD;
        return distance > .001 && -Mth.sin(yaw) * dx + Mth.cos(yaw) * dz >= .5 * distance;
    }

    void approach(ServerLevel level, ServerPlayer target, boolean chasing) {
        var navigation = husk.getNavigation();
        var feet = target.blockPosition();
        double distance = husk.distanceToSqr(target);
        double desiredSpeed = chasing ? (husk.fullHunt() ? HUNT_SPEED : PURSUIT_SPEED)
                : (distance > 18 * 18 ? APPROACH_SPEED : PATROL_SPEED);
        if (chasing && backTurned(target)) desiredSpeed *= BACK_TURNED_FACTOR;
        speed += Mth.clamp(desiredSpeed - speed, -.085, .085);
        Vec3 goal = CityHuskBoundary.position(husk, target.getX(), target.getY(), target.getZ());
        if (chasing && directRoute(goal)) {
            navigation.stop();
            lastTarget = null;
            recalculate = 0;
            husk.getMoveControl().setWantedPosition(goal.x, husk.getY(), goal.z, speed);
            return;
        }
        navigation.setSpeedModifier(speed);
        if (--recalculate > 0) return;

        boolean shifted = lastTarget == null || lastTarget.distSqr(feet) > 9;
        if (!navigation.isDone() && !shifted) {
            recalculate = 6;
            return;
        }
        lastTarget = feet;
        recalculate = chasing ? 10 : 18;
        boolean differentFloor = Math.abs(husk.getY() - target.getY()) > 1.6;
        Path path;
        if (!chasing && !differentFloor && distance < 14 * 14) {
            path = patrolPath(level, target);
        } else {
            path = navigation.createPath(centeredNode(goal.x, goal.y, goal.z), chasing ? 1 : 5);
            if (!advances(path)) {
                if (differentFloor) {
                    // An arbitrary detour on this floor can send the husk in circles below an unreachable target.
                    navigation.stop();
                    recalculate = 20;
                    return;
                }
                path = detour(level, target);
            }
        }
        if (advances(path)) navigation.moveTo(path, speed);
    }

    private boolean directRoute(Vec3 player) {
        var offset = player.subtract(husk.position());
        double length = offset.horizontalDistance();
        if (!husk.onGround() || Math.abs(offset.y) > .40 || length < .1 || length > DIRECT_RANGE) return false;
        // Stop checking inside melee range so a wall behind the player cannot spoil a clear approach.
        var run = offset.multiply(1, 0, 1).scale(Math.max(.35, length - 2.2) / length);
        int samples = Mth.ceil(run.horizontalDistance() / .5);
        var level = husk.level();
        for (int i = 1; i <= samples; i++) {
            var shift = run.scale((double)i / samples);
            AABB body = husk.getBoundingBox().move(shift).deflate(.015);
            AABB support = new AABB(body.minX, husk.getY() - .26, body.minZ, body.maxX, husk.getY(), body.maxZ);
            if (!level.noBlockCollision(husk, body) || level.noBlockCollision(husk, support)) return false;
        }
        return true;
    }

    private Path patrolPath(ServerLevel level, ServerPlayer target) {
        if (patrolDirection < 0) {
            var offset = husk.position().subtract(target.position());
            patrolDirection = Math.floorMod((int) Math.round(Math.atan2(offset.z, offset.x) / (Math.PI / 4)), 8);
        }
        var stops = new LinkedHashSet<BlockPos>();
        for (int turn = 1; turn <= 4; turn++) {
            double angle = (patrolDirection + turn) * (Math.PI / 4);
            addGround(level, stops, target.getX() + 8 * Math.cos(angle), target.getY(),
                    target.getZ() + 8 * Math.sin(angle));
        }
        var path = stops.isEmpty() ? null : husk.getNavigation().createPath(stops, 0);
        if (advances(path)) {
            var end = path.getEntityPosAtNode(husk, path.getNodeCount() - 1);
            patrolDirection = Math.floorMod((int) Math.round(Math.atan2(end.z - target.getZ(),
                    end.x - target.getX()) / (Math.PI / 4)), 8);
            return path;
        }
        return husk.getNavigation().createPath(centeredNode(target.getX(), target.getY(), target.getZ()), 2);
    }

    private Path detour(ServerLevel level, ServerPlayer target) {
        var stops = new LinkedHashSet<BlockPos>();
        var toward = target.position().subtract(husk.position()).multiply(1, 0, 1).normalize();
        for (double angle : new double[]{ -.48, .48, -.95, .95, -1.45, 1.45 }) {
            Vec3 offset = toward.yRot((float)angle).scale(11);
            addGround(level, stops, husk.getX() + offset.x, husk.getY(), husk.getZ() + offset.z);
        }
        return stops.isEmpty() ? null : husk.getNavigation().createPath(stops, 0);
    }

    private void addGround(ServerLevel level, Set<BlockPos> stops, double x, double y, double z) {
        var pos = centeredNode(x, y, z);
        if (!husk.inCity(pos) || !level.hasChunkAt(pos)) return;
        double center = waypointOffset(husk);
        for (int dy = 2; dy >= -5; dy--) {
            var candidate = pos.offset(0, dy, 0);
            var feet = new Vec3(candidate.getX() + center, candidate.getY(), candidate.getZ() + center);
            double floor = supportHeight(level, husk, feet);
            if (Double.isNaN(floor)) continue;
            var bounds = husk.getDimensions(Pose.STANDING).makeBoundingBox(feet.x, floor, feet.z);
            if (CityHuskBoundary.contains(husk, bounds) && level.noBlockCollision(husk, bounds)) {
                stops.add(candidate);
                return;
            }
        }
    }

    private BlockPos centeredNode(double x, double y, double z) {
        // Path#getEntityPosAtNode adds half the integral footprint to a node's X and Z.
        double center = waypointOffset(husk) - .5;
        return BlockPos.containing(x - center, y, z - center);
    }

    private static double waypointOffset(CityHusk husk) {
        return Mth.floor(husk.getBbWidth() + 1F) * .5;
    }

    private boolean advances(Path path) {
        if (path == null || path.isDone()) return false;
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            var box = husk.getDimensions(Pose.STANDING).makeBoundingBox(path.getEntityPosAtNode(husk, i));
            if (!CityHuskBoundary.contains(husk, box)) {
                path.truncateNodes(i);
                break;
            }
        }
        return !path.isDone()
                && husk.distanceToSqr(path.getEntityPosAtNode(husk, path.getNodeCount() - 1)) > .65 * .65;
    }

    void stop() {
        husk.getNavigation().stop();
        lastTarget = null;
        recalculate = 0;
        speed = 0;
        patrolDirection = -1;
    }
}
