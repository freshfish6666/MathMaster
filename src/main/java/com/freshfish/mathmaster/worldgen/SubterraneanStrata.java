package com.freshfish.mathmaster.worldgen;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import static com.freshfish.mathmaster.worldgen.DigitalGeography.fade;

/** Only the exposed shell of the sea uses secondary rock; the interior stays deepslate. */
public enum SubterraneanStrata implements SurfaceRules.RuleSource {
    INSTANCE;

    public static final KeyDispatchDataCodec<SubterraneanStrata> CODEC = KeyDispatchDataCodec.of(MapCodec.unit(INSTANCE));

    @Override public KeyDispatchDataCodec<SubterraneanStrata> codec() { return CODEC; }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
        return new Rule(SubterraneanSea.forSurface(context.randomState));
    }

    public static boolean isRock(BlockState state) {
        return state.is(Blocks.DEEPSLATE) || state.is(Blocks.BASALT) || state.is(Blocks.BLACKSTONE)
                || state.is(Blocks.TUFF) || state.is(Blocks.ANDESITE) || state.is(Blocks.CALCITE)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
                || state.is(Blocks.DRIPSTONE_BLOCK) || state.is(Blocks.GRANITE);
    }

    // SurfaceSystem visits a column from top to bottom. Neighbouring heights come from the
    // seeded sampler, never from partially generated chunks on a different worker.
    private static final class Rule implements SurfaceRules.SurfaceRule {
        private final SubterraneanSea sea;
        private final NormalNoise noise;
        private SubterraneanSea.Column column;
        private int ceilingLimit, floorLimit;
        private boolean cliff, overhang;
        private double warp, grain, joint, sediment, layer, width;

        Rule(SubterraneanSea sea) {
            this.sea = sea;
            noise = sea.joints();
        }

        private void neighbour(SubterraneanSea.Column next) {
            ceilingLimit = Math.max(ceilingLimit, next.roof() - 1);
            floorLimit = Math.min(floorLimit, next.floor() + 1);
            if (Math.abs(next.floor() - column.floor()) >= 2) cliff = true;
            if (Math.abs(next.roof() - column.roof()) >= 2) overhang = true;
        }

        private void prepare(int x, int z) {
            column = sea.column(x, z);
            ceilingLimit = column.roof() + 1;
            floorLimit = column.floor() - 1;
            cliff = overhang = false;
            neighbour(sea.column(x - 1, z));
            neighbour(sea.column(x + 1, z));
            neighbour(sea.column(x, z - 1));
            neighbour(sea.column(x, z + 1));

            warp = noise.getValue(x * 1.45, 19, z * 1.45);
            grain = noise.getValue(x * 9.5, -41, z * 9.5);
            joint = noise.getValue(x * 3.4, 123, z * 3.4) + 0.38 * grain;
            sediment = noise.getValue(x * 3.2, -66, z * 3.2) + 0.35 * warp;
            // A tilted seam pinches out and slips across faults. Keep the same line on both
            // sides of a headland even when the rock is exposed at different heights.
            layer = 0.18 * x - 0.13 * z + 4.1 * warp + 1.2 * grain + 3 * fade(0.14, 0.37, joint);
            width = 1.45 * fade(-0.28, 0.54, noise.getValue(x * 2.6, 62, z * 2.6)) + 0.22 * grain;
        }

        @Override
        @Nullable
        public BlockState tryApply(int x, int y, int z) {
            if (y < -63 || y >= 54) return null;
            if (column == null || column.x() != x || column.z() != z) prepare(x, z);
            if (y >= column.roof() && y <= ceilingLimit) return roof(y).defaultBlockState();
            if (y <= column.floor() && y >= floorLimit) return bed(y).defaultBlockState();
            return Blocks.DEEPSLATE.defaultBlockState();
        }

        private double seam(int y) {
            return Math.abs(Math.IEEEremainder(y + layer, 20));
        }

        private Block roof(int y) {
            double distance = seam(y);
            if (width > 0.18 && distance < width + 1.1) {
                if (distance < 0.23 * width && width > 0.9 && grain < -0.07) return Blocks.CALCITE;
                if (distance < width && joint < 0.24) return Blocks.ANDESITE;
                return Blocks.TUFF;
            }
            if (joint < -0.41 || (y < 21 && !overhang && joint < -0.07)) return Blocks.BLACKSTONE;
            if (overhang && joint > -0.16) return Blocks.BASALT;
            if (warp + 0.4 * grain > 0.42) return Blocks.TUFF;
            return joint > 0.23 ? Blocks.BASALT : Blocks.DEEPSLATE;
        }

        private Block bed(int y) {
            if (y > 0) return reef(y);
            if (y < -47 && y + 5 * warp + 2 * grain < -49) return Blocks.BLACKSTONE;
            // Gravel only covers a gently sloping, solid sea floor. No falling blocks on the roof.
            if (!cliff && y >= column.floor() - 1) {
                double patch = sediment + 0.42 * grain;
                if (y < -43) return patch > 0.21 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
                if (patch < -0.66 && y > -13) return Blocks.CLAY;
                if (y < -4 && joint > 0.32 && patch < 0.1) return Blocks.DRIPSTONE_BLOCK;
                if (patch < -0.18) return Blocks.GRAVEL;
                if (patch < 0.17) return Blocks.TUFF;
                return patch > 0.51 ? Blocks.BASALT : Blocks.DEEPSLATE;
            }
            double distance = seam(y);
            if (y >= -43 && width > 0.18 && distance < width + 0.47 && sediment > -0.37) {
                if (distance < width * 0.49 && joint > 0.19 && y < -5) return Blocks.GRANITE;
                return sediment > -0.11 ? Blocks.DRIPSTONE_BLOCK : Blocks.TUFF;
            }
            if (y + 4 * warp < -43) return Blocks.BLACKSTONE;
            if (y > -37 && joint < -0.36) return Blocks.TUFF;
            return joint > 0.04 ? Blocks.BASALT : Blocks.DEEPSLATE;
        }

        private Block reef(int y) {
            double exposure = y + 3.2 * warp + 2.6 * grain + 2 * joint;
            if (y < 4 && exposure < 0.77) return Blocks.BLACKSTONE;
            if (y >= 3 && width > 0.33 && seam(y) < width + 0.58) {
                return y > 5 && seam(y) < 0.58 * width ? Blocks.ANDESITE : Blocks.TUFF;
            }
            if (exposure > 10 && joint < 0.23) return Blocks.TUFF;
            if (exposure < 4 || (cliff && joint > 0.14)) return Blocks.BASALT;
            return Blocks.DEEPSLATE;
        }
    }
}
