package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.network.FairyFlowerBloodPayload;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.PacketDistributor;

public final class FairyFlowerRedTide {
    public static final int SECTORS = 40;
    public static final float REACH = 16, HALF_ANGLE = 85, MAX_HEIGHT = 5;
    private static final double SCALE = 256;
    private static final int BLOCKS_PER_TICK = 24;
    private final ArrayDeque<BlockPos> blocks = new ArrayDeque<>();
    private int[] reach = new int[0];

    void lock(ServerLevel level, FairyValleyFlower flower, float yaw) {
        var origin = flower.position();
        var source = flowOrigin(origin);
        reach = new int[SECTORS + 1];
        for (int i = 0; i <= SECTORS; i++) {
            var dir = Vec3.directionFromRotation(0, yaw + angleAt(i));
            double range = REACH;
            for (int step = 1; step <= REACH; step++) {
                if (!level.hasChunkAt(BlockPos.containing(source.add(dir.scale(step))))) {
                    range = step - 1;
                    break;
                }
            }
            var hit = clip(level, source, source.add(dir.scale(range)));
            reach[i] = (int) Math.round(Math.min(range, source.distanceTo(hit.getLocation())) * SCALE);
        }
        flower.setRedTideReach(reach);
    }

    void prepareTerrain(ServerLevel level, FairyValleyFlower flower) {
        blocks.clear();
        if (!EventHooks.canEntityGrief(level, flower)) return;
        var origin = flower.position();
        var source = flowOrigin(origin);
        float yaw = flower.ultimateYaw();
        var center = flower.blockPosition();
        for (var pos : BlockPos.betweenClosed(center.offset(-16, -3, -16), center.offset(16, 5, 16))) {
            if (!level.hasChunkAt(pos)) continue;
            var target = Vec3.atCenterOf(pos);
            double radius = radiusWithin(origin, target, yaw);
            if (radius < 1 || !natural(level.getBlockState(pos))) continue;
            if (!level.getWorldBorder().isWithinBounds(pos)) continue;
            if (!loadedTrace(level, source, target) || !exposed(level, pos)) continue;
            // Aim just below the upper face so distant ground can be exposed along a shallow ray.
            var hit = clip(level, source, target.add(0, .499, 0));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
                blocks.add(pos.immutable());
            }
        }
    }

    void tick(ServerLevel level, FairyValleyFlower flower) {
        for (int i = 0; i < BLOCKS_PER_TICK && !blocks.isEmpty(); i++) {
            var pos = blocks.removeFirst();
            if (level.hasChunkAt(pos) && natural(level.getBlockState(pos)) && CommonHooks.canEntityDestroy(level, pos, flower)) {
                level.setBlockAndUpdate(pos, ModBlocks.DIGITALLY_CORRUPTED_BLOCK.get().defaultBlockState());
            }
        }
        var origin = flower.position();
        var source = flowOrigin(origin);
        var damage = flower.damageSources().mobAttack(flower);
        var volume = new AABB(origin.add(-REACH, -3, -REACH), origin.add(REACH, MAX_HEIGHT + 3, REACH));
        for (var target : level.getEntitiesOfClass(LivingEntity.class, volume,
                entity -> entity != flower && entity.isAlive() && !entity.isSpectator())) {
            var samples = target.getBoundingBox();
            var point = new Vec3(target.getX(), samples.minY + Math.min(.9, target.getBbHeight() * .5), target.getZ());
            double radius = radiusWithin(origin, point, flower.ultimateYaw());
            if (radius < .35 || !loadedTrace(level, source, point)) continue;
            float angle = localAngle(origin, point, flower.ultimateYaw());
            if (radius > reachAt(reach, angle) + .08) continue;
            double floor = groundAt(level, origin, point.x, point.z);
            if (samples.maxY <= floor || samples.minY >= floor + height(radius)
                    || clip(level, source, point).getType() != HitResult.Type.MISS) continue;
            if (target instanceof ServerPlayer player) {
                if (!player.isCreative() && FairyValleyTank.hurtPlayer(player, damage, 20, 20, 20)
                        && player.connection.hasChannel(FairyFlowerBloodPayload.TYPE)) {
                    PacketDistributor.sendToPlayer(player, FairyFlowerBloodPayload.INSTANCE);
                }
            } else target.hurt(damage, 20);
        }
    }

    void reset() {
        blocks.clear();
        reach = new int[0];
    }

    public static float angleAt(int lane) { return -HALF_ANGLE + 2 * HALF_ANGLE * lane / SECTORS; }

    public static float reachAt(int[] radii, float angle) {
        if (radii.length != SECTORS + 1) return REACH;
        float lane = Mth.clamp((angle + HALF_ANGLE) * SECTORS / (2 * HALF_ANGLE), 0, SECTORS);
        int index = Math.min(Mth.floor(lane), SECTORS - 1);
        return (float) (Mth.lerp(lane - index, radii[index], radii[index + 1]) / SCALE);
    }

    public static double height(double distance) { return 1.7 + (MAX_HEIGHT - 1.7) * distance / REACH; }

    public static double groundAt(Level level, Vec3 origin, double x, double z) {
        Vec3 top = new Vec3(x, origin.y + 2.6, z);
        if (!level.hasChunkAt(BlockPos.containing(top))) return origin.y;
        var hit = clip(level, top, top.add(0, -5.4, 0));
        return hit.getType() == HitResult.Type.BLOCK && !hit.isInside() ? hit.getLocation().y : origin.y;
    }

    private static float localAngle(Vec3 origin, Vec3 point, float yaw) {
        return Mth.wrapDegrees((float) (Mth.atan2(origin.x - point.x, point.z - origin.z) * Mth.RAD_TO_DEG) - yaw);
    }

    private static double radiusWithin(Vec3 origin, Vec3 point, float yaw) {
        double distance = point.subtract(origin).horizontalDistance();
        return distance <= REACH && Math.abs(localAngle(origin, point, yaw)) <= HALF_ANGLE ? distance : -1;
    }

    private static Vec3 flowOrigin(Vec3 origin) { return origin.add(0, 1.35, 0); }

    private static BlockHitResult clip(Level level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    private static boolean loadedTrace(ServerLevel level, Vec3 from, Vec3 to) {
        return level.hasChunksAt(Mth.floor(Math.min(from.x, to.x)), Mth.floor(Math.min(from.z, to.z)),
                Mth.floor(Math.max(from.x, to.x)), Mth.floor(Math.max(from.z, to.z)));
    }

    private static boolean natural(BlockState state) {
        return !state.hasBlockEntity() && (state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)
                || naturalLeaves(state));
    }

    static boolean naturalLeaves(BlockState state) {
        return state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT);
    }

    private static boolean exposed(Level level, BlockPos pos) {
        for (var dir : Direction.values()) {
            var neighbor = pos.relative(dir);
            if (level.hasChunkAt(neighbor) && level.getBlockState(neighbor).getCollisionShape(level, neighbor).isEmpty()) return true;
        }
        return false;
    }
}
