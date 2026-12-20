package com.freshfish.mathmaster.worldgen;

import net.minecraft.world.level.levelgen.synth.NormalNoise;

import static com.freshfish.mathmaster.worldgen.DigitalGeography.fade;

/** The same drainage field shapes the valley floor and locates its gravel bed during the surface pass. */
record WastelandRelief(double bend, double channel, double shelf) {
    static WastelandRelief sample(NormalNoise noise, int x, int z, double warp) {
        double bend = noise.getValue(x * 0.44, 83, z * 0.44);
        double channel = noise.getValue(x * 0.61 + 11 * warp, 439, z * 0.61 + 14 * bend);
        double shelf = noise.getValue(x * 0.76, -411, z * 0.76);
        return new WastelandRelief(bend, Math.abs(channel), shelf);
    }

    double height(int x, int z, double base, double warp, double detail) {
        // Broad quiet stretches, then one or two hard sandstone benches. A softer end can be climbed.
        double edge = shelf + 0.12 * warp + 0.054 * detail;
        double ramp = fade(0.04, 0.35, bend);
        double benches = 7.5 * fade(0.161 - 0.09 * ramp, 0.185 + 0.08 * ramp, edge)
                + 8.5 * fade(0.38 - 0.08 * ramp, 0.418 + 0.09 * ramp, edge);
        double a = (x * 0.84 + z * 0.54) * 0.059 + warp * 2.9;
        double b = (z * 0.84 - x * 0.54) * 0.046 + bend * 3.7;
        double broken = fade(0.17, 0.49, bend - 0.19 * shelf);
        double waves = broken * (7 + 10 * Math.sin(a) * Math.cos(b) + 4 * detail);
        double rise = benches + waves + 2.1 * warp + 0.75 * detail;

        // A dry wash has a shallow floor and a wider floodplain. Its banks cut into both plateaus
        // and standing waves instead of following every crest. The creek uses its own protected mask.
        double bank = fade(0.027, 0.134, channel);
        double bed = fade(0.013, 0.055, channel);
        double bottom = 98.6 + (base - 100) * 0.63 + 0.85 * detail;
        double natural = Math.max(93, bottom + bank * (base + rise - bottom) - 1.45 * (1 - bed));
        if (Math.abs(x - 8) >= 94 || Math.abs(z - 10) >= 94) return natural;
        // The gate faces south. Open towards the first meadow and let one short ledge turn
        // away on the west bank. The gate itself and all five landing columns stay untouched.
        double extent = fade(46, 94, Math.hypot(x - 8, z - 10));
        double cut = -x - 8 + 7 * warp + 3.7 * Math.sin((z - 18) / 11.0) + 1.3 * detail;
        double wall = (5.4 + 1.9 * bend) * fade(0, 2.6, cut) + 2.8 * fade(7, 11, cut + 3 * warp);
        double ledge = wall * fade(13, 31, z + 4 * warp) * (1 - fade(47, 73, cut));
        return base + ledge * (1 - extent) + (natural - base) * extent;
    }
}
