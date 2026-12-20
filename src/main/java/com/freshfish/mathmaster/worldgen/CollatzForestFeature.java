package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.block.CollatzSaplingBlock;
import com.freshfish.mathmaster.tree.CollatzTreeFamily;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

public final class CollatzForestFeature extends Feature<NoneFeatureConfiguration> {
    private static final int TREE_SPACING = 10;
    private static final int SEEDLING_SPACING = 19;
    private static final int PATCH_SPACING = 48;
    private static final int HOUSE_RADIUS = 42;
    private static final int APPROACH_WIDTH = 9;
    private static final int APPROACH_END = 67;
    private static final int SEEDLING_GROWTH_BUFFER = 15;
    private static final double FOREST_EDGE = 0.35;
    private static final ResourceKey<NormalNoise.NoiseParameters> RELIEF = ResourceKey.create(
            Registries.NOISE, CollatzForestLayout.BIOME.withPath("digital/relief"));
    private static final CollatzTreeFamily[] COLORS = CollatzTreeFamily.values();
    private static final int[][] SEEDLINGS = {{-5, -3}, {1, -5}, {5, -1}, {-4, 3}, {1, 4}};

    public CollatzForestFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        int minX = context.origin().getX() & ~15;
        int minZ = context.origin().getZ() & ~15;
        int centerX = CollatzForestLayout.center(minX + 8);
        int centerZ = CollatzForestLayout.center(minZ + 8);
        if (!CollatzForestLayout.hasForest(centerX, centerZ)) return false;

