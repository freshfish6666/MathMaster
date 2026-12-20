package com.freshfish.mathmaster.worldgen;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Wrap only the upper final density. The preliminary surface and lower sea never sample galleries. */
public final class DigitalCaves implements DensityFunction.SimpleFunction {
    public static final KeyDispatchDataCodec<DigitalCaves> CODEC = KeyDispatchDataCodec.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("terrain").forGetter(f -> f.terrain),
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("surface").forGetter(f -> f.surface),
                    NoiseHolder.CODEC.fieldOf("noise").forGetter(f -> f.noise)
            ).apply(instance, DigitalCaves::new)));

    private final DensityFunction terrain;
    private final DensityFunction surface;
    private final NoiseHolder noise;
    private final ThreadLocal<CaveNetwork> networks;

    private DigitalCaves(DensityFunction terrain, DensityFunction surface, NoiseHolder noise) {
        this(terrain, surface, noise, ThreadLocal.withInitial(() -> new CaveNetwork(noise.noise())));
    }

    private DigitalCaves(DensityFunction terrain, DensityFunction surface, NoiseHolder noise, ThreadLocal<CaveNetwork> networks) {
        this.terrain = terrain;
        this.surface = surface;
        this.noise = noise;
        this.networks = networks;
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        var mapped = terrain.mapAll(visitor);
        var heights = surface.mapAll(visitor);
        var wired = visitor.visitNoise(noise);
        // A NoiseChunk replaces interpolators. Only the two-dimensional layout can be reused.
        return visitor.apply(wired == noise ? new DigitalCaves(mapped, heights, wired, networks)
                : new DigitalCaves(mapped, heights, wired));
    }

    @Override
    public double compute(FunctionContext context) {
        int y = context.blockY();
        if (y >= 57 && y <= 61) return 1;
        if (y >= 62 && y <= 109 && noise.noise() != null) {
            int change = networks.get().column(context.blockX(), context.blockZ(), surface).override(y);
            if (change != 0) return change;
        }
        // The wrapped vanilla caves include interpolators and must use the original chunk context.
        return terrain.compute(context);
    }

    @Override public double minValue() { return Math.min(-1, terrain.minValue()); }
    @Override public double maxValue() { return Math.max(1, terrain.maxValue()); }
    @Override public KeyDispatchDataCodec<DigitalCaves> codec() { return CODEC; }
}
