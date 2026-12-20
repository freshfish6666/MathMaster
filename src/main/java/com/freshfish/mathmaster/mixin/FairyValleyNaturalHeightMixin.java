package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.DigitalSpawnHabitats;
import com.freshfish.mathmaster.dimension.DigitalSpawnLimits;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import com.freshfish.mathmaster.worldgen.FractalCitySpawnFloors;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NaturalSpawner.class)
abstract class FairyValleyNaturalHeightMixin {
    @Inject(method = "spawnCategoryForChunk", at = @At("HEAD"), cancellable = true)
    private static void mathmaster$thinWastelandAttempts(MobCategory category, ServerLevel level, LevelChunk chunk,
                                                         NaturalSpawner.SpawnPredicate predicate, NaturalSpawner.AfterSpawnCallback after,
                                                         CallbackInfo ci) {
        if (category == MobCategory.MONSTER && DigitalDimension.LEVEL.equals(level.dimension())
                && !FractalCitySpawnFloors.isCityColumn(chunk, chunk.getPos().getMiddleBlockX(), chunk.getPos().getMiddleBlockZ())
                && !DigitalSpawnLimits.tryWastelandSpawn(level.random)) ci.cancel();
    }

    @WrapOperation(method = "spawnForChunk", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/NaturalSpawner$SpawnState;canSpawnForCategory(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/world/level/ChunkPos;)Z"))
    private static boolean mathmaster$checkDigitalPopulation(NaturalSpawner.SpawnState state, MobCategory category,
                                                              ChunkPos chunk, Operation<Boolean> original,
                                                              @Local(argsOnly = true) ServerLevel level,
                                                              @Local(argsOnly = true) LevelChunk terrain) {
        if (DigitalDimension.LEVEL.equals(level.dimension()) && (category == MobCategory.CREATURE
                || category == MobCategory.MONSTER
                && !FractalCitySpawnFloors.isCityColumn(terrain, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()))) {
            return DigitalSpawnLimits.check(category, () -> original.call(state, category, chunk));
        }
        return original.call(state, category, chunk);
    }

    @ModifyExpressionValue(method = "spawnCategoryForChunk", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/NaturalSpawner;getRandomPosWithin(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/chunk/LevelChunk;)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos mathmaster$sampleDigitalHeight(BlockPos sampled, @Local(argsOnly = true) MobCategory category,
                                                           @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) LevelChunk chunk) {
        if (!DigitalDimension.LEVEL.equals(level.dimension())) return sampled;
        int x = sampled.getX();
        int z = sampled.getZ();
        if ((category == MobCategory.MONSTER || category == MobCategory.AMBIENT)
                && FractalCitySpawnFloors.isCityColumn(chunk, x, z)) {
            var floor = FractalCitySpawnFloors.sample(chunk, sampled, level.random);
            return category == MobCategory.AMBIENT && floor.getY() > chunk.getMinBuildHeight() ? floor.above() : floor;
        }
        if (category != MobCategory.CREATURE) return sampled;
        // Keep vanilla's random column and spawn pass. Valley creatures can only stand at its surface.
        int height = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sampled.getX() & 15, sampled.getZ() & 15) + 1;
        var surface = sampled.atY(height);
        return level.getBiome(surface).is(FairyValleyLayout.BIOME) ? surface : sampled;
    }

    @ModifyArg(method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
            slice = @Slice(to = @At(value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos$MutableBlockPos;set(III)Lnet/minecraft/core/BlockPos$MutableBlockPos;")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"))
    private static int mathmaster$keepSpawnGroupNearRoom(int spread, @Local(argsOnly = true) MobCategory category,
                                                        @Local(argsOnly = true) ServerLevel level,
                                                        @Local(argsOnly = true) ChunkAccess chunk,
                                                        @Local(argsOnly = true) BlockPos seed) {
        if (category == MobCategory.MONSTER && DigitalDimension.LEVEL.equals(level.dimension())
                && chunk instanceof LevelChunk terrain
                && FractalCitySpawnFloors.isCityColumn(terrain, seed.getX(), seed.getZ())
                && terrain.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, seed.getX() & 15, seed.getZ() & 15) >= seed.getY()) {
            return 3;
        }
        return spread;
    }

    @ModifyExpressionValue(method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 4))
    private static int mathmaster$increaseUpperMannequinGroup(int groupRoll, @Local(argsOnly = true) ServerLevel level,
                                                               @Local(argsOnly = true) BlockPos seed,
                                                               @Local MobSpawnSettings.SpawnerData spawn) {
        if (seed.getY() > FractalCityLayout.STREET_Y && DigitalDimension.LEVEL.equals(level.dimension())
                && spawn.type == ModEntities.FITTING_MANNEQUIN.get() && level.random.nextInt(4) != 0) {
            // The original mean is 1.5 positions. An extra position in 75% of groups raises it to 2.25.
            return groupRoll + 1;
        }
        return groupRoll;
    }

    @WrapOperation(method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;test(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/ChunkAccess;)Z"))
    private static boolean mathmaster$checkHabitatPlayer(NaturalSpawner.SpawnPredicate filter, EntityType<?> type,
            BlockPos feet, ChunkAccess seedChunk, Operation<Boolean> original, @Local(argsOnly = true) ServerLevel level) {
        if (DigitalDimension.LEVEL.equals(level.dimension())) {
            if (!DigitalSpawnHabitats.canSpawnNearPlayer(level, type, feet)) return false;
            boolean mannequin = type == ModEntities.FITTING_MANNEQUIN.get();
            if ((mannequin || DigitalSpawnHabitats.isWastelandDigit(type)) && seedChunk instanceof LevelChunk chunk) {
                var column = chunk.getPos();
                if (mannequin != FractalCitySpawnFloors.isCityColumn(chunk, column.getMiddleBlockX(), column.getMiddleBlockZ())) {
                    return false;
                }
            }
        }
        return original.call(filter, type, feet, seedChunk);
    }
}
