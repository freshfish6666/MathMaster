package com.freshfish.mathmaster.worldgen;

import java.util.SplittableRandom;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Sparse dry descents from the existing surface into existing Voronoi galleries. */
final class CaveEntrances {
    static final int SPACING = 384;
    static final int LENGTH = 46;
    private static final int MAX_BACK = 16;
    private static final int INSET = LENGTH + MAX_BACK + 2;
    private final DigitalGeography atlas;
    private final long key;
    private final Cell[] cells = new Cell[64];

    private record Cell(int i, int j, Slope slope) {}

    CaveEntrances(DigitalGeography atlas, long key) {
        this.atlas = atlas;
        this.key = key;
    }

    // The landing is inset farther than the entire cut. No neighbour search or partial cuts at cell edges.
    Slope at(int x, int z, CaveNetwork network, DensityFunction surface) {
        int i = Math.floorDiv(x + SPACING / 2, SPACING);
        int j = Math.floorDiv(z + SPACING / 2, SPACING);
        int index = (i & 7) | ((j & 7) << 3);
        Cell cell = cells[index];
        if (cell == null || cell.i != i || cell.j != j) {
            cells[index] = cell = new Cell(i, j, find(i, j, network, surface));
        }
        return cell.slope;
    }

    private Slope find(int i, int j, CaveNetwork network, DensityFunction surface) {
        var rng = new SplittableRandom(key ^ 0xe7037ed1a0b428dbL ^ (i * 0x632be59bd9b4e019L) ^ (j * 0x9e3779b97f4a7c15L));
        int reach = SPACING / 2 - INSET;
        Slope fallback = null;
        for (int attempt = 0; attempt < 160; attempt++) {
            int gx = i * SPACING + rng.nextInt(-reach, reach + 1);
            int gz = j * SPACING + rng.nextInt(-reach, reach + 1);
            var core = network.gallery(gx, gz);
            if (core.roof() - core.floor() < 5 || !allowed(gx, gz)) continue;
            int start = rng.nextInt(4);
            for (int turn = 0; turn < 4; turn++) {
                int dir = (start + turn) & 3;
                int dx = dir == 0 ? 1 : dir == 2 ? -1 : 0;
                int dz = dir == 1 ? 1 : dir == 3 ? -1 : 0;
                // Trace back to the near wall. Ending in the middle would plug the gallery with steps.
                int back = 0;
                while (back <= MAX_BACK && network.gallery(gx - (back + 1) * dx, gz - (back + 1) * dz).floor() != 0) back++;
                if (back > MAX_BACK) continue;
                int endX = gx - back * dx, endZ = gz - back * dz;
                int x = endX - LENGTH * dx, z = endZ - LENGTH * dz;
                if (!allowed(x, z) || !allowed(endX, endZ) || !allowed(x + dx * 23, z + dz * 23)) continue;
                int top = feet(surface, x, z);
                if (top < 98 || top > 106) continue;
                int rise = feet(surface, x + 9 * dx, z + 9 * dz) - top;
                if (rise < -1 || rise > 10) continue;
                if (!approach(surface, x, z, dx, dz, top)) continue;
                int bottom = network.gallery(endX, endZ).floor();
                var slope = new Slope(x, z, dx, dz, top, bottom, rng.nextDouble(-4, 4));
                if (!slope.fits(network, surface)) continue;
                if (rise >= 2) return slope;
                if (fallback == null) fallback = slope;
            }
        }
        return fallback;
    }

    // Each of the three checks covers 12 blocks along the axis and 11 across it, including the bend.
    private boolean allowed(int x, int z) {
        int pad = 18;
        if (Math.max(Math.abs(x - 8), Math.abs(z - 10)) <= 96 + pad
                || atlas.near(x, z, ArchGallery.REACH + pad) != null
                || atlas.freedom(x, z, atlas.relief()) < 1) return false;
        int fx = CollatzForestLayout.center(x), fz = CollatzForestLayout.center(z);
        if (Math.hypot(x - fx, z - fz) <= CollatzGrove.RADIUS + pad && CollatzForestLayout.hasForest(fx, fz)) return false;
        // RuinSite allows anchors 8..152 on BOTH axes of a 512-block cell. Reserve their approach too.
        return !RuinSite.nearCandidate(x, z, 40 + pad);
    }

    private static int feet(DensityFunction surface, int x, int z) {
        return (int) Math.ceil(100 + surface.compute(new DensityFunction.SinglePointContext(x, 100, z)) / 0.12);
    }

    private static boolean approach(DensityFunction surface, int x, int z, int dx, int dz, int top) {
        int last = top;
        for (int u = -1; u >= -5; u--) {
            int y = feet(surface, x + u * dx, z + u * dz);
            if (Math.abs(last - y) > 1 || y < 98) return false;
            last = y;
        }
        return true;
    }

    record Slope(int x, int z, int dx, int dz, int top, int bottom, double bend) {
        int xAt(int u) { return x + u * dx; }
        int zAt(int u) { return z + u * dz; }

        private double shift(double t) {
            return bend * Math.sin(Math.PI * t) + 0.85 * Math.sin(4 * Math.PI * t);
        }

        private int aisle(double t) {
            return top - (int) Math.round((top - bottom) * t);
        }

        private boolean fits(CaveNetwork network, DensityFunction surface) {
            for (int u = 1; u < LENGTH; u++) {
                double t = (double) u / LENGTH;
                int v = (int) Math.round(shift(t));
                int bx = xAt(u) - dz * v, bz = zAt(u) + dx * v;
                if (u <= 24) {
                    int ground = feet(surface, bx, bz);
                    if (ground < aisle(t) || (u <= 2 && ground > 108)) return false;
                }
                if (aisle(t) < 79 && network.gallery(bx, bz).floor() != 0) return false;
            }
            return true;
        }

        CaveNetwork.Column cut(int bx, int bz, CaveNetwork.Column original, NormalNoise noise, DensityFunction surface) {
            int u = (bx - x) * dx + (bz - z) * dz;
            int v = (bz - z) * dx - (bx - x) * dz;
            // Stop just before the original passage. Its walking surface and headroom stay intact.
            if (u < 0 || u >= LENGTH || Math.abs(v) > 11) return original;
            double t = (double) u / LENGTH;
            double off = Math.abs(v - shift(t));
            double grain = noise.getValue(bx * 7.1, -206, bz * 7.1);
            double width = Math.clamp(3.6 + 1.8 * Math.cos(4.2 * t) + 1.7 * grain, 2.6, 6.0);
            if (off >= width) return original;

            int aisle = aisle(t);
            double edge = off / width;
            int stair = aisle + (int) (2 * edge * edge);
            int vault = aisle + 4 + (int) Math.round((3.5 - 2 * t + grain) * Math.sqrt(1 - edge * edge));
            if (u < 16) {
                // Remove wafer-thin caps at the lip. The height sampler never reads the carved density.
                int ground = feet(surface, bx, bz);
                if (ground <= vault + 2) vault = Math.max(vault, ground);
                if (ground < stair) stair = Math.max(aisle, ground);
            }
            // Existing passages below a crossing retain three clear blocks above the walking floor.
            if (original.floor() != 0 && stair < original.floor() + 6) return original;
            return new CaveNetwork.Column(original.floor(), original.roof(), original.pillar(), stair,
                    Math.min(110, vault), 0);
        }
    }
}
