package com.freshfish.mathmaster.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

public record FairyValleyDensity(boolean elevation, Optional<NoiseHolder> noise) implements DensityFunction.SimpleFunction {
    public static final KeyDispatchDataCodec<FairyValleyDensity> CODEC = KeyDispatchDataCodec.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    Codec.BOOL.fieldOf("elevation").forGetter(FairyValleyDensity::elevation),
                    NoiseHolder.CODEC.optionalFieldOf("noise").forGetter(FairyValleyDensity::noise)
            ).apply(instance, FairyValleyDensity::new)));

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new FairyValleyDensity(elevation, noise.map(visitor::visitNoise)));
    }

    @Override
    public double compute(FunctionContext context) {
        int x = context.blockX(), z = context.blockZ();
        if (elevation) return FairyValleyLayout.at(x, z).elevation();
        return FairyValleyLayout.weight(x, z, noise.isEmpty() ? null : noise.get().noise());
    }

    @Override public double minValue() { return elevation ? 95 : 0; }
    @Override public double maxValue() { return elevation ? 111 : 1; }
    @Override public KeyDispatchDataCodec<FairyValleyDensity> codec() { return CODEC; }
}
