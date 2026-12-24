package com.freshfish.mathmaster.worldgen;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;

/** Only for pure X/Z fields. A vertical sweep alternates between 16 columns, defeating cache_2d. */
public final class DigitalColumnCache implements DensityFunction.SimpleFunction {
    public static final KeyDispatchDataCodec<DigitalColumnCache> CODEC = KeyDispatchDataCodec.of(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument")
                    .xmap(DigitalColumnCache::new, cache -> cache.argument));

    private final DensityFunction argument;
    private final ThreadLocal<Cell> cells = ThreadLocal.withInitial(Cell::new);

    private DigitalColumnCache(DensityFunction argument) {
        this.argument = argument;
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        var mapped = argument.mapAll(visitor);
        return visitor.apply(mapped == argument ? this : new DigitalColumnCache(mapped));
    }

    // Let the vanilla visitors reuse wrappers for the same wired input, never across seeds.
    @Override public boolean equals(Object other) {
        return other instanceof DigitalColumnCache cache && argument == cache.argument;
    }

    @Override public int hashCode() { return System.identityHashCode(argument); }

    @Override
    public double compute(FunctionContext context) {
        if (!(context instanceof NoiseChunk)) return argument.compute(context);
        int x = context.blockX(), z = context.blockZ();
        Cell cell = cells.get();
        long key = ChunkPos.asLong(x >> 2, z >> 2);
        if (cell.key != key) {
            cell.key = key;
            cell.valid = 0;
        }
        int slot = (x & 3) | ((z & 3) << 2);
        int bit = 1 << slot;
        if ((cell.valid & bit) == 0) {
            cell.values[slot] = argument.compute(context);
            cell.valid |= bit;
        }
        return cell.values[slot];
    }

    private static final class Cell {
        final double[] values = new double[16];
        long key;
        int valid;
    }

    @Override public double minValue() { return argument.minValue(); }
    @Override public double maxValue() { return argument.maxValue(); }
    @Override public KeyDispatchDataCodec<DigitalColumnCache> codec() { return CODEC; }
}
