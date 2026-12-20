package com.freshfish.mathmaster.worldgen;

import java.util.OptionalInt;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

final class HallTerrain {
    private static final BlockPos FOUNDATION_MIN = new BlockPos(2, 2, 3);
    private static final BlockPos FOUNDATION_MAX = new BlockPos(76, 2, 91);
    private static final int PLATFORM_Y = 4;
    private static final int SAMPLES_PER_AXIS = 7;
    private static final int MIN_GROUND_Y = 50;
    private static final int MAX_SLOPE = 18;
    private static final int FOUNDATION_DEPTH = 20;

    private HallTerrain() {}

    static BoundingBox foundation(BlockPos origin, Rotation rotation) {
        var first = StructureTemplate.transform(FOUNDATION_MIN, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
        var last = StructureTemplate.transform(FOUNDATION_MAX, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
        return BoundingBox.fromCorners(first, last);
    }

    static OptionalInt findOriginY(BoundingBox footprint, int templateHeight, int minBuildY, int maxBuildY,
                                   IntBinaryOperator surface) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int i = 0; i < SAMPLES_PER_AXIS; i++) {
            int x = samplePosition(footprint.minX(), footprint.maxX(), i);
            for (int j = 0; j < SAMPLES_PER_AXIS; j++) {
                int y = surface.applyAsInt(x, samplePosition(footprint.minZ(), footprint.maxZ(), j));
                if (y < MIN_GROUND_Y) return OptionalInt.empty();
                lowest = Math.min(lowest, y);
                highest = Math.max(highest, y);
                if (highest - lowest > MAX_SLOPE) return OptionalInt.empty();
            }
        }
        int origin = highest + 1 - PLATFORM_Y;
        return origin >= minBuildY && origin + templateHeight <= maxBuildY
                ? OptionalInt.of(origin) : OptionalInt.empty();
    }

    private static int samplePosition(int min, int max, int index) {
        return min + (max - min) * index / (SAMPLES_PER_AXIS - 1);
    }

    static void supportFoundation(WorldGenLevel level, BoundingBox foundation, BoundingBox chunkBounds) {
        int top = foundation.minY() - 1;
        int bottom = Math.max(level.getMinBuildHeight(), top - FOUNDATION_DEPTH);
        var cursor = new BlockPos.MutableBlockPos();
        for (int x = Math.max(foundation.minX(), chunkBounds.minX());
             x <= Math.min(foundation.maxX(), chunkBounds.maxX()); x++) {
            for (int z = Math.max(foundation.minZ(), chunkBounds.minZ());
                 z <= Math.min(foundation.maxZ(), chunkBounds.maxZ()); z++) {
                int ground = top;
                while (ground >= bottom && level.isEmptyBlock(cursor.set(x, ground, z))) ground--;
                if (ground < bottom || !level.getBlockState(cursor.set(x, ground, z)).is(Blocks.END_STONE)) continue;
                for (int y = ground + 1; y <= top; y++) {
                    level.setBlock(cursor.set(x, y, z), Blocks.END_STONE.defaultBlockState(), 18);
                }
            }
        }
    }
}
