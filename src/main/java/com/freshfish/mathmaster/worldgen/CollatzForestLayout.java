package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

public final class CollatzForestLayout {
    public static final ResourceLocation BIOME = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "collatz_forest");
    private static final int CELL = 768;
    private static final int OFFSET = 8;
    private static final int HALF = CELL / 2;

    private CollatzForestLayout() {}

    public static int center(int block) {
        return block - (Math.floorMod(block - OFFSET + HALF, CELL) - HALF);
    }

    public static boolean hasForest(int x, int z) {
        if (x == OFFSET && z == OFFSET) return false;
        // The city occupies a broad square. This also keeps the house out of its transition ring.
        for (int dz = -80; dz <= 80; dz += 80) {
            for (int dx = -80; dx <= 80; dx += 80) {
                if (FractalCityLayout.weight(x + dx, z + dz) > 0.0) return false;
            }
        }
        return FairyValleyLayout.at(x, z).weight() < 0.16;
    }

    /** Original footprint for unseeded court / landmark reservations and data without a noise field. */
    public static double weight(int x, int z) {
        int dx = x - center(x), dz = z - center(z);
        if (Math.abs(dx) >= 158 || Math.abs(dz) >= 158) return 0;
        double u = (dx + 10 * Math.sin(dz / 35.0)) / 144.0;
        double v = (dz + 9 * Math.sin(dx / 31.0)) / 135.0;
        double shape = 1 - u * u - v * v;
        if (shape <= 0 || !hasForest(x - dx, z - dz) || FairyValleyLayout.at(x, z).weight() >= 0.16
                || FractalCityLayout.weight(x, z) >= 0.18) return 0;
        return Mth.clamp(shape * 3, 0, 1);
    }

    static CollatzGrove grove(int x, int z, NormalNoise noise) {
        long variation = Math.round(noise.getValue(x, 183, z) * 0x1.0p30);
        return new CollatzGrove(variation ^ Mth.getSeed(x, 47, z));
    }

    public static final class Density implements DensityFunction.SimpleFunction {
        public static final KeyDispatchDataCodec<Density> CODEC = KeyDispatchDataCodec.of(
                NoiseHolder.CODEC.optionalFieldOf("noise").xmap(Density::new, density -> density.holder));
        private final Optional<NoiseHolder> holder;
        // Sampling is often by column across many Y values. Keep only the last cell per worker.
        private final ThreadLocal<Cell> recent = new ThreadLocal<>();
        private record Cell(int x, int z, CollatzGrove grove) {}

        private Density(Optional<NoiseHolder> holder) {
            this.holder = holder;
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            if (holder.isEmpty()) return visitor.apply(this);
            var mapped = visitor.visitNoise(holder.get());
            return visitor.apply(mapped == holder.get() ? this : new Density(Optional.of(mapped)));
        }

        @Override
        public double compute(FunctionContext context) {
            int x = context.blockX(), z = context.blockZ();
            if (holder.isEmpty() || holder.get().noise() == null) return weight(x, z);
            int cx = center(x), cz = center(z);
            int dx = x - cx, dz = z - cz;
            if (dx * dx + dz * dz >= CollatzGrove.RADIUS * CollatzGrove.RADIUS) return 0;
            var noise = holder.get().noise();
            Cell cell = recent.get();
            if (cell == null || cell.x != cx || cell.z != cz) {
                cell = new Cell(cx, cz, hasForest(cx, cz) ? grove(cx, cz, noise) : null);
                recent.set(cell);
            }
            if (cell.grove == null) return 0;
            double cover = cell.grove.weight(dx, dz);
            if (cover <= 0 || FractalCityLayout.weight(x, z) >= 0.18
                    || FairyValleyLayout.weight(x, z, noise) >= 0.16) return 0;
            return cover;
        }

        @Override public double minValue() { return 0; }
        @Override public double maxValue() { return 1; }
        @Override public KeyDispatchDataCodec<Density> codec() { return CODEC; }
    }
}
