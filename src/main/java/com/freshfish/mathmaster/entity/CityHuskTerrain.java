package com.freshfish.mathmaster.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

final class CityHuskTerrain {
    private CityHuskTerrain() {}

    static boolean canBreak(BlockGetter level, CityHusk husk, BlockPos pos, BlockState state) {
        return !state.isAir() && !state.hasBlockEntity() && husk.inCity(pos)
                && state.getDestroySpeed(level, pos) >= 0 && TerrainProtection.allows(husk.level(), pos)
                && state.canEntityDestroy(level, pos, husk);
    }

    static void breakBlock(ServerLevel level, CityHusk husk, BlockPos pos, BlockState state) {
        if (level.getWorldBorder().isWithinBounds(pos) && EventHooks.onEntityDestroyBlock(husk, pos, state)
                && level.getBlockState(pos) == state) {
            level.destroyBlock(pos, false, husk);
        }
    }

    static boolean isObstructedByTrim(CollisionGetter level, CityHusk husk, AABB body, double feet) {
        var obstructions = trimObstructions(level, husk, body, feet);
        return obstructions != null && !obstructions.isEmpty();
    }

    static void clearStep(ServerLevel level, CityHusk husk, Vec3 motion) {
        Vec3 forward = motion.multiply(1, 0, 1);
        var body = husk.getBoundingBox().deflate(.002);
        var swept = body.expandTowards(forward.x, Math.max(0, motion.y), forward.z);
        if (level.noBlockCollision(husk, swept)) return;
        BlockPos min = BlockPos.containing(swept.minX, swept.minY - .01, swept.minZ);
        BlockPos max = BlockPos.containing(swept.maxX, swept.maxY + husk.maxUpStep(), swept.maxZ);
        if (!level.hasChunksAt(min, max) || !EventHooks.canEntityGrief(level, husk)) return;

        // Try the vanilla step height before treating anything in front of the feet as removable.
        double feet = husk.getY();
        double maxRise = Math.max(husk.maxUpStep(), motion.y);
        double tread = CityHuskNavigation.supportHeight(level, husk,
                husk.position().add(forward).add(0, maxRise, 0), maxRise);
        double rise = Math.max(Math.max(0, motion.y), Double.isNaN(tread) ? 0 : tread - feet);
        if (rise > .001) {
            var raised = body.move(0, rise, 0).expandTowards(forward);
            var obstructions = trimObstructions(level, husk, raised, feet + rise);
            if (obstructions != null) {
                breakTrim(level, husk, obstructions);
                return;
            }
        }
        var obstructions = trimObstructions(level, husk, swept, feet);
        if (obstructions != null) breakTrim(level, husk, obstructions);
    }

    private static List<BlockPos> trimObstructions(CollisionGetter level, CityHusk husk, AABB body, double feet) {
        if (!CityHuskBoundary.contains(husk, body)) return null;
        var obstructions = new ArrayList<BlockPos>();
        // A fence can reach into the body from the block below it.
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY - 1, body.minZ),
                BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            BlockState state = level.getBlockState(pos);
            boolean obstructs = false;
            for (var part : state.getCollisionShape(level, pos).toAabbs()) {
                var obstacle = part.move(pos);
                if (!obstacle.intersects(body)) continue;
                boolean head = obstacle.minY >= feet + 1.95;
                boolean leg = obstacle.minY >= feet - .001 && obstacle.maxY <= feet + 1.5
                        && !(state.getBlock() instanceof StairBlock) && !(state.getBlock() instanceof SlabBlock)
                        && !state.isCollisionShapeFullBlock(level, pos);
                if (!head && !leg) return null;
                obstructs = true;
            }
            if (!obstructs) continue;
            if (!canBreak(level, husk, pos, state)) return null;
            obstructions.add(pos.immutable());
        }
        return obstructions;
    }

    private static void breakTrim(ServerLevel level, CityHusk husk, List<BlockPos> obstructions) {
        for (BlockPos pos : obstructions) {
            BlockState state = level.getBlockState(pos);
            if (canBreak(level, husk, pos, state)) breakBlock(level, husk, pos, state);
        }
    }
}
