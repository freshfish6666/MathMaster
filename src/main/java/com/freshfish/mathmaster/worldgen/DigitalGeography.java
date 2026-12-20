package com.freshfish.mathmaster.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Bounded, order-independent placement. Each sampler belongs to one worldgen worker. */
final class DigitalGeography {
    static final int REGION = 1280;
    static final int SEPARATION = 768;
    private static final int JITTER = (REGION - SEPARATION) / 2;
    private static final int COURT_STEP = 384;
    private static final ResourceKey<NormalNoise.NoiseParameters> RELIEF = ResourceKey.create(
            Registries.NOISE, CollatzForestLayout.BIOME.withPath("digital/relief"));
    private static final ThreadLocal<DigitalGeography> STRUCTURES = new ThreadLocal<>();
    private final NormalNoise relief;
    private final long key;
    private final Site first;
    private final Cell[] cells = new Cell[64];
    private final Court[] courts = new Court[256];
    private final Court[] sites = new Court[256];

    enum Form { TWIN_RIDGE, TERNARY_CLIFF }

    record Site(int x, int z, Form form, boolean swap, double focus, double phase) {
        int along(int dx, int dz) { return swap ? dz : dx; }
        int across(int dx, int dz) { return swap ? dx : dz; }
    }

    private record Cell(int x, int z, Site site) {}
    private record Court(int x, int z, boolean present) {}

    DigitalGeography(NormalNoise relief) {
        this.relief = relief;
        this.key = key(relief);
        this.first = firstSite();
    }

    static DigitalGeography structures(RandomState state) {
        var noise = state.getOrCreateNoise(RELIEF);
        var sampler = STRUCTURES.get();
        if (sampler == null || sampler.relief != noise) {
            sampler = new DigitalGeography(noise);
            STRUCTURES.set(sampler);
        }
        return sampler;
    }

    NormalNoise relief() { return relief; }

    static long key(NormalNoise noise) {
        // Both the surface and the deep galleries must resolve the same landmark without a level lookup.
        long a = Math.round(noise.getValue(71, 0, -137) * 0x1.0p30);
        long b = Math.round(noise.getValue(-997, 0, 367) * 0x1.0p30);
        return (a << 32) ^ (b & 0xffffffffL);
    }

    Site near(int x, int z, int reach) {
        // Only the initial saddle can leave its own cell. Other centres have a 384-block inset.
        if (within(first, x, z, reach)) return first;
        int rx = Math.floorDiv(x + REGION / 2, REGION), rz = Math.floorDiv(z + REGION / 2, REGION);
        if (Math.abs(x - rx * REGION) > JITTER + reach || Math.abs(z - rz * REGION) > JITTER + reach) return null;
        var local = site(rx, rz);
        return within(local, x, z, reach) ? local : null;
    }

    private static boolean within(Site site, int x, int z, int reach) {
        return site != null && Math.abs(site.x - x) <= reach && Math.abs(site.z - z) <= reach;
    }

    Site site(int rx, int rz) {
        if (rx == 0 && rz == 0) return first;
        int index = (rx & 7) + ((rz & 7) << 3);
        Cell cell = cells[index];
        if (cell == null || cell.x != rx || cell.z != rz) {
            cell = new Cell(rx, rz, place(rx, rz));
            cells[index] = cell;
        }
        return cell.site;
    }

    private Site place(int rx, int rz) {
        var random = new SplittableRandom(key ^ (rx * 0x632be59bd9b4e019L) ^ (rz * 0x9e3779b97f4a7c15L));
        Form form = random.nextBoolean() ? Form.TWIN_RIDGE : Form.TERNARY_CLIFF;
        // Non-origin candidates stay inside an inset square. Even neighbouring extremes are 768 apart.
        for (int attempt = 0; attempt < 64; attempt++) {
            int x = rx * REGION + random.nextInt(-JITTER, JITTER + 1);
            int z = rz * REGION + random.nextInt(-JITTER, JITTER + 1);
            if (first != null && Math.hypot(x - first.x, z - first.z) < SEPARATION) continue;
            boolean swap = random.nextBoolean();
            if (fits(x, z, form, swap)) return create(x, z, form, swap, random);
        }
        return null;
    }

