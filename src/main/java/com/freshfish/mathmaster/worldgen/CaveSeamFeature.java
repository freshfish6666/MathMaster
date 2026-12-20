package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class CaveSeamFeature extends Feature<NoneFeatureConfiguration> {
    private static final int MIDDLE = 72;

    public CaveSeamFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!(context.level() instanceof WorldGenRegion region)) return false;
        var server = context.level().getLevel();
        if (!server.dimension().equals(DigitalDimension.LEVEL)) return false;
        ChunkPos center = region.getCenter();
        if (ChunkPos.asLong(context.origin()) != center.toLong()) return false;
        ChunkAccess chunk = region.getChunk(center.x, center.z);
        if (chunk.hasAnyStructureReferences()) {
            var structures = server.structureManager().forWorldGenRegion(region);
            for (var start : structures.startsForStructure(center, structure -> true)) {
                var bounds = start.getBoundingBox();
                if (bounds.minY() <= MIDDLE + 2 && bounds.maxY() >= MIDDLE - 2) return false;
            }
        }

        return placeLichen(region, chunk);
    }

    private static boolean placeLichen(WorldGenRegion region, ChunkAccess chunk) {
        ChunkPos center = chunk.getPos();
        var air = new BlockPos.MutableBlockPos();
        var wall = new BlockPos.MutableBlockPos();
        int seed = Long.hashCode(region.getSeed());
        boolean changed = false;
        for (int x = center.getMinBlockX(); x <= center.getMaxBlockX(); x++) {
            for (int z = center.getMinBlockZ(); z <= center.getMaxBlockZ(); z++) {
                air.set(x, MIDDLE, z);
                if (!chunk.getBlockState(air).isAir()) continue;
                // Sample small patches in world coordinates, independent of placement order.
                int patch = seed + Math.floorDiv(x, 3) * 73428767 + Math.floorDiv(z, 3) * 912931;
                if ((Mth.murmurHash3Mixer(patch) & 7) != 0) continue;
                if (!chunk.getBlockState(air.above()).isAir() || !chunk.getBlockState(air.below()).isAir()
                        || !chunk.getBlockState(air.below(2)).isAir()) continue;
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    wall.setWithOffset(air, direction);
                    // Attach to a continuous stone face without replacing the wall.
                    if (ChunkPos.asLong(wall) != center.toLong() || !chunk.getBlockState(wall).is(Blocks.STONE)) continue;
                    if (!chunk.getBlockState(wall.below()).is(Blocks.STONE)
                            || !chunk.getBlockState(wall.above()).is(Blocks.STONE)) continue;
                    var lichen = Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(direction), true);
                    changed |= region.setBlock(air, lichen, Block.UPDATE_CLIENTS);
                    break;
                }
            }
        }
        return changed;
    }

}
