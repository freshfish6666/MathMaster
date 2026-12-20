package com.freshfish.mathmaster.worldgen;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Upper surface only. Vanilla RandomState wires the named noise before any worker samples terrain. */
public final class DigitalRelief implements DensityFunction.SimpleFunction {
    public static final KeyDispatchDataCodec<DigitalRelief> CODEC = KeyDispatchDataCodec.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ground").forGetter(f -> f.ground),
                    NoiseHolder.CODEC.fieldOf("noise").forGetter(f -> f.noise)
            ).apply(instance, DigitalRelief::new)));

    private final DensityFunction ground;
    private final NoiseHolder noise;
    private final ThreadLocal<DigitalTerrain> terrain;

    private DigitalRelief(DensityFunction ground, NoiseHolder noise) {
        this(ground, noise, ThreadLocal.withInitial(() -> new DigitalTerrain(noise)));
    }

    private DigitalRelief(DensityFunction ground, NoiseHolder noise, ThreadLocal<DigitalTerrain> terrain) {
        this.ground = ground;
        this.noise = noise;
        this.terrain = terrain;
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        var mapped = ground.mapAll(visitor);
        var wired = visitor.visitNoise(noise);
        // Reuse the bounded sampler when a NoiseChunk just wraps the same seeded noise.
        return visitor.apply(wired == noise ? new DigitalRelief(mapped, wired, terrain) : new DigitalRelief(mapped, wired));
    }

    @Override
    public double compute(FunctionContext context) {
        int y = context.blockY();
        if (noise.noise() == null) return ground.compute(context);
        if (y >= 248) return -1;
        return terrain.get().column(context.blockX(), context.blockZ(), ground).density(y);
    }

    @Override public double minValue() { return -64; }
    @Override public double maxValue() { return 64; }
    @Override public KeyDispatchDataCodec<DigitalRelief> codec() { return CODEC; }
}