    private Site firstSite() {
        // Reference lines are only used to rank sites. Nothing builds a road or changes a destination.
        List<Direction> destinations = new ArrayList<>();
        for (int i = -3; i <= 3; i++) {
            for (int j = -3; j <= 3; j++) {
                int x = i * COURT_STEP + 8, z = j * COURT_STEP + 8;
                if (courtAt(x, z) || (i % 2 == 0 && j % 2 == 0 && CollatzForestLayout.hasForest(x, z))) {
                    destinations.add(new Direction(x - 8, z - 10));
                }
            }
        }
        for (int i = -1; i <= 0; i++) {
            for (int j = -1; j <= 0; j++) {
                destinations.add(new Direction(i * FractalCityLayout.PERIOD + FractalCityLayout.CENTER_X - 8,
                        j * FractalCityLayout.PERIOD + FractalCityLayout.CENTER_Z - 10));
            }
        }
        var random = new SplittableRandom(key);
        Site fallback = null;
        for (int attempt = 0; attempt < 256; attempt++) {
            double angle = random.nextDouble(2 * Math.PI);
            double radius = random.nextDouble(640, 1024);
            int x = 8 + (int) Math.round(radius * Math.cos(angle));
            int z = 10 + (int) Math.round(radius * Math.sin(angle));
            double distance = Double.MAX_VALUE;
            for (Direction target : destinations) distance = Math.min(distance, target.distance(x - 8, z - 10));
            if (distance < 136) continue;
            boolean swap = Math.abs(x) < Math.abs(z);
            if (!fits(x, z, Form.TWIN_RIDGE, swap)) continue;
            Site site = create(x, z, Form.TWIN_RIDGE, swap, random);
            if (distance <= 200) return site;
            if (fallback == null) fallback = site;
        }
        return fallback;
    }

    private record Direction(int x, int z) {
        double distance(int dx, int dz) {
            double t = Math.clamp((double) (dx * x + dz * z) / (x * x + z * z), 0, 1);
            return Math.hypot(dx - t * x, dz - t * z);
        }
    }

    private static Site create(int x, int z, Form form, boolean swap, SplittableRandom random) {
        return new Site(x, z, form, swap, random.nextDouble(218, 301), random.nextDouble(2 * Math.PI));
    }

    private boolean fits(int x, int z, Form form, boolean swap) {
        // Protect both mouths and the side windows. Final blending is still evaluated per column.
        int width = form == Form.TERNARY_CLIFF ? 36 : 20;
        for (int u = -32; u <= 32; u += 8) {
            for (int v = -width; v <= width; v += 8) {
                if (freedom(x + (swap ? v : u), z + (swap ? u : v), null) < 1) return false;
            }
        }
        for (int u = -48; u <= 48; u += 4) {
            if (freedom(x + (swap ? 0 : u), z + (swap ? u : 0), null) < 1) return false;
        }
        return true;
    }

    // This conservative reservation also fixes the first mountain's bearing. It never queries a mountain.
    private boolean courtAt(int x, int z) {
        int i = (Math.floorDiv(x, COURT_STEP) & 15) | ((Math.floorDiv(z, COURT_STEP) & 15) << 4);
        Court court = courts[i];
        if (court == null || court.x != x || court.z != z) {
            court = new Court(x, z, ReturningCourtStructure.allowsSite(x, z));
            courts[i] = court;
        }
        return court.present;
    }