        var planting = new Planting(level, centerX, centerZ);
        int x0 = minX - centerX;
        int z0 = minZ - centerZ;
        boolean changed = placeTrees(level, planting, x0, z0);
        changed |= placeSeedlings(level, planting, x0, z0);
        changed |= placeGroundCover(level, planting, x0, z0);
        return changed;
    }

    private static boolean placeTrees(WorldGenLevel level, Planting planting, int x0, int z0) {
        boolean changed = false;
        for (int row = Math.floorDiv(z0 - 1, TREE_SPACING); row <= Math.floorDiv(z0 + 16, TREE_SPACING); row++) {
            int shift = (row & 1) * (TREE_SPACING / 2);
            for (int column = Math.floorDiv(x0 - shift - 1, TREE_SPACING);
                     column <= Math.floorDiv(x0 - shift + 16, TREE_SPACING); column++) {
                var site = planting.treeSite(column, row);
                int x = site.x(), z = site.z();
                if (!insideChunk(x, z, x0, z0)) continue;
                double cover = planting.cover(x, z);
                if (!planting.hasTree(x, z, cover)) continue;
                int worldX = planting.centerX + x, worldZ = planting.centerZ + z;
                var ground = ground(level, worldX, worldZ);
                if (ground == null || !clearOfNeighbours(level, worldX, worldZ, CollatzForestCanopy.CROWN_REACH)) continue;

                var random = planting.random(worldX, 81, worldZ);
                var family = planting.family(x, z, random);
                int tier = (int) (random.nextInt(100) * (0.2 + 0.8 * cover));
                changed |= CollatzForestCanopy.place(level, ground, family, tier, random,
                        planting.centerX, planting.centerZ);
            }
        }
        return changed;
    }

    private static boolean placeSeedlings(WorldGenLevel level, Planting planting, int x0, int z0) {
        boolean changed = false;
        for (int row = Math.floorDiv(z0 - 8, SEEDLING_SPACING); row <= Math.floorDiv(z0 + 23, SEEDLING_SPACING); row++) {
            for (int column = Math.floorDiv(x0 - 8, SEEDLING_SPACING);
                     column <= Math.floorDiv(x0 + 23, SEEDLING_SPACING); column++) {
                int anchorX = column * SEEDLING_SPACING;
                int anchorZ = row * SEEDLING_SPACING;
                var random = planting.random(planting.centerX + anchorX, 25, planting.centerZ + anchorZ);
                if (random.nextInt(10) == 0) continue;
                anchorX += random.nextInt(7) - 3;
                anchorZ += random.nextInt(7) - 3;
                int turns = random.nextInt(4);
                int first = random.nextInt(SEEDLINGS.length);
                int count = 4 + random.nextInt(2);
                for (int i = 0; i < count; i++) {
                    int[] offset = SEEDLINGS[(i + first) % SEEDLINGS.length];
                    int dx = offset[0], dz = offset[1];
                    for (int turn = 0; turn < turns; turn++) {
                        int nextX = -dz;
                        dz = dx;
                        dx = nextX;
                    }
                    int x = anchorX + dx, z = anchorZ + dz;
                    if (!insideChunk(x, z, x0, z0) || reserved(x, z, SEEDLING_GROWTH_BUFFER)
                            || planting.inGlade(x, z) || planting.nearTrunk(x, z)) continue;
                    int worldX = planting.centerX + x, worldZ = planting.centerZ + z;
                    double cover = planting.cover(x, z);
                    if (cover <= 0 || planting.random(worldX, 26, worldZ).nextDouble() > 0.4 + 0.6 * cover) continue;
                    var ground = ground(level, worldX, worldZ);
                    if (ground == null || !clearOfNeighbours(level, worldX, worldZ, SEEDLING_GROWTH_BUFFER)) continue;
                    var family = planting.family(x, z, planting.random(worldX, 36, worldZ));
                    var sapling = family.sapling().defaultBlockState().setValue(CollatzSaplingBlock.NATURAL, true);
                    changed |= level.setBlock(ground, sapling, Block.UPDATE_CLIENTS);
                }
            }
        }
        return changed;
    }

    private static boolean placeGroundCover(WorldGenLevel level, Planting planting, int x0, int z0) {
        var random = planting.random(planting.centerX + x0, 29, planting.centerZ + z0);
        boolean changed = false;
        for (int i = 0; i < 13; i++) {
            int x = x0 + random.nextInt(16), z = z0 + random.nextInt(16);
            int type = random.nextInt(10);
            double density = planting.cover(x, z);
            if (density <= 0 || reserved(x, z, 1) || type >= 4 && planting.inGlade(x, z)) continue;
            var ground = ground(level, planting.centerX + x, planting.centerZ + z);
            if (ground == null) continue;
            var cover = (type < 4 * density ? Blocks.MOSS_CARPET
                    : type < 7 * density ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState();
            if (cover.canSurvive(level, ground)) changed |= level.setBlock(ground, cover, Block.UPDATE_CLIENTS);
        }
        return changed;
    }

    private static boolean insideChunk(int x, int z, int x0, int z0) {
        return x >= x0 && x < x0 + 16 && z >= z0 && z < z0 + 16;
    }

    static boolean reserved(int x, int z, int buffer) {
        return Math.max(Math.abs(x), Math.abs(z)) <= HOUSE_RADIUS + buffer
                || Math.abs(x) <= APPROACH_WIDTH + buffer && z > HOUSE_RADIUS - buffer && z <= APPROACH_END + buffer;
    }

    private static boolean clearOfNeighbours(WorldGenLevel level, int x, int z, int reach) {
        // All surface biomes in this dimension are columnar. Include both quart choices used by
        // BiomeManager's zoom for every possible branch, not just the biome at the root.
        int minX = QuartPos.fromBlock(x - reach - 2), maxX = QuartPos.fromBlock(x + reach - 2) + 1;
        int minZ = QuartPos.fromBlock(z - reach - 2), maxZ = QuartPos.fromBlock(z + reach - 2) + 1;
        int y = QuartPos.fromBlock(100);
        for (int qz = minZ; qz <= maxZ; qz++) {
            for (int qx = minX; qx <= maxX; qx++) {
                // A growing sapling can outlive this generation pass. Beyond its writable 3x3
                // window query the source directly instead of requesting another chunk.
                boolean nearby = Math.abs(QuartPos.toSection(qx) - (x >> 4)) <= 1
                        && Math.abs(QuartPos.toSection(qz) - (z >> 4)) <= 1;
                var biome = nearby ? level.getNoiseBiome(qx, y, qz) : level.getUncachedNoiseBiome(qx, y, qz);
                if (biome.is(FairyValleyLayout.BIOME) || biome.is(FractalCityLayout.BIOME)) return false;
            }
        }
        return true;
    }

    private static BlockPos ground(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        int bottom = Math.max(83, y - 46);
        var pos = new BlockPos.MutableBlockPos();
        for (; y >= bottom; y--) {
            var floor = level.getBlockState(pos.set(x, y - 1, z));
            if (floor.is(BlockTags.DIRT)) {
                pos.setY(y);
                return level.getBlockState(pos).isAir() && level.getBiome(pos).is(CollatzForestLayout.BIOME)
                        ? pos.immutable() : null;
            }
            // A canopy from the adjoining chunk may already overhang this column.
            if (!floor.isAir() && !floor.is(BlockTags.LEAVES) && !isCollatzWood(floor)) return null;
        }
        return null;
    }

    private static boolean isCollatzWood(BlockState state) {
        for (var family : COLORS) {
            if (state.is(family.log()) || state.is(family.node())) return true;
        }
        return false;
    }

    private record Site(int x, int z) {}

    private record Glade(int x, int z, int rx, int rz, int lobe) {
        boolean contains(int blockX, int blockZ) {
            double u = (blockX - x) / (double) rx;
            double v = (blockZ - z) / (double) rz;
            if (u * u + v * v < 1) return true;
            double shoulder = u - lobe * 0.55;
            double rise = v - 0.4;
            return 2.4 * shoulder * shoulder + 3.6 * rise * rise < 1;
        }
    }

    private static final class Planting {
        private final long seed;
        private final int centerX;
        private final int centerZ;
        private final DensityFunction forest;
        private final CollatzGrove grove;
        private final Glade[] glades;

        private Planting(WorldGenLevel level, int centerX, int centerZ) {
            this.seed = level.getSeed();
            this.centerX = centerX;
            this.centerZ = centerZ;
            var state = level.getLevel().getChunkSource().randomState();
            this.forest = state.router().temperature();
            this.grove = CollatzForestLayout.grove(centerX, centerZ, state.getOrCreateNoise(RELIEF));
            var random = random(centerX, 13, centerZ);
            this.glades = new Glade[3];
            for (int i = 0; i < glades.length; i++) {
                var arm = grove.arm(i);
                int along = 81 + random.nextInt(20);
                int x = (int) Math.round(arm.dx() * along - arm.dz() * arm.bend());
                int z = (int) Math.round(arm.dz() * along + arm.dx() * arm.bend());
                glades[i] = new Glade(x, z, 11 + random.nextInt(4), 12 + random.nextInt(4), random.nextBoolean() ? 1 : -1);
            }
        }

        private double cover(int x, int z) {
            // The digital router's temperature is the same bound forest function used by the biome source.
            double weight = forest.compute(new DensityFunction.SinglePointContext(centerX + x, 100, centerZ + z));
            return DigitalGeography.fade(FOREST_EDGE, 0.96, weight);
        }

        private RandomSource random(int x, int salt, int z) {
            return RandomSource.create(seed ^ Mth.getSeed(x, salt, z));
        }

        private Site treeSite(int column, int row) {
            int x = column * TREE_SPACING + (row & 1) * (TREE_SPACING / 2);
            int z = row * TREE_SPACING;
            var random = random(centerX + x, 79, centerZ + z);
            return new Site(x + random.nextInt(3) - 1, z + random.nextInt(3) - 1);
        }

        private boolean hasTree(int x, int z, double cover) {
            return cover > 0 && !reserved(x, z, CollatzForestCanopy.WOOD_RADIUS) && !inGlade(x, z)
                    && random(centerX + x, 80, centerZ + z).nextDouble() < 0.24 + 0.76 * cover;
        }

        private boolean inGlade(int x, int z) {
            for (var glade : glades) {
                if (glade.contains(x, z)) return true;
            }
            return false;
        }

        private boolean nearTrunk(int x, int z) {
            int reach = CollatzForestCanopy.WOOD_RADIUS;
            int search = reach + 1; // Allow for one block of jitter around each lattice coordinate.
            for (int row = Math.floorDiv(z - search, TREE_SPACING); row <= Math.floorDiv(z + search, TREE_SPACING); row++) {
                int shift = (row & 1) * (TREE_SPACING / 2);
                for (int column = Math.floorDiv(x - shift - search, TREE_SPACING);
                         column <= Math.floorDiv(x - shift + search, TREE_SPACING); column++) {
                    var site = treeSite(column, row);
                    int dx = Math.abs(site.x() - x), dz = Math.abs(site.z() - z);
                    boolean trunkOrButtress = dx * dx + dz * dz <= 4 || (dx == 0 || dz == 0) && dx + dz <= reach;
                    if (trunkOrButtress && hasTree(site.x(), site.z(), cover(site.x(), site.z()))) return true;
                }
            }
            return false;
        }

        private CollatzTreeFamily family(int x, int z, RandomSource individual) {
            if (individual.nextInt(5) == 0) return COLORS[individual.nextInt(COLORS.length)];
            int row = Math.floorDiv(z, PATCH_SPACING);
            int column = Math.floorDiv(x, PATCH_SPACING);
            int nearest = Integer.MAX_VALUE;
            int palette = 0;
            for (int nz = row - 1; nz <= row + 1; nz++) {
                for (int nx = column - 1; nx <= column + 1; nx++) {
                    int px = nx * PATCH_SPACING;
                    int pz = nz * PATCH_SPACING;
                    var patch = random(centerX + px, 43, centerZ + pz);
                    int dx = px + 6 + patch.nextInt(PATCH_SPACING - 12) - x;
                    int dz = pz + 6 + patch.nextInt(PATCH_SPACING - 12) - z;
                    int distance = dx * dx + dz * dz;
                    if (distance < nearest) {
                        nearest = distance;
                        // Each arm has a dominant hue. Occasional entire patches swap colour, while
                        // individual trees can still mingle at the seams.
                        palette = patch.nextInt(4) == 0 ? patch.nextInt(COLORS.length) : grove.colour(x + dx, z + dz);
                    }
                }
            }
            return COLORS[palette];
        }
    }
}

