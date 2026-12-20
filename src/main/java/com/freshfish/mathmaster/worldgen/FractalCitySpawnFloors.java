package com.freshfish.mathmaster.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

public final class FractalCitySpawnFloors {
    private static final int LOWEST_FLOOR = FractalCityLayout.STREET_Y - 2;
    private static final int ROOM_COLUMN_ATTEMPTS = 5;
    private static final int OPEN_ATTEMPT_DIVISOR = 8;
    private static final int RESIDENTIAL_OPEN_ATTEMPT_DIVISOR = 16;
    private static final int OPEN_LANDING_DIVISOR = 16;
    private static final int UPPER_OPEN_LANDING_DIVISOR = 8;
    private static final int MAX_ROOM_HEIGHT = 14;
    public static final SpawnPlacementType PLACEMENT = new SpawnPlacementType() {
        @Override
        public boolean isSpawnPositionOk(LevelReader level, BlockPos feet, EntityType<?> type) {
            if (SpawnPlacementTypes.ON_GROUND.isSpawnPositionOk(level, feet, type)) return true;
            return type != null && level.getWorldBorder().isWithinBounds(feet) && isCityUpperStair(level, feet)
                    && isEmptySpawnBlock(level, feet, type) && isEmptySpawnBlock(level, feet.above(), type);
        }

        @Override
        public BlockPos adjustSpawnPosition(LevelReader level, BlockPos feet) {
            return SpawnPlacementTypes.ON_GROUND.adjustSpawnPosition(level, feet);
        }
    };

    private FractalCitySpawnFloors() {}

    public static BlockPos sample(LevelChunk chunk, BlockPos sampled, RandomSource random) {
        boolean residential = FractalCityLayout.isResidentialColumn(sampled.getX(), sampled.getZ());
        int openDivisor = residential ? RESIDENTIAL_OPEN_ATTEMPT_DIVISOR : OPEN_ATTEMPT_DIVISOR;
        if (random.nextInt(openDivisor) == 0) {
            int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, sampled.getX() & 15, sampled.getZ() & 15) + 1;
            return surface < LOWEST_FLOOR ? sampled : sampled.atY(Mth.randomBetweenInclusive(random, LOWEST_FLOOR, surface));
        }
        int x = sampled.getX();
        int z = sampled.getZ();
        for (int attempt = 0; attempt < ROOM_COLUMN_ATTEMPTS; attempt++) {
            if (attempt != 0) {
                x = chunk.getPos().getMinBlockX() + random.nextInt(16);
                z = chunk.getPos().getMinBlockZ() + random.nextInt(16);
            }
            if (!isCityColumn(chunk, x, z)) continue;
            int floor = sampleRoomFloor(chunk, x, z, random);
            if (floor >= LOWEST_FLOOR) return new BlockPos(x, floor, z);
        }
        // Vanilla discards initial candidates at the minimum build height.
        return sampled.atY(chunk.getMinBuildHeight());
    }

    public static boolean isCityColumn(LevelChunk chunk, int x, int z) {
        return chunk.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(FractalCityLayout.STREET_Y),
                QuartPos.fromBlock(z)).is(FractalCityLayout.BIOME);
    }

    public static boolean isResidentialRoom(LevelReader level, BlockPos feet) {
        if (feet.getY() < LOWEST_FLOOR || !FractalCityLayout.isResidentialColumn(feet.getX(), feet.getZ())) {
            return false;
        }
        int top = Math.min(feet.getY() + MAX_ROOM_HEIGHT,
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ()) - 1);
        var roof = feet.mutable();
        for (int y = feet.getY() + 3; y <= top; y++) {
            roof.setY(y);
            if (level.getBlockState(roof).isFaceSturdy(level, roof, Direction.DOWN)) return true;
        }
        return false;
    }

    public static boolean checkSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level,
                                          MobSpawnType reason, BlockPos feet, RandomSource random) {
        if (reason != MobSpawnType.NATURAL) return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, feet, random);
        if (level.getDifficulty() == Difficulty.PEACEFUL || feet.getY() < LOWEST_FLOOR) return false;
        boolean upperStair = isCityUpperStair(level, feet);
        int openDivisor = feet.getY() > FractalCityLayout.STREET_Y ? UPPER_OPEN_LANDING_DIVISOR : OPEN_LANDING_DIVISOR;
        // A vanilla spawn group can wander from a room's initial column to the open street.
        return upperStair || (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ()) > feet.getY()
                || random.nextInt(openDivisor) == 0) && Mob.checkMobSpawnRules(type, level, reason, feet, random);
    }

    private static boolean isCityUpperStair(LevelReader level, BlockPos feet) {
        if (feet.getY() <= FractalCityLayout.STREET_Y) return false;
        var stair = level.getBlockState(feet.below());
        return stair.is(BlockTags.STAIRS) && stair.getFluidState().isEmpty() && level.getBiome(feet).is(FractalCityLayout.BIOME);
    }

    private static boolean isEmptySpawnBlock(LevelReader level, BlockPos pos, EntityType<?> type) {
        var state = level.getBlockState(pos);
        return NaturalSpawner.isValidEmptySpawnBlock(level, pos, state, state.getFluidState(), type);
    }

    private static int sampleRoomFloor(LevelChunk chunk, int x, int z, RandomSource random) {
        int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
        if (top < LOWEST_FLOOR + 3) return Integer.MIN_VALUE;
        var pos = new BlockPos.MutableBlockPos();
        int ceiling = Integer.MIN_VALUE;
        int air = 0;
        int selected = Integer.MIN_VALUE;
        int totalWeight = 0;
        int lowerWeight = FractalCityLayout.isResidentialColumn(x, z) ? 3 : 1;
        for (int y = top; y >= LOWEST_FLOOR - 1; y--) {
            pos.set(x, y, z);
            var block = chunk.getBlockState(pos);
            if (block.isAir()) {
                air++;
                continue;
            }
            int feet = y + 1;
            if (air >= 3 && ceiling > feet && ceiling - feet <= MAX_ROOM_HEIGHT
                    && (block.isFaceSturdy(chunk, pos, Direction.UP)
                    || feet > FractalCityLayout.STREET_Y && block.is(BlockTags.STAIRS) && block.getFluidState().isEmpty())) {
                int weight = feet > FractalCityLayout.STREET_Y ? 6 : lowerWeight;
                totalWeight += weight;
                if (random.nextInt(totalWeight) < weight) selected = feet;
            }
            air = 0;
            if (block.isFaceSturdy(chunk, pos, Direction.DOWN)) ceiling = y;
        }
        return selected;
    }
}