    boolean courtSite(int x, int z) {
        int index = (Math.floorDiv(x, COURT_STEP) & 15) | ((Math.floorDiv(z, COURT_STEP) & 15) << 4);
        Court site = sites[index];
        if (site == null || site.x != x || site.z != z) {
            site = new Court(x, z, courtAt(x, z) || dryBench(x, z));
            sites[index] = site;
        }
        return site.present;
    }

    private boolean dryBench(int x, int z) {
        // Fill isolated gaps only. Alternating grid cells cannot add two adjacent courts.
        if (((Math.floorDiv(x, COURT_STEP) + Math.floorDiv(z, COURT_STEP)) & 1) == 0
                || FractalCityLayout.distanceToCity(x, z) < 116) return false;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                if (courtAt(x + i * COURT_STEP, z + j * COURT_STEP)) return false;
            }
        }
        // An odd grid cell is at least 384 blocks from a treehouse. Check the whole rim against
        // the actual wet basins. Their shape is contained in their 384-block phase cell.
        for (int i = -96; i <= 96; i += 8) {
            if (FairyValleyLayout.weight(x + i, z - 96, relief) >= 0.16
                    || FairyValleyLayout.weight(x + i, z + 96, relief) >= 0.16
                    || FairyValleyLayout.weight(x - 96, z + i, relief) >= 0.16
                    || FairyValleyLayout.weight(x + 96, z + i, relief) >= 0.16) return false;
        }
        // Calling near() is safe here: fits() only consults the original unseeded reservation.
        return near(x, z, 156 + 156) == null;
    }

    // Keep old heights at the portal, both levels of each city, the house apron and the whole court.
    double freedom(int x, int z, NormalNoise noise) {
        // Keep the original exclusion for landmark placement. Only low relief enters the first vista.
        double distance = Math.hypot(x - 8, z - 10);
        double w = noise == null ? fade(96, 174, distance) : fade(18, 34, distance);
        w = Math.min(w, FractalCityLayout.reliefFreedom(x, z, key));
        if (w == 0) return 0;
        int fx = CollatzForestLayout.center(x), fz = CollatzForestLayout.center(z);
        int df = Math.max(Math.abs(x - fx), Math.abs(z - fz));
        if (df < 144 && CollatzForestLayout.hasForest(fx, fz)) w = Math.min(w, fade(72, 144, df));
        int cx = Math.floorDiv(x - 8 + COURT_STEP / 2, COURT_STEP) * COURT_STEP + 8;
        int cz = Math.floorDiv(z - 8 + COURT_STEP / 2, COURT_STEP) * COURT_STEP + 8;
        int dc = Math.max(Math.abs(x - cx), Math.abs(z - cz));
        if (dc < 156 && (noise == null ? courtAt(cx, cz) : courtSite(cx, cz))) {
            if (dc <= 96) return 0;
            double t = (dc - 96) / 60.0;
            // Round the four corners outside the reserved ground. Leave the exits at the cardinal axes low.
            double corner = Math.hypot(Math.max(0, Math.abs(x - cx) - 96), Math.max(0, Math.abs(z - cz) - 96));
            double edge = dc + (corner - (dc - 96)) * (1 - t);
            w = Math.min(w, fade(96, 156, edge));
        }
        // Siting uses the original reservation even for dry cells, so the same seed keeps its wonders.
        // Only actual wet basins lower the surrounding uplands during the terrain pass.
        if (noise != null) return Math.min(w, FairyValleyLayout.reliefFreedom(x, z, noise));
        var valley = FairyValleyLayout.at(x, z);
        // A smooth falloff inside each 384-block cell prevents cliffs at the phase boundary.
        int u = Math.abs(valley.u()), v = valley.v();
        double creek = Math.hypot(Math.max(0, u - 139), Math.max(0, Math.abs(v - 48) - 20));
        w = Math.min(w, fade(3, 20, creek));
        w = Math.min(w, fade(113, 159, Math.hypot(u, v)));
        return w;
    }

    static double fade(double low, double high, double value) {
        double t = Math.clamp((value - low) / (high - low), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
