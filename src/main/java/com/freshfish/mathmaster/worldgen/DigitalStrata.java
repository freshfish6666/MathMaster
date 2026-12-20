package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.worldgen.DigitalGeography.Form;
import com.mojang.serialization.MapCodec;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceRules;

import javax.annotation.Nullable;

import static com.freshfish.mathmaster.worldgen.DigitalGeography.fade;

/** SurfaceSystem runs this on default stone, before structures and vegetation. */
public enum DigitalStrata implements SurfaceRules.RuleSource {
    INSTANCE;

    public static final KeyDispatchDataCodec<DigitalStrata> CODEC = KeyDispatchDataCodec.of(MapCodec.unit(INSTANCE));

    @Override public KeyDispatchDataCodec<DigitalStrata> codec() { return CODEC; }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
        return new Rule(context.randomState);
    }

    // Keep this local to digital habitats. Adding terracotta to the global stone tag would also
    // allow unrelated ores and features to replace the walls in other dimensions.
    public static boolean isRock(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.CALCITE)
                || state.is(Blocks.TERRACOTTA) || state.is(Blocks.WHITE_TERRACOTTA)
                || state.is(Blocks.LIGHT_GRAY_TERRACOTTA) || state.is(Blocks.BROWN_TERRACOTTA)
                || state.is(Blocks.RED_TERRACOTTA) || state.is(Blocks.ORANGE_TERRACOTTA)
                || state.is(Blocks.RED_SANDSTONE);
    }

    private enum Face { SOIL, WASH, SANDSTONE, FIN, SCREE, CHALK }

    // One instance per surface pass. All slope samples (including the two-block rim) come from
    // the same seeded router. During SURFACE the neighbouring chunk need not even have heights.
    private static final class Rule implements SurfaceRules.SurfaceRule {
        private final DigitalGeography atlas;
        private final DensityFunction relief;
        private final DensityFunction forest;
        // A 16-wide pass plus a two-block rim fits without any modulo collisions.
        private final short[] heights = new short[32 * 32];
        private int lastX = Integer.MIN_VALUE, lastZ;
        private int top, offset, toe;
        private double grain, bedDistance, faultAxis, fracture;
        private boolean valley;
        private Face face;

        Rule(RandomState random) {
            atlas = DigitalGeography.structures(random);
            relief = random.router().initialDensityWithoutJaggedness();
            forest = random.router().temperature();
        }

        private int height(int x, int z) {
            int key = (x & 31) + ((z & 31) << 5);
            if (heights[key] == 0) {
                double density = relief.compute(new SinglePointContext(x, 100, z));
                heights[key] = (short) (Math.ceil(100 + density / 0.12) - 1);
            }
            return heights[key];
        }

        private void column(int x, int z) {
            lastX = x;
            lastZ = z;
            face = Face.SOIL;
            valley = false;
            var noise = atlas.relief();
            double freedom = atlas.freedom(x, z, noise);
            if (freedom < 0.1) return;

            top = height(x, z);
            int low = Math.min(Math.min(height(x - 2, z), height(x + 2, z)),
                    Math.min(height(x, z - 2), height(x, z + 2)));
            int drop = top - low;
            double warp = noise.getValue(x, 0, z);
            grain = noise.getValue(x * 6.7, 51, z * 6.7);
            var site = atlas.near(x, z, 160);
            if (site != null) {
                int u = site.along(x - site.x(), z - site.z());
                int v = site.across(x - site.x(), z - site.z());
                double distance = Math.hypot(u, v * 0.92);
                if (distance < 86 + 22 * warp) {
                    // Keep the floor treatment independent of the overhead deck's footprint.
                    valley = Math.abs(v) < 24 && Math.abs(u) < 63;
                    if (valley) {
                        double drift = 4.7 * Math.sin(u * 0.105 + site.phase()) + 5 * warp;
                        bedDistance = Math.abs(v - drift) - 3.1 - 3.2 * grain + 5 * fade(45, 63, Math.abs(u));
                    }
                    if (top < 102) return;
                    if (site.form() == Form.TERNARY_CLIFF) {
                        face = Face.FIN;
                        // A broken oblique mineral seam is exposed on the inner face of the first blade.
                        faultAxis = u + 27 + 0.24 * (Math.abs(v) - 17) + 3 * warp;
                        fracture = v + 27 - 4 * warp;
                        return;
                    }
                    face = Face.SANDSTONE;
                    // One pale bed follows the bridge above the valley. It continues into both abutments.
                    offset = (int) Math.round(3.8 * warp + 1.3 * grain
                            - 5.5 * fade(1, 31, Math.abs(v)) + 0.09 * u);
                    toe = 103 + (int) Math.round(4 * warp + 3 * grain);
                    return;
                }
            }

            boolean arrival = Math.hypot(x - 8, z - 10) < 53;
            if (arrival && drop < 2) return;
            if (drop >= 2 || top >= 118 + 8 * warp || (drop == 1 && grain > 0.32)) {
                if (FairyValleyLayout.reliefFreedom(x, z, noise) < 0.93) {
                    face = Face.CHALK;
                } else if (FractalCityLayout.distanceToCity(x, z) < 65 + 18 * warp
                        || forest.compute(new SinglePointContext(x, 100, z)) > 0.09) {
                    face = Face.SCREE;
                } else {
                    face = Face.SANDSTONE;
                }
                offset = (int) Math.round(7 * warp + 1.2 * grain + 4 * noise.getValue(z * 0.61, -297, x * 0.61));
                toe = 101 + (int) Math.round(5 * warp + 1.8 * grain);
            } else if (freedom > 0.53 && top < 110 && forest.compute(new SinglePointContext(x, 100, z)) < 0.09
                    && WastelandRelief.sample(noise, x, z, warp).channel() < 0.014 + 0.022 * grain) {
                face = Face.WASH;
            }
        }

        @Nullable
        @Override
        public BlockState tryApply(int x, int y, int z) {
            if (y < 90) return null;
            if (lastX != x || lastZ != z) column(x, z);
            if (valley && y == 100) {
                if (bedDistance < 0) return (grain < 0.10 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState();
                if (bedDistance < 2.5 || grain < -0.32) return Blocks.COARSE_DIRT.defaultBlockState();
                return null;
            }
            if (face == Face.SOIL || (y < 97 && y < top - 4)) return null;
            if (face == Face.WASH) {
                if (y != top) return null;
                // Only place falling material above the fully solid part of the dry wash.
                return (grain < -0.15 || top < 99 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState();
            }
            return switch (face) {
                case FIN -> blade(y).defaultBlockState();
                case CHALK -> (grain < -0.12 ? Blocks.CALCITE : Blocks.WHITE_TERRACOTTA).defaultBlockState();
                case SCREE -> (grain < 0.1 ? Blocks.TUFF : Blocks.ANDESITE).defaultBlockState();
                default -> sandstone(y).defaultBlockState();
            };
        }

        private Block sandstone(int y) {
            if (y <= toe) return grain < -0.18 ? Blocks.TUFF : Blocks.BROWN_TERRACOTTA;
            // Vary the thickness of the silt lenses, not the colour of every block independently.
            int bed = Math.floorMod(y + offset - 132, 47);
            if ((bed <= 1 && grain > -0.42) || (bed == 2 && grain > 0.24)) return Blocks.WHITE_TERRACOTTA;
            if (bed < 6 || bed >= 45) return Blocks.ORANGE_TERRACOTTA;
            if (bed < 12 || bed >= 38) return Blocks.TERRACOTTA;
            if (bed < 16) return grain > 0.22 ? Blocks.TERRACOTTA : Blocks.BROWN_TERRACOTTA;
            if (bed < 19) return Blocks.TERRACOTTA;
            if (bed < 22) return Blocks.LIGHT_GRAY_TERRACOTTA;
            if (bed < 24 && grain > 0.16) return Blocks.RED_SANDSTONE;
            if (bed < 32) return Blocks.TERRACOTTA;
            return grain < -0.29 ? Blocks.TERRACOTTA : Blocks.RED_TERRACOTTA;
        }

        private Block blade(int y) {
            double fault = fracture + 0.12 * (y - 138) + 3.2 * Math.sin(y * 0.092);
            if (faultAxis < -1.8 && faultAxis > -24 && y > 111 + 7 * grain
                    && y < 171 + 9 * grain && Math.abs(fault) < 1.35 + 0.6 * grain) {
                return Blocks.CALCITE;
            }
            double facet = grain + 0.21 * Math.sin(faultAxis * 0.76 + y * 0.066);
            return y < 105 + 9 * grain || facet > 0.22 ? Blocks.TUFF : Blocks.DEEPSLATE;
        }
    }
}
