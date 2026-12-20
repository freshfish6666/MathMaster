package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Small veins in the upper cave network, after the glow lichen pass. */
public final class DigitalOreFeature extends Feature<NoneFeatureConfiguration> {
    private record Vein(Block ore, int bottom, int top, int attempts, int oneIn, int size) {}

    private static final Vein[] VEINS = {
            new Vein(Blocks.COAL_ORE,         74, 87, 3,  1, 8),
            new Vein(Blocks.COPPER_ORE,       70, 85, 2,  1, 6),
            new Vein(Blocks.IRON_ORE,         64, 82, 3,  1, 6),
            new Vein(Blocks.GOLD_ORE,         63, 74, 1,  1, 4),
            new Vein(Blocks.REDSTONE_ORE,     62, 73, 2,  1, 5),
            new Vein(Blocks.LAPIS_ORE,        66, 78, 1,  1, 4),
            new Vein(Blocks.DIAMOND_ORE,      62, 69, 1,  6, 3),
            new Vein(Blocks.EMERALD_ORE,      74, 86, 1,  8, 2),
            new Vein(Blocks.NETHER_GOLD_ORE,  62, 68, 1,  2, 4),
            new Vein(Blocks.NETHER_QUARTZ_ORE, 64, 76, 2, 1, 6),
            new Vein(Blocks.ANCIENT_DEBRIS,   63, 66, 1, 96, 1)
    };

    public DigitalOreFeature() {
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
                if (bounds.minY() <= 87 && bounds.maxY() >= 62) return false;
            }
        }
        return scatter(region.getSeed(), center, (pos, ore) -> {
            if (!chunk.getBlockState(pos).is(Blocks.STONE)) return false;
            if (pos.getY() + 4 > chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ())) return false;
            if (ore == Blocks.ANCIENT_DEBRIS) {
                for (Direction direction : Direction.values()) {
                    var next = pos.relative(direction);
                    if (!chunk.getBlockState(next).isCollisionShapeFullBlock(region, next)) return false;
                }
            }
            return region.setBlock(pos, ore.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
    }

    // Reconstruct the same short walks on each side of a chunk edge. Consume every
    // step even across air or an occupied position, but write only in the owner chunk.
    static boolean scatter(long seed, ChunkPos center, BiPredicate<BlockPos, Block> place) {
        var pos = new BlockPos.MutableBlockPos();
        boolean changed = false;
        for (int cx = center.x - 1; cx <= center.x + 1; cx++) {
            for (int cz = center.z - 1; cz <= center.z + 1; cz++) {
                // Pack both signed axes before mixing so opposite chunks don't share a walk.
                long cell = RandomSupport.mixStafford13(ChunkPos.asLong(cx, cz));
                var random = new XoroshiroRandomSource(seed ^ 0x9b0537d688baae9dL ^ cell);
                for (Vein vein : VEINS) {
                    for (int i = 0; i < vein.attempts; i++) {
                        if (vein.oneIn > 1 && random.nextInt(vein.oneIn) != 0) continue;
                        // Single debris blocks need all six neighbours in the local, decorated chunk.
                        int inset = vein.ore == Blocks.ANCIENT_DEBRIS ? 1 : 0;
                        pos.set(cx * 16 + inset + random.nextInt(16 - 2 * inset),
                                random.nextIntBetweenInclusive(vein.bottom, vein.top),
                                cz * 16 + inset + random.nextInt(16 - 2 * inset));
                        for (int n = 0; n < vein.size; n++) {
                            if (n != 0) pos.move(Direction.getRandom(random));
                            if (pos.getY() < vein.bottom || pos.getY() > vein.top) continue;
                            if (ChunkPos.asLong(pos) == center.toLong()) changed |= place.test(pos, vein.ore);
                        }
                    }
                }
            }
        }
        return changed;
    }
}
