package com.freshfish.mathmaster.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

public record FractalCityDensity() implements DensityFunction.SimpleFunction {
    public static final KeyDispatchDataCodec<FractalCityDensity> CODEC =
            KeyDispatchDataCodec.of(MapCodec.unit(new FractalCityDensity()));

    @Override public double compute(FunctionContext context) {
        return FractalCityLayout.weight(context.blockX(), context.blockZ());
    }

    @Override public double minValue() { return 0; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<FractalCityDensity> codec() { return CODEC; }
}
