package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.entity.NineEntity;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.worldgen.DigitalStrata;
import com.freshfish.mathmaster.worldgen.ReturningCourtStructure;
import com.freshfish.mathmaster.worldgen.WastelandRuinStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

public final class WastelandMobSpawns {
    private static final int MIN_SURFACE_Y = 76;
    private static final int ARRIVAL_CLEARANCE = 48;
    private static final int RUIN_MARGIN = 12;

    private WastelandMobSpawns() {}

    public static boolean canSpawnNaturally(EntityType<? extends NineEntity> type, ServerLevel level, BlockPos feet,
                                             RandomSource random) {
        if (!DigitalDimension.LEVEL.equals(level.dimension()) || level.getDifficulty() == Difficulty.PEACEFUL
                || feet.getY() < MIN_SURFACE_Y || DigitalDimension.nearArrival(feet, ARRIVAL_CLEARANCE)) return false;
        var chunk = level.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4);
        if (chunk == null || !level.getBiome(feet).is(DigitalDimension.WASTELAND_BIOME)) return false;

        boolean outdoor = feet.getY() == chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, feet.getX() & 15, feet.getZ() & 15) + 1;
        var below = feet.below();
        var floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP) || type.isBlockDangerous(floor)
                || level.getBlockState(feet).is(Blocks.COBWEB) || level.getBlockState(feet.above()).is(Blocks.COBWEB)) return false;

        // Check the final position so a group originating across the city boundary also uses the reduced wasteland density.
        if (!DigitalSpawnLimits.keepWastelandCandidate(random)) return false;
        boolean naturalFloor = floor.is(BlockTags.DIRT) || DigitalStrata.isRock(floor) || floor.is(Blocks.GRAVEL);
        if (type != ModEntities.SEVEN.get()) return outdoor && naturalFloor;
        if (outdoor && naturalFloor && random.nextInt(6) == 0) return true;
        return atRuin(level, feet, outdoor);
    }

    private static boolean atRuin(ServerLevel level, BlockPos feet, boolean outdoor) {
        int margin = outdoor ? RUIN_MARGIN : 0;
        for (int x = (feet.getX() - margin) >> 4; x <= (feet.getX() + margin) >> 4; x++) {
            for (int z = (feet.getZ() - margin) >> 4; z <= (feet.getZ() + margin) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                // Resolve the starts named by loaded chunk references without loading distant chunks.
                for (var entry : chunk.getAllReferences().entrySet()) {
                    var structure = entry.getKey();
                    if (!(structure instanceof WastelandRuinStructure) && !(structure instanceof ReturningCourtStructure)) continue;
                    for (long reference : entry.getValue()) {
                        var startChunk = level.getChunkSource().getChunkNow(ChunkPos.getX(reference), ChunkPos.getZ(reference));
                        if (startChunk == null) continue;
                        var start = startChunk.getStartForStructure(structure);
                        if (start == null || !start.isValid()) continue;
                        if (outdoor) {
                            var bounds = start.getBoundingBox();
                            if (feet.getY() <= bounds.minY() + 12 && bounds.intersects(
                                    feet.getX() - margin, feet.getZ() - margin, feet.getX() + margin, feet.getZ() + margin)) return true;
                        } else {
                            for (var piece : start.getPieces()) {
                                if (piece instanceof WastelandRuinStructure.Piece ruin && piece.getBoundingBox().isInside(feet)
                                        && ruin.interiorSpawnPositions().stream().anyMatch(point -> point.getY() == feet.getY()
                                        && point.distManhattan(feet) <= 2)) return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }
}
