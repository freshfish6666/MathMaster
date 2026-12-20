package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.DigitalSpawnHabitats;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import com.freshfish.mathmaster.worldgen.FractalCitySpawnFloors;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerChunkCache.class)
abstract class DigitalSpawnBudgetMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final public ChunkMap chunkMap;
    @Unique private NaturalSpawner.SpawnState mathmaster$cityBudget;

    @WrapOperation(method = "tickChunks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner;createState(ILjava/lang/Iterable;Lnet/minecraft/world/level/NaturalSpawner$ChunkGetter;Lnet/minecraft/world/level/LocalMobCapCalculator;)Lnet/minecraft/world/level/NaturalSpawner$SpawnState;"))
    private NaturalSpawner.SpawnState mathmaster$splitHabitatBudgets(int chunks, Iterable<Entity> entities,
            NaturalSpawner.ChunkGetter getter, LocalMobCapCalculator calculator, Operation<NaturalSpawner.SpawnState> original) {
        if (!DigitalDimension.LEVEL.equals(level.dimension())) return original.call(chunks, entities, getter, calculator);
        boolean cityActive = level.players().stream().anyMatch(player -> player.isAlive() && !player.isSpectator()
                && level.getBiome(player.blockPosition()).is(FractalCityLayout.BIOME));
        var city = cityActive ? new ArrayList<Entity>() : null;
        var other = new ArrayList<Entity>();
        for (var entity : entities) {
            var category = entity.getClassification(true);
            if (category == MobCategory.MISC) continue;
            if (city != null && category == MobCategory.MONSTER && !DigitalSpawnHabitats.isWastelandDigit(entity.getType())) {
                city.add(entity);
            }
            if (entity.getType() != ModEntities.FITTING_MANNEQUIN.get()) other.add(entity);
        }
        mathmaster$cityBudget = city == null ? null : original.call(chunks, city, getter, new LocalMobCapCalculator(chunkMap));
        return original.call(chunks, other, getter, calculator);
    }

    @WrapOperation(method = "tickChunks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner;spawnForChunk(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/NaturalSpawner$SpawnState;ZZZ)V"))
    private void mathmaster$spawnWithHabitatBudget(ServerLevel world, LevelChunk chunk, NaturalSpawner.SpawnState budget,
            boolean friendly, boolean hostile, boolean periodic, Operation<Void> original) {
        var column = chunk.getPos();
        if (hostile && mathmaster$cityBudget != null
                && FractalCitySpawnFloors.isCityColumn(chunk, column.getMiddleBlockX(), column.getMiddleBlockZ())) {
            original.call(world, chunk, mathmaster$cityBudget, false, true, periodic);
            if (friendly) original.call(world, chunk, budget, true, false, periodic);
            return;
        }
        original.call(world, chunk, budget, friendly, hostile, periodic);
    }
}
