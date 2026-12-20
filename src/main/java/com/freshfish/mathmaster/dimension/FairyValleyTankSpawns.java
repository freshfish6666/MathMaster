package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairySpiderTank;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.entity.FairyValleyLetter;
import com.freshfish.mathmaster.entity.FairyValleyTank;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.worldgen.DigitalStrata;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class FairyValleyTankSpawns {
    private static final int NEIGHBORHOOD = 64;
    private static final int GROUND_MOB_LIMIT = 4;
    static final int FLOWER_LOCAL_LIMIT = 2;
    private static final int FLOWER_SEPARATION = 24;

    private FairyValleyTankSpawns() {}

    public static boolean checkSpawnRules(EntityType<? extends Mob> type, ServerLevelAccessor world, MobSpawnType reason,
                                          BlockPos feet, RandomSource random) {
        if (reason != MobSpawnType.NATURAL) return reason != MobSpawnType.CHUNK_GENERATION;
        if (!(world instanceof ServerLevel level) || !isValleySurface(level, feet)) return false;
        var locality = new AABB(feet).inflate(NEIGHBORHOOD, 24, NEIGHBORHOOD);
        if (type == ModEntities.FAIRY_VALLEY_TANK.get()) {
            return level.getEntitiesOfClass(FairyValleyTank.class, locality, FairyValleyTank::isAlive).size() < GROUND_MOB_LIMIT;
        }
        if (type == ModEntities.FAIRY_SPIDER_TANK.get()) {
            return level.getEntitiesOfClass(FairySpiderTank.class, locality, FairySpiderTank::isAlive).size() < GROUND_MOB_LIMIT;
        }
        long region = FairyValleyLayout.region(feet.getX(), feet.getZ());
        if (type == ModEntities.FAIRY_QXQ.get()) {
            return FairyValleyLetterPopulation.get(level).count(region) < GROUND_MOB_LIMIT
                    && FairyValleyLetter.canStand(level, feet, FairyValleyLetter.Form.QXQ, null);
        }
        if (type != ModEntities.FAIRY_FLOWER.get() || FairyValleyPhases.get(level).unveiled(region)) return false;
        var flowers = level.getEntitiesOfClass(FairyValleyFlower.class, locality, FairyValleyFlower::isAlive);
        return flowers.size() < FLOWER_LOCAL_LIMIT && flowerSpacingAvailable(level, feet, flowers)
                && random.nextInt(FairyValleyLayout.at(feet.getX(), feet.getZ()).meadow() ? 45 : 90) < flowerTerrainScore(level, feet);
    }

    @SubscribeEvent
    public static void checkTankHull(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || !(event.getEntity() instanceof FairyValleyTank tank)
                || !(event.getLevel() instanceof ServerLevel level)) return;
        if (canSpawnAt(level, tank.blockPosition(), tank.getYRot())) return;
        float yaw = Math.round(tank.getYRot() / 90) * 90;
        for (int turn = 0; turn < 2; turn++) {
            float candidate = yaw + 90 * turn;
            if (canSpawnAt(level, tank.blockPosition(), candidate)) {
                tank.setYRot(candidate);
                tank.setYBodyRot(candidate);
                tank.setYHeadRot(candidate);
                return;
            }
        }
        event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    private static boolean flowerSpacingAvailable(ServerLevel level, BlockPos feet, List<FairyValleyFlower> nearby) {
        var point = Vec3.atBottomCenterOf(feet);
        for (var other : nearby) {
            double dx = point.x - other.getX();
            double dz = point.z - other.getZ();
            if (dx * dx + dz * dz < FLOWER_SEPARATION * FLOWER_SEPARATION) return false;
        }
        // Defer if an unloaded neighbor could contain a previously placed flower.
        for (int x = (feet.getX() - FLOWER_SEPARATION) >> 4; x <= (feet.getX() + FLOWER_SEPARATION) >> 4; x++) {
            for (int z = (feet.getZ() - FLOWER_SEPARATION) >> 4; z <= (feet.getZ() + FLOWER_SEPARATION) >> 4; z++) {
                if (!level.areEntitiesLoaded(ChunkPos.asLong(x, z))) return false;
            }
        }
        return true;
    }

    private static int flowerTerrainScore(ServerLevel level, BlockPos center) {
        int score = 0;
        for (int x = center.getX() - 2; x <= center.getX() + 2; x += 2) {
            for (int z = center.getZ() - 2; z <= center.getZ() + 2; z += 2) {
                var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) continue;
                int ground = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
                int covered = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
                score += Math.max(0, 3 - 2 * Math.abs(ground - center.getY()));
                if (covered == ground) score += 2;
            }
        }
        return score;
    }

    private static BlockPos loadedSurface(ServerLevel level, int x, int z) {
        var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) return null;
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
        var feet = new BlockPos(x, y, z);
        return level.isPositionEntityTicking(feet) && level.areEntitiesLoaded(ChunkPos.asLong(feet)) ? feet : null;
    }

    public static boolean hatchSpider(ServerLevel level, BlockPos origin) {
        double firstAngle = level.random.nextDouble() * Math.TAU;
        long region = FairyValleyLayout.region(origin.getX(), origin.getZ());
        for (int radius : new int[]{3, 4, 5, 7, 8}) {
            for (int i = 0; i < 12; i++) {
                double angle = firstAngle + i * Math.TAU / 12;
                var feet = loadedSurface(level, origin.getX() + (int) Math.round(radius * Math.cos(angle)),
                        origin.getZ() + (int) Math.round(radius * Math.sin(angle)));
                if (feet != null && Math.abs(feet.getY() - origin.getY()) <= 4
                        && region == FairyValleyLayout.region(feet.getX(), feet.getZ()) && tryHatch(level, feet)) return true;
            }
        }
        return false;
    }

    private static boolean isValleySurface(ServerLevel level, BlockPos feet) {
        if (!DigitalDimension.LEVEL.equals(level.dimension()) || feet.getY() < 88) return false;
        var chunk = level.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4);
        return chunk != null && level.getBiome(feet).is(FairyValleyLayout.BIOME)
                && chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX() & 15, feet.getZ() & 15) + 1 == feet.getY()
                && suitableGround(level, feet);
    }

    private static boolean suitableGround(ServerLevel level, BlockPos feet) {
        var below = feet.below();
        var ground = level.getBlockState(below);
        return (ground.is(BlockTags.DIRT) || DigitalStrata.isRock(ground) || ground.is(Blocks.GRAVEL))
                && ground.isFaceSturdy(level, below, Direction.UP);
    }

    public static boolean canSpawnAt(ServerLevel level, BlockPos feet, float yaw) {
        if (!isValleySurface(level, feet)) return false;
        var body = FairyValleyTank.hull(Vec3.atBottomCenterOf(feet), yaw);
        return level.getWorldBorder().isWithinBounds(body)
                && level.hasChunksAt(Mth.floor(body.minX), Mth.floor(body.minZ), Mth.floor(body.maxX), Mth.floor(body.maxZ))
                && !level.containsAnyLiquid(body) && level.noCollision(body);
    }

    private static boolean tryHatch(ServerLevel level, BlockPos feet) {
        if (!FairySpiderTank.inValley(level, feet) || !suitableGround(level, feet)) return false;
        var point = Vec3.atBottomCenterOf(feet);
        var body = ModEntities.FAIRY_SPIDER_TANK.get().getSpawnAABB(point.x, point.y, point.z);
        if (!level.getWorldBorder().isWithinBounds(body)
                || !level.hasChunksAt(Mth.floor(body.minX), Mth.floor(body.minZ), Mth.floor(body.maxX), Mth.floor(body.maxZ))
                || level.containsAnyLiquid(body) || !level.noCollision(body)
                || !level.getEntitiesOfClass(LivingEntity.class, body, LivingEntity::isAlive).isEmpty()) return false;
        var spider = ModEntities.FAIRY_SPIDER_TANK.get().create(level);
        if (spider == null) return false;
        spider.moveTo(point.x, point.y, point.z, level.random.nextFloat() * 360, 0);
        if (!EventHooks.checkSpawnPosition(spider, level, MobSpawnType.EVENT)) return false;
        EventHooks.finalizeMobSpawn(spider, level, level.getCurrentDifficultyAt(feet), MobSpawnType.EVENT, null);
        return !spider.isSpawnCancelled() && level.addFreshEntity(spider);
    }
}
