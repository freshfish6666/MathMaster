package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class StevePearlTrajectory {
    static final double GRAVITY = .03;
    static final double AIR_DRAG = .99F;
    static final int EVADE_FLIGHT = 3;
    private static final double MAX_THROW_SPEED = 1.65;
    private static final double[][] LANDING_OFFSETS = {
            {0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private StevePearlTrajectory() {}

    static Plan intercept(ServerLevel level, SteveEntity steve, LivingEntity target, Vec3 trend) {
        Vec3 approach = target.position().subtract(steve.position()).multiply(1, 0, 1);
        int ticks = SteveSwordAttack.PEARL_THROW.contactTick() + flightTicks(approach.horizontalDistance());
        Vec3 predicted = SteveIntercept.projectedFeet(level, target, trend, ticks);
        Vec3 advance = predicted.subtract(target.position());
        // Place Steve alongside the escape route. If the player stops in front
        // of a wall, fall back to the ordinary flank on Steve's side.
        boolean moving = advance.lengthSqr() > .5 * .5;
        Vec3 axis = moving ? advance.normalize() : approach.normalize();
        Vec3 flank = new Vec3(-axis.z, 0, axis.x).scale(1.25);
        Vec3 preferred = predicted.add(flank).subtract(axis.scale(moving ? .15 : .6));
        return find(level, steve, predicted, preferred);
    }

    static Plan find(ServerLevel level, SteveEntity steve, Vec3 aim) {
        return find(level, steve, aim, null);
    }

    static Plan evade(ServerLevel level, SteveEntity steve, LivingEntity target, Vec3 projected) {
        Vec3 away = steve.position().subtract(target.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < .01 ? Vec3.directionFromRotation(0, target.getYRot()) : away.normalize();
        Vec3 side = new Vec3(-away.z, 0, away.x);
        if (side.dot(projected.subtract(steve.position())) > 0) side = side.scale(-1);
        // Try the farther flank first, then the opposite flank, then straight back.
        // A high lob would arrive after the blow, so only accept a clear low arc.
        for (Vec3 direction : new Vec3[]{side, side.scale(-1), away}) {
            BlockHitResult floor = floorAt(level, steve, steve.position().add(direction.scale(4.25)));
            if (floor == null || floor.getLocation().subtract(projected).horizontalDistanceSqr() < 3.5 * 3.5) {
                continue;
            }
            Plan plan = new Plan(floor.getBlockPos(), floor.getLocation(), EVADE_FLIGHT, true);
            if (plan.canLand(level, steve) && willLand(level, steve, plan, releasePosition(steve, plan.feet))) {
                return plan;
            }
        }
        return null;
    }

    private static BlockHitResult floorAt(ServerLevel level, SteveEntity steve, Vec3 aim) {
        Vec3 top = new Vec3(Mth.floor(aim.x) + .5, aim.y + 1.25, Mth.floor(aim.z) + .5);
        if (!level.hasChunkAt(BlockPos.containing(top))) return null;
        BlockHitResult floor = trace(level, steve, top, top.add(0, -3.25, 0));
        return floor.getType() == HitResult.Type.BLOCK && floor.getDirection() == Direction.UP ? floor : null;
    }

    private static Plan find(ServerLevel level, SteveEntity steve, Vec3 aim, Vec3 preferred) {
        Plan best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (double[] offset : LANDING_OFFSETS) {
            BlockHitResult floor = floorAt(level, steve, aim.add(offset[0], 0, offset[1]));
            if (floor == null) continue;
            Vec3 feet = floor.getLocation();
            double score = 0;
            if (preferred != null) {
                // Compare both flanks around the projected target. Reject tiles
                // occupied by that target or separated from it by a corner.
                score = feet.distanceToSqr(preferred);
                if (score >= bestScore || feet.subtract(aim).horizontalDistanceSqr() < .75 * .75
                        || feet.distanceToSqr(aim) > steve.meleeReach() * steve.meleeReach()
                        || !loadedBetween(level, feet, aim)
                        || trace(level, steve, feet.add(0, steve.getEyeHeight(), 0),
                                aim.add(0, steve.getEyeHeight(), 0)).getType() != HitResult.Type.MISS) {
                    continue;
                }
            }
            if (steve.position().distanceToSqr(feet) < .85 * .85
                    || !steve.projectileCounter().canStand(level, feet)) {
                continue;
            }
            Vec3 start = releasePosition(steve, feet);
            int flight = flightTicks(feet.subtract(start).horizontalDistance());
            for (int ticks : new int[]{flight, flight + 8}) {
                Plan plan = new Plan(floor.getBlockPos(), feet, ticks, false);
                if (willLand(level, steve, plan, start)) {
                    if (preferred == null) {
                        return plan;
                    }
                    bestScore = score;
                    best = plan;
                    break;
                }
            }
        }
        return best;
    }

    private static int flightTicks(double distance) {
        return Mth.clamp(Mth.ceil(distance / 1.1), 10, 23);
    }

    static boolean willLand(ServerLevel level, SteveEntity steve, Plan plan, Vec3 start) {
        Vec3 velocity = plan.velocityFrom(start);
        Vec3 eye = steve.getEyePosition();
        if (velocity.lengthSqr() > MAX_THROW_SPEED * MAX_THROW_SPEED || !loadedBetween(level, eye, start)
                || trace(level, steve, eye, start).getType() != HitResult.Type.MISS) {
            return false;
        }
        Vec3 pos = start;
        for (int tick = 0; tick < plan.flightTicks; tick++) {
            Vec3 next = pos.add(velocity);
            if (!loadedBetween(level, pos, next)) {
                return false;
            }
            BlockHitResult hit = trace(level, steve, pos, next);
            if (hit.getType() == HitResult.Type.BLOCK) {
                return plan.matches(hit);
            }
            pos = next;
            velocity = velocity.scale(AIR_DRAG).add(0, -GRAVITY, 0);
        }
        return false;
    }

    private static BlockHitResult trace(ServerLevel level, SteveEntity steve, Vec3 start, Vec3 end) {
        return level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, steve));
    }

    static boolean loadedBetween(ServerLevel level, Vec3 pos, Vec3 next) {
        return level.hasChunksAt(
                BlockPos.containing(Math.min(pos.x, next.x), Math.min(pos.y, next.y), Math.min(pos.z, next.z)),
                BlockPos.containing(Math.max(pos.x, next.x), Math.max(pos.y, next.y), Math.max(pos.z, next.z)));
    }

    static Vec3 releasePosition(SteveEntity steve, Vec3 feet) {
        Vec3 forward = feet.subtract(steve.position()).multiply(1, 0, 1).normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        return steve.getEyePosition().add(0, -.37, 0).add(forward.scale(.63)).add(right.scale(.24));
    }

    record Plan(BlockPos support, Vec3 feet, int flightTicks, boolean evasive) {
        boolean canLand(ServerLevel level, SteveEntity steve) {
            if (!steve.projectileCounter().canStand(level, feet)) return false;
            if (!evasive) return true;
            var body = steve.getBoundingBox().move(feet.subtract(steve.position())).expandTowards(0, -.1, 0);
            return level.getBlockStates(body).noneMatch(state -> state.is(BlockTags.FIRE)
                    || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(BlockTags.CAMPFIRES)
                    || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.COBWEB) || state.is(ModBlocks.STEVE_COBWEB.get())
                    || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.SWEET_BERRY_BUSH));
        }

        Vec3 velocityFrom(Vec3 origin) {
            // ThrowableProjectile moves, then applies air drag and gravity once per tick.
            double travel = (1 - Math.pow(AIR_DRAG, flightTicks)) / (1 - AIR_DRAG);
            double fall = GRAVITY * (flightTicks - travel) / (1 - AIR_DRAG);
            return feet.subtract(origin).add(0, fall - .08, 0).scale(1 / travel);
        }

        boolean matches(HitResult result) {
            return result instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    && hit.getDirection() == Direction.UP && support.equals(hit.getBlockPos())
                    && hit.getLocation().distanceToSqr(feet) < .75 * .75;
        }
    }
}
