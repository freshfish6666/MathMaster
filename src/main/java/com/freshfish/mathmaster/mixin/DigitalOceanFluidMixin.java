package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NoiseBasedChunkGenerator.class)
abstract class DigitalOceanFluidMixin {
    @Shadow @Final private Holder<NoiseGeneratorSettings> settings;

    // The constructor has no seed. The real chunk and the base-column query each have their own
    // RandomState here, so even concurrently generated worlds use their own valley mask.
    @ModifyExpressionValue(method = {"createNoiseChunk", "iterateNoiseColumn"},
            at = @At(value = "INVOKE", target = "Ljava/util/function/Supplier;get()Ljava/lang/Object;"), require = 2)
    private Object mathmaster$water(Object original, @Local(argsOnly = true) RandomState random) {
        if (!settings.is(DigitalDimension.NOISE)) return original;
        var water = new Aquifer.FluidStatus(settings.value().seaLevel(), settings.value().defaultFluid());
        var creekWater = new Aquifer.FluidStatus(FairyValleyLayout.WATER_LEVEL, settings.value().defaultFluid());
        // Vanilla independently introduces a lava layer below -54, even with aquifers disabled.
        var valleys = random.router().continents();
        return (Aquifer.FluidPicker) (x, y, z) ->
                y >= FairyValleyLayout.CREEK_BOTTOM && y < FairyValleyLayout.WATER_LEVEL
                        && FairyValleyLayout.at(x, z).creek(y)
                        && valleys.compute(new DensityFunction.SinglePointContext(x, y, z)) == 1.0 ? creekWater : water;
    }
}
