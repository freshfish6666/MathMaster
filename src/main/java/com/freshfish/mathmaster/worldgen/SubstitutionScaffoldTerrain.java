package com.freshfish.mathmaster.worldgen;

import java.util.HashMap;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Predicted Nether floors, including the lava sea; never loads adjacent chunks. */
public final class SubstitutionScaffoldTerrain {
    public static final int MIN_FLOOR_Y = 31;
    public static final int MAX_FLOOR_Y = 100;

    @FunctionalInterface public interface Columns { NoiseColumn get(int x, int z); }
    private SubstitutionScaffoldTerrain() {}

    public static OptionalInt findFloor(BoundingBox footprint, int height, int minBuildY, int maxBuildY,
                                       RandomSource random, Columns columns) {
        int minY = Math.max(MIN_FLOOR_Y, minBuildY);
        int maxY = Math.min(MAX_FLOOR_Y, maxBuildY - height);
        if (height < 2 || minY > maxY) return OptionalInt.empty();
        var cache = new HashMap<Long, NoiseColumn>();
        Columns cached = (x, z) -> cache.computeIfAbsent(BlockPos.asLong(x, 0, z), ignored -> columns.get(x, z));
        var samples = new NoiseColumn[9];
        int index = 0;
        for (int x : new int[]{footprint.minX(), (footprint.minX() + footprint.maxX()) >> 1, footprint.maxX()})
            for (int z : new int[]{footprint.minZ(), (footprint.minZ() + footprint.maxZ()) >> 1, footprint.maxZ()})
                samples[index++] = cached.get(x, z);
        int start = minY + random.nextInt(maxY - minY + 1);
        for (int offset = 0; offset <= maxY - minY; offset++) {
            int floor = start - offset;
            if (floor < minY) floor += maxY - minY + 1;
            int supported = 0;
            int open = 0;
            boolean fluid = false;
            for (var sample : samples) {
                var base = sample.getBlock(floor);
                if (base.is(Blocks.LAVA) || (base.canOcclude() && base.getFluidState().isEmpty()
                        && !base.is(Blocks.BEDROCK))) supported++;
                for (int dy = 1; dy < height; dy++) {
                    var state = sample.getBlock(floor + dy);
                    if (clear(state)) open++;
                    if (!state.getFluidState().isEmpty()) fluid = true;
                }
            }
            if (supported < 5 || fluid || open * 4 < 9 * (height - 1) * 3) continue;
            boolean accessible = true;
            for (int dy = 1; dy < height; dy++)
                if (!clear(samples[4].getBlock(floor + dy))) accessible = false;
            if (!accessible) continue;
            // Check between samples too: an existing lava column must not intersect the arena body.
            for (int x = footprint.minX(); x <= footprint.maxX() && accessible; x++) {
                for (int z = footprint.minZ(); z <= footprint.maxZ() && accessible; z++) {
                    var column = cached.get(x, z);
                    for (int dy = 1; dy < height; dy++) {
                        var state = column.getBlock(floor + dy);
                        if (!state.getFluidState().isEmpty() || state.is(Blocks.BEDROCK)) {
                            accessible = false;
                            break;
                        }
                    }
                }
            }
            if (accessible) return OptionalInt.of(floor);
        }
        return OptionalInt.empty();
    }

    private static boolean clear(BlockState state) {
        return state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced());
    }
}
