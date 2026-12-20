package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.worldgen.DigitalGeography.Site;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.level.levelgen.DensityFunction;

import static com.freshfish.mathmaster.worldgen.DigitalGeography.fade;

/** A warped Voronoi edge network. Columns and sites are bounded caches owned by one density worker. */
final class CaveNetwork {
    private static final int CELL = 113;
    private final long key;
    private final NormalNoise noise;
    private final DigitalGeography geography;
    final CaveEntrances entrances;
    private final Centre[] centres = new Centre[64];
    private final Entry[] columns = new Entry[256];

    CaveNetwork(NormalNoise noise) {
        this.noise = noise;
        key = DigitalGeography.key(noise);
        geography = new DigitalGeography(noise);
        entrances = new CaveEntrances(geography, key);
    }

    private record Centre(int i, int j, double x, double z) {}
    private record Entry(int x, int z, Column value) {}

    // All heights are feet (inclusive) and roof (exclusive). Positive overrides are rock, negative air.
    record Column(int floor, int roof, double pillar, int stair, int vault, int window) {
        static final Column UNCHANGED = new Column(0, 0, 0, 0, 0, 0);

        int override(int y) {
            if (window > y && y >= 101) return -1;
            if (stair != 0) {
                if (y >= stair && y < vault) return -1;
                if (y >= stair - 3 && y < stair) return 1;
            }
            if (floor == 0 || y < floor - 3) return 0;
            // A broad foot and capital meet the roof. The narrow middle is a hyperboloid section.
            if (pillar < 22 && y < roof + 3 && pillar < 3.2 + 0.105 * (y - 79) * (y - 79)) return 1;
            if (y < floor) return 1;
            if (y < roof) return -1;
            if (pillar < 22 && y < roof + 3) return 1;
            return 0;
        }
    }

    Column column(int x, int z, DensityFunction surface) {
        int index = (x & 15) | ((z & 15) << 4);
        Entry entry = columns[index];
        if (entry == null || entry.x != x || entry.z != z) {
            Column original = gallery(x, z);
            var slope = entrances.at(x, z, this, surface);
            entry = new Entry(x, z, slope == null ? original : slope.cut(x, z, original, noise, surface));
            columns[index] = entry;
        }
        return entry.value;
    }

    // Siting must sample the original passages, never re-enter entrance selection.
    Column gallery(int x, int z) {
        double bend = noise.getValue(x * 1.4, 294, z * 1.4);
        double detail = noise.getValue(x * 5.8, -107, z * 5.8);
        Site site = geography.near(x, z, ArchGallery.REACH);
        if (site != null) {
            int u = site.along(x - site.x(), z - site.z());
            int v = site.across(x - site.x(), z - site.z());
            if (Math.abs(u) < 50 && Math.abs(v) < 64) {
                return ArchGallery.interior(site, u, v, detail);
            }
        }

        // Distances to the two closest nuclei give winding passages. The third opens junctions.
        double px = x + 19 * bend, pz = z + 13 * noise.getValue(z * 1.2, -409, x * 1.2);
        int cx = (int) Math.floor(px / CELL), cz = (int) Math.floor(pz / CELL);
        double first = Double.MAX_VALUE, second = Double.MAX_VALUE, third = Double.MAX_VALUE;
        for (int i = cx - 1; i <= cx + 1; i++) {
            for (int j = cz - 1; j <= cz + 1; j++) {
                var centre = centre(i, j);
                double dx = px - centre.x, dz = pz - centre.z;
                double d = dx * dx + dz * dz;
                if (d < first) {
                    third = second;
                    second = first;
                    first = d;
                } else if (d < second) {
                    third = second;
                    second = d;
                } else if (d < third) third = d;
            }
        }
        double nearest = Math.sqrt(first);
        double junction = 1 - fade(3, 21, Math.sqrt(third) - nearest);
        double width = Math.clamp(7.4 + 3.4 * detail + 8.5 * junction, 5, 18);
        double side = (Math.sqrt(second) - nearest) / width;
        double passage = 1 - fade(0.15, 1, side);
        double tie = 1;
        if (site != null) {
            int u = site.along(x - site.x(), z - site.z());
            int v = site.across(x - site.x(), z - site.z());
            // From either side of the nave a crosscut meets the regional galleries.
            double t = fade(50, 95, Math.abs(u));
            double turn = t * (12 * bend + 5 * Math.sin(u / 21.0 + site.phase()));
            double spur = (1 - fade(2, 5.8, Math.abs(v - turn))) * (1 - fade(128, ArchGallery.REACH, Math.abs(u)));
            passage = Math.max(passage, spur);
            tie = fade(52, 82, Math.max(Math.abs(u), Math.abs(v)));
        }
        if (passage <= 0) return Column.UNCHANGED;
        int floor = ArchGallery.FLOOR + (int) Math.round(tie * (2.4 * Math.sin(px / 43) + 1.5 * Math.cos(pz / 28)));
        int height = 3 + (int) Math.round(passage * Math.clamp(4 + 6 * junction + 2 * detail, 2, 10));
        return new Column(floor, floor + height, 100, 0, 0, 0);
    }

    private Centre centre(int i, int j) {
        int index = (i & 7) | ((j & 7) << 3);
        Centre centre = centres[index];
        if (centre == null || centre.i != i || centre.j != j) {
            var random = new java.util.SplittableRandom(key ^ (i * 0x9e3779b97f4a7c15L) ^ (j * 0x632be59bd9b4e019L));
            // Middle half of the cell only. No fourth row of nuclei can reach the passage threshold.
            centre = new Centre(i, j, (i + random.nextDouble(0.25, 0.75)) * CELL,
                    (j + random.nextDouble(0.25, 0.75)) * CELL);
            centres[index] = centre;
        }
        return centre;
    }
}
