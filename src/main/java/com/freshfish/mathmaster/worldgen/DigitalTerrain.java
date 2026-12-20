package com.freshfish.mathmaster.worldgen;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunction.NoiseHolder;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import com.freshfish.mathmaster.worldgen.DigitalGeography.Form;
import com.freshfish.mathmaster.worldgen.DigitalGeography.Site;
import static com.freshfish.mathmaster.worldgen.DigitalGeography.REGION;
import static com.freshfish.mathmaster.worldgen.DigitalGeography.fade;

/** One worker's bounded column cache. No Level, Chunk or mutable random stream is retained. */
final class DigitalTerrain {
    private final NormalNoise noise;
    final DigitalGeography geography;
    private final Column[] columns = new Column[16 * 16];

    DigitalTerrain(NoiseHolder holder) {
        this.noise = java.util.Objects.requireNonNull(holder.noise());
        geography = new DigitalGeography(noise);
    }

    record Column(int x, int z, double surface, int floor, int roof) {
        double density(int y) {
            if (y >= floor && y < roof) return -1;
            return (surface - y) * 0.12;
        }
    }

    Column column(int x, int z, DensityFunction ground) {
        int index = (x & 15) | ((z & 15) << 4);
        Column column = columns[index];
        if (column == null || column.x != x || column.z != z) {
            // Above 88 the existing ground field is affine in Y, including the forest and city blends.
            double base = 100 + ground.compute(new DensityFunction.SinglePointContext(x, 100, z)) / 0.12;
            column = shape(x, z, base);
            columns[index] = column;
        }
        return column;
    }

    private Column shape(int x, int z, double base) {
        double freedom = geography.freedom(x, z, noise);
        if (freedom <= 0) return new Column(x, z, base, 0, 0);
        double warp = noise.getValue(x, 0, z);
        double detail = noise.getValue(x * 4.5, 27, z * 4.5);
        var land = WastelandRelief.sample(noise, x, z, warp);
        double lift = 0;
        Site core = null;
        int rx = Math.floorDiv(x + REGION / 2, REGION), rz = Math.floorDiv(z + REGION / 2, REGION);
        for (int i = rx - 1; i <= rx + 1; i++) {
            for (int j = rz - 1; j <= rz + 1; j++) {
                Site site = geography.site(i, j);
                if (site == null) continue;
                int dx = x - site.x(), dz = z - site.z();
                if (Math.max(Math.abs(dx), Math.abs(dz)) > 600) continue;
                int u = site.along(dx, dz), v = site.across(dx, dz);
                if (Math.abs(u) < 145 && Math.abs(v) < 156) core = site;
                double mountain = rings(site, u, v, warp, detail);
                lift = Math.max(lift, mountain * (site.form() == Form.TWIN_RIDGE ? 1 : 0.44));
            }
        }
        // Even where a dry channel crosses a ridge, it can only cut through the lowest foothills.
        double ordinary = land.height(x, z, base, warp, detail);
        double natural = Math.clamp(ordinary + fade(0, 15, lift) * Math.max(0, base + lift - ordinary), 92, 238);
        if (core == null) return new Column(x, z, base + freedom * (natural - base), 0, 0);
        int u = core.along(x - core.x(), z - core.z()), v = core.across(x - core.x(), z - core.z());
        return DigitalLandmarks.shape(core, x, z, u, v, base, natural, freedom, detail, warp);
    }

    private static double rings(Site site, int u, int v, double warp, double detail) {
        double a = site.focus();
        double p = u + 24 * warp, q = v + 7 * detail + 11 * Math.sin(u * 0.019 + site.phase());
        double r = Math.sqrt(Math.hypot(p - a, q) * Math.hypot(p + a, q)) / a;
        double inner = 1 - fade(0.018, 0.204, Math.abs(r - 0.81));
        double outer = 1 - fade(0.012, 0.186, Math.abs(r - 1.31));
        double foothills = fade(0.4, 0.83, r) * (1 - fade(1.30, 1.56, r));
        // Break the long, smooth crests into outcrops and saddles. Both rings share the same cuts.
        double erosion = 0.72 + 0.33 * Math.sin(u * 0.021 + v * 0.009 + site.phase()) + 0.43 * warp;
        double ledges = 8 * fade(0.35, 0.52, inner + outer + detail * 0.24)
                + 5 * fade(0.76, 0.87, inner + outer + detail * 0.15);
        return (inner * 30 + outer * 49 + ledges + foothills * 12) * Math.clamp(erosion + detail * 0.19, 0.11, 1.27)
                * (1 - fade(550, 600, Math.max(Math.abs(u), Math.abs(v))));
    }
}
