package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.worldgen.FractalCitySpawnFloors;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.PotentialCalculator;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NaturalSpawner.SpawnState.class)
abstract class FractalCitySpawnDensityMixin {
    @WrapOperation(method = "canSpawn", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/PotentialCalculator;getPotentialEnergyChange(Lnet/minecraft/core/BlockPos;D)D"))
    private double mathmaster$allowMoreMannequinsInResidentialRooms(PotentialCalculator potential, BlockPos feet,
            double charge, Operation<Double> original, @Local(argsOnly = true) EntityType<?> type,
            @Local(argsOnly = true) ChunkAccess seedChunk) {
        if (type == ModEntities.FITTING_MANNEQUIN.get() && seedChunk instanceof LevelChunk chunk
                && DigitalDimension.LEVEL.equals(chunk.getLevel().dimension())
                && FractalCitySpawnFloors.isResidentialRoom(chunk.getLevel(), feet)) {
            // Ease density only for the candidate. Each spawned mannequin still contributes its full charge.
            charge /= 2.25;
        }
        return original.call(potential, feet, charge);
    }
}
