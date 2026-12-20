package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.DigitalSpawnHabitats;
import com.freshfish.mathmaster.entity.BlackWraith;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

public final class BlackWraithSpawns {
    private static final int CITY_CAP = 4;

    private BlackWraithSpawns() {}

    public static boolean checkSpawnRules(EntityType<BlackWraith> type, ServerLevelAccessor accessor,
                                          MobSpawnType reason, BlockPos feet, RandomSource random) {
        if (reason != MobSpawnType.NATURAL) return accessor.getDifficulty() != Difficulty.PEACEFUL;
        ServerLevel level = accessor.getLevel();
        if (random.nextInt(44) != 0 || level.getDifficulty() == Difficulty.PEACEFUL
                || !DigitalDimension.LEVEL.equals(level.dimension())
                || !DigitalSpawnHabitats.canSpawnNearPlayer(level, type, feet)
                || !canHover(level, type, Vec3.atBottomCenterOf(feet))) return false;
        return level.getEntities(type, FractalCityLayout.cityBounds(feet), BlackWraith::isAlive).size() < CITY_CAP;
    }

    public static boolean inFlightArea(ServerLevel level, Vec3 point) {
        var pos = BlockPos.containing(point);
        if (!level.isPositionEntityTicking(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || level.isOutsideBuildHeight(pos)) return false;
        if (!DigitalDimension.LEVEL.equals(level.dimension())) return true;
        return pos.getY() >= FractalCityLayout.STREET_Y - 1 && pos.getY() <= FractalCityLayout.STREET_Y + 58
                && level.getBiome(pos).is(FractalCityLayout.BIOME);
    }

    public static boolean canHover(ServerLevel level, EntityType<?> type, Vec3 point) {
        if (!inFlightArea(level, point)) return false;
        var feet = BlockPos.containing(point);
        var body = type.getDimensions().makeBoundingBox(point);
        if (!level.noCollision(body) || level.containsAnyLiquid(body)) return false;
        for (int depth = 1; depth <= 3; depth++) {
            var support = feet.below(depth);
            var state = level.getBlockState(support);
            if (state.isFaceSturdy(level, support, Direction.UP)) return true;
        }
        return false;
    }
}
