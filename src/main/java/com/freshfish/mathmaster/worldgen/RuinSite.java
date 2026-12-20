package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.worldgen.WastelandRuinStructure.Variant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;

/** Fit one of the three existing south-facing templates to a bench in its assigned start chunk. */
record RuinSite(int x, int z, int ground, Rotation rotation) {
    private record Candidate(int x, int z, int cost) {}

    static RuinSite choose(GenerationContext context, Variant variant) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        // Keep the dry passes, bridge shoulders and gallery entrances clear of ruins.
        if (DigitalGeography.structures(context.randomState()).near(x, z, 96) != null) return null;
        var router = context.randomState().router();
        var terrain = router.initialDensityWithoutJaggedness();
        var candidates = new ArrayList<Candidate>(9);
        for (int i = -6; i <= 6; i += 6) {
            for (int j = -6; j <= 6; j += 6) {
                int cx = x + i, cz = z + j;
                // The placement's ten possible start chunks occupy [8,152] in a 512-block cell.
                // Keep that interval after shifting, including on the negative side of zero.
                if (!nearCandidate(cx, cz, 0) || !wasteland(router, cx, cz)) continue;
                var sample = heights(context, terrain, cx, cz);
                if (sample[8] - sample[0] > 5) continue;
                int cost = Math.abs(i) + Math.abs(j);
                for (int h : sample) cost += 3 * Math.abs(h - sample[4]);
                candidates.add(new Candidate(cx, cz, cost));
            }
        }
        if (candidates.isEmpty()) return null;
        candidates.sort(Comparator.comparingInt(Candidate::cost));
        var first = Rotation.getRandom(context.random());
        for (var candidate : candidates) {
            // The initial density is just a cheap ranking pass. Check final native heights before committing.
            var h = heights(context, null, candidate.x, candidate.z);
            if (h[0] <= context.chunkGenerator().getSeaLevel() || h[8] - h[0] > 5) continue;
            var facing = approach(terrain, candidate.x, candidate.z, h[4], variant, first);
            if (facing != null) return new RuinSite(candidate.x, candidate.z, h[4], facing);
        }
        return null;
    }

    static boolean nearCandidate(int x, int z, int margin) {
        // Shift before taking the residue so expanded intervals also cover the preceding cell.
        return Math.floorMod(x - 8 + margin, 512) <= 144 + 2 * margin
                && Math.floorMod(z - 8 + margin, 512) <= 144 + 2 * margin;
    }

    private static boolean wasteland(NoiseRouter router, int x, int z) {
        for (int dz = -24; dz <= 24; dz += 12) {
            for (int dx = -24; dx <= 24; dx += 12) {
                int px = x + dx, pz = z + dz;
                var point = new DensityFunction.SinglePointContext(px, 100, pz);
                if ((Math.abs(px - 8) < 96 && Math.abs(pz - 10) < 96)
                        || FractalCityLayout.weight(px, pz) > 0
                        || router.continents().compute(point) >= 0.16
                        || router.temperature().compute(point) >= 0.35) return false;
            }
        }
        return true;
    }

    private static int[] heights(GenerationContext context, DensityFunction estimate, int x, int z) {
        int[] sample = new int[9];
        int index = 0;
        for (int dz = -12; dz <= 12; dz += 12) {
            for (int dx = -12; dx <= 12; dx += 12) {
                sample[index++] = estimate != null ? surface(estimate, x + dx, z + dz)
                        : context.chunkGenerator().getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG,
                                context.heightAccessor(), context.randomState()) - 1;
            }
        }
        Arrays.sort(sample);
        return sample;
    }

    private static int surface(DensityFunction terrain, int x, int z) {
        double density = terrain.compute(new DensityFunction.SinglePointContext(x, 100, z));
        return (int) Math.ceil(100 + density / 0.12) - 1;
    }

    private static Rotation approach(DensityFunction terrain, int x, int z, int ground, Variant variant, Rotation first) {
        int best = Integer.MAX_VALUE;
        Rotation chosen = null;
        for (var turn : Rotation.values()) {
            var rotation = first.getRotated(turn);
            var out = rotation.rotate(Direction.SOUTH);
            int dx = out.getStepX(), dz = out.getStepZ();
            int cost = 0, worst = 0;
            for (int across = -2; across <= 2; across += 2) {
                int previous = ground;
                for (int r = 14; r <= 22; r += 2) {
                    int y = surface(terrain, x + dx * r - dz * across, z + dz * r + dx * across);
                    cost += Math.abs(y - ground) + 2 * Math.abs(y - previous);
                    worst = Math.max(worst, Math.abs(y - ground));
                    previous = y;
                }
            }
            if (worst > 4) continue;
            // A level approach matters most at the buried stairs. Lookouts prefer a falling horizon.
            if (variant != Variant.DRY_CISTERN) {
                int horizon = surface(terrain, x + dx * 40, z + dz * 40);
                cost += Math.clamp(horizon - ground, -8, 12) * (variant == Variant.SIGNAL_TOWER ? 3 : 1);
            }
            if (cost < best) {
                best = cost;
                chosen = rotation;
            }
        }
        return chosen;
    }
}
