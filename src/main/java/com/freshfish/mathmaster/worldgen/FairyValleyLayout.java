package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

public final class FairyValleyLayout {
    public static final ResourceLocation BIOME = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fairy_valley");
    public static final int REGION_SIZE = 384;
    public static final int WATER_LEVEL = 100;
    public static final int CREEK_BOTTOM = 96;
    private static final int HALF_REGION = REGION_SIZE / 2;
    // A density pass visits many columns of one basin. Keep only the last cell per worker.
    private static final ThreadLocal<Basin> LAST = new ThreadLocal<>();

    private FairyValleyLayout() {}

    public static long region(int x, int z) {
        return ChunkPos.asLong(Math.floorDiv(x, REGION_SIZE), Math.floorDiv(z, REGION_SIZE));
    }

    private static int hash(int regionX, int regionZ) {
        int hash = regionX * 73428767 ^ regionZ * 912931;
        return (hash ^ (hash >>> 16)) * 0x45d9f3b;
    }

    public static Shape at(int x, int z) {
        int hash = hash(Math.floorDiv(x, REGION_SIZE), Math.floorDiv(z, REGION_SIZE));
        int u = Math.floorMod(x, REGION_SIZE) - HALF_REGION - ((hash >>> 1 & 63) - 32);
        int v = Math.floorMod(z, REGION_SIZE) - HALF_REGION - ((hash >>> 7 & 63) - 32);
        return (hash & 1) == 0 ? new Shape(u, v) : new Shape(v, -u);
    }

    // Keep the phase key and both meadows fixed even when a neighbouring basin dries out.
    private record Basin(NormalNoise noise, int rx, int rz, boolean wet, double bend, double breadth) {
        static Basin sample(NormalNoise noise, int rx, int rz) {
            int h = hash(rx, rz);
            int x = rx * REGION_SIZE + HALF_REGION + ((h >>> 1 & 63) - 32);
            int z = rz * REGION_SIZE + HALF_REGION + ((h >>> 7 & 63) - 32);
            double divide = noise.getValue(x * 0.16, -215, z * 0.16);
            double rain = noise.getValue(x, 173, z);
            boolean wet = rx == 0 && rz == 0 || FractalCityLayout.distanceToCity(x, z) >= 136
                    && 0.60 * divide - rain < 0.19;
            return new Basin(noise, rx, rz, wet, Math.clamp(noise.getValue(x, -48, z) * 2, -1, 1),
                    Math.clamp(0.5 + rain - divide * 0.4, 0, 1));
        }
    }

    private static Basin basin(int x, int z, NormalNoise noise) {
        int rx = Math.floorDiv(x, REGION_SIZE), rz = Math.floorDiv(z, REGION_SIZE);
        var basin = LAST.get();
        if (basin == null || basin.noise != noise || basin.rx != rx || basin.rz != rz) {
            basin = Basin.sample(noise, rx, rz);
            LAST.set(basin);
        }
        return basin;
    }

    static double reliefFreedom(int x, int z, NormalNoise noise) {
        if (!basin(x, z, noise).wet) return 1;
        Shape shape = at(x, z);
        double distance = Math.hypot(shape.u, shape.v);
        if (distance >= 159) return 1;
        double banks = Math.hypot(Math.max(0, Math.abs(shape.u) - 100), Math.max(0, Math.abs(shape.v - 48) - 21));
        double rise = Mth.lerp(0.85 * weight(x, z, noise), smoothStep(101, 159, distance),
                smoothStep(137, 159, distance));
        return Math.min(smoothStep(0, 40, banks), rise);
    }

    /** Seeded habitat inside the conservative footprint used by structure and landmark reservations. */
    static double weight(int x, int z, NormalNoise noise) {
        if (noise == null) return at(x, z).weight();
        Basin basin = basin(x, z, noise);
        if (!basin.wet) return 0;
        Shape shape = at(x, z);
        int u = shape.u, v = shape.v;
        double limit = shape.weight();
        if (limit <= 0) return 0;
        // Two unequal slopes follow the meandering bottom. The western grove of the arrival valley
        // remains visible from the portal side. Taper before a tree crown could cross a phase seam.
        double drift = 19 * basin.bend * Math.sin(u / 47.0) + 9 * Math.sin(u / 23.0 + basin.bend);
        double width = 107 + 35 * basin.breadth + 14 * Math.cos(v / 26.0 + basin.bend * 3);
        double across = (v - drift) / (v < 0 ? 87 + 51 * basin.breadth : 125 + 13 * basin.bend);
        double along = (u + 13 * Math.sin(v / 39.0)) / width;
        double habitat = 1 - smoothStep(0.57, 1.18, across * across + along * along);
        if (basin.rx == 0 && basin.rz == 0) {
            habitat = Math.max(habitat, 1 - smoothStep(105, 154, Math.hypot(u, v)));
        }
        double banks = 1 - smoothStep(0, 32, Math.hypot(Math.max(0, Math.abs(u) - 100),
                Math.max(0, Math.abs(v - 48) - 21)));
        double clearing = 1 - smoothStep(23, 52, Math.hypot(u + 30, v - 78));
        double rim = 1 - smoothStep(144, 150, Math.max(Math.abs(u), Math.abs(v)));
        return Math.min(limit, rim * Math.max(habitat, Math.max(banks, clearing)));
    }

    public record Shape(int u, int v) {
        public double weight() {
            if (Math.abs(u) >= 158 || Math.abs(v) >= 158) return 0;
            double bentV = (v + 12 * Math.sin(u / 39.0)) / 151.0;
            double width = (u + 6 * Math.sin(v / 23.0)) / 155.0;
            return Mth.clamp((1 - width * width - bentV * bentV) * 3, 0, 1);
        }

        public boolean meadow() {
            return u * u + v * v <= 14 * 14
                    || (u + 30) * (u + 30) + (v - 78) * (v - 78) <= 14 * 14;
        }

        double clearingDistance() {
            return Math.min(Math.hypot(u, v), Math.hypot(u + 30, v - 78));
        }

        double streamDistance() {
            double course = 48 + 13 * Math.sin(u / 33.0) + 3 * Math.sin(u / 11.0);
            return Math.hypot(v - course, Math.max(0, Math.abs(u) - 92));
        }

        public double streamCut() {
            if (Math.abs(u) >= 100 || v < 25 || v > 71) return 0;
            double bank = 1 - smoothStep(2, 7, streamDistance());
            return 4.8 * bank * (1 - smoothStep(76, 100, Math.abs(u)));
        }

        public double elevation() {
            return elevation(streamCut());
        }

        private double elevation(double cut) {
            double roll = (1.65 * Math.sin(u / 22.0) * Math.cos(v / 27.0)
                    + 0.8 * Math.sin((u + v) / 17.0)) * smoothStep(14, 30, Math.hypot(u, v));
            double slope = 5 * smoothStep(20, 125, Math.abs(v)) + 2 * smoothStep(34, 141, Math.abs(u));
            if (u >= -58 && u <= -2 && v >= 50 && v <= 106) {
                double bench = 1 - smoothStep(14, 28, Math.hypot(u + 30, v - 78));
                slope = Mth.lerp(bench, slope, 2.6);
                roll *= 1 - bench;
            }
            return 100.55 + (roll + slope) * (1 - smoothStep(0, 1.2, cut)) - cut;
        }

        public boolean creek(int y) {
            if (y < CREEK_BOTTOM || y >= WATER_LEVEL) return false;
            double cut = streamCut();
            return cut > 0 && elevation(cut) < WATER_LEVEL;
        }
    }

    private static double smoothStep(double start, double end, double value) {
        double t = Mth.clamp((value - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
