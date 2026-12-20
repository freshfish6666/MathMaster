package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.worldgen.DigitalGeography.Form;
import com.freshfish.mathmaster.worldgen.DigitalGeography.Site;
import com.freshfish.mathmaster.worldgen.DigitalTerrain.Column;

import static com.freshfish.mathmaster.worldgen.DigitalGeography.fade;

/** Local coordinates run along the dry pass (u) and across it (v). No neighbouring chunk reads. */
final class DigitalLandmarks {
    private static final double VALLEY = 100.55;

    private DigitalLandmarks() {}

    static Column shape(Site site, int x, int z, int u, int v, double base, double natural,
                        double freedom, double detail, double warp) {
        double radius = Math.hypot(u / 143.0, v / 154.0);
        double weight = 1 - fade(0.44, 1, radius);
        if (weight == 0) return new Column(x, z, base + freedom * (natural - base), 0, 0);
        double phase = site.phase();
        double weather = 1.8 * detail + warp + Math.sin(0.33 * u + 0.17 * v + phase)
                + 0.48 * Math.sin(0.81 * v - 0.74 * u + phase);
        return site.form() == Form.TWIN_RIDGE
                ? bridge(x, z, u, v, base, natural, weight, freedom, phase, weather)
                : fins(x, z, u, v, base, natural, weight, freedom, phase, weather);
    }

    private static Column bridge(int x, int z, int u, int v, double base, double natural,
                                 double weight, double freedom, double phase, double weather) {
        // The deck follows a crooked bedding plane. It flares into a mesa at one end and
        // curls over a narrow spur at the other. The underside is cut only under this lip.
        boolean mesa = v < 0;
        int r = Math.abs(v);
        int side = mesa ? -u : u;
        double axis = 0.17 * v + 1.3 * Math.sin(v * 0.19) + Math.sin(phase) * fade(0, 18, r);
        double d = Math.abs(u - axis);
        double spring = mesa ? 24 : 28;
        double root = fade(6, spring + 3, r);
        double width = 3.6 + (mesa ? 9.5 : 2.5) * root + 0.44 * weather;
        double lip = Math.max(0, r - 31);
        if (!mesa) width -= 0.25 * lip * lip;
        double rim = fade(1.6, Math.max(3, width + 1), d);
        double crown = 33 + 5.5 * fade(1, 31, r) + rim * (1.2 * weather - 2.2);
        double hinge = r - spring + 0.6 * weather - 0.15 * d;
        double height = 0;
        int roof = 0;
        if (d < (r < 32 ? Math.max(2.5, width) : width)) {
            height = crown;
            double thickness = 4.3 + (mesa ? 10.5 : 2.3) * root - 2 * rim + 0.65 * weather;
            double support = fade(mesa ? -10 : -7, 0, hinge);
            if (!mesa) support *= 1 - fade(2, 5, hinge);
            roof = 101 + (int) Math.round((1 - support) * (crown - Math.max(2.8, thickness)));
        }

        // The two shoulders turn away from one another. Their long backs are walkable
        // from opposite ends of the pass, leaving the front of the pier exposed.
        double back = 38.5 - 0.92 * Math.abs(side - 4) - 0.58 * Math.abs(r - 28);
        double rib = Math.abs(r - 28 - 0.07 * (side - 4) + 0.6 * Math.sin(0.17 * side + phase));
        double taper = 1 - fade(mesa ? 5 : 1.5, (mesa ? 22 : 7) + 0.5 * weather, rib);
        double flank = back * fade(mesa ? 21 : 23, 28, r) * taper;
        if (side >= 4) height = Math.min(height, Math.max(0, back) + 3 * Math.max(0, Math.abs(r - 28) - 2));
        double wall = (mesa ? 49 : 21) + 2.6 * weather;
        double shelf = wall * fade(mesa ? 31 : 36, mesa ? 48 : 64, r + weather)
                * (1 - fade(12, 57, Math.abs(u + 0.22 * v + 2 * weather)));
        double scree = (8 + 1.5 * weather) * fade(18, 36, r + 0.3 * weather)
                * (1 - fade(16, 46, Math.abs(u)));
        double remnant = Math.max(0, 26 + 1.4 * weather - 3.7 * Math.hypot(u - 11, v - 41));
        double ground = Math.max(Math.max(flank, shelf), Math.max(scree, remnant));
        // Leave the mouths of the two gallery descents clear of loose talus.
        ground *= fade(24, 28, r + Math.max(0, Math.abs(side - 6) - 6));
        return column(x, z, base, natural, weight, freedom, height, ground, roof);
    }

    private static Column fins(int x, int z, int u, int v, double base, double natural,
                               double weight, double freedom, double phase, double weather) {
        // Three staggered slices of the same fold. The 81-block scarp breaks into
        // 27-block ribs and 9-block teeth; the cleft between their tips stays open.
        double height = 0;
        int roof = 0;
        for (int i = 0; i < 3; i++) {
            int side = i == 1 ? 1 : -1;
            double across = side * v;
            if (across < 7) continue;
            double tip = switch (i) { case 0 -> 17; case 1 -> 12; default -> 9; };
            double centre = (i - 1) * 27 + 2 * Math.sin(phase + 2 * i);
            double offset = u - centre - (i == 1 ? 0.33 : -0.29) * (across - tip) + 0.85 * weather;
            double reach = across - tip + 0.4 * weather - 0.58 * Math.abs(offset);
            if (reach < 0) continue;
            double distance = Math.abs(offset) * (offset < 0 ? 1 : 0.74);
            double edge = fade(0, 27, reach);
            double summit = 81 - i * 13.5 - 0.62 * (across - tip) + 1.1 * weather;
            double main = summit - distance * (4.3 - 2.8 * edge);
            double rib = 27 + i * 3 - 0.26 * reach - 2.4 * Math.abs(offset - 9 * side);
            double tooth = 9 - 1.8 * Math.abs(offset + 18 * side) - 0.17 * reach;
            double peak = Math.max(main, Math.max(rib, tooth));
            if (peak > height) {
                height = peak;
                // The upper tips project towards the centre. The cut recedes into
                // the rock before the lower ribs meet the debris at the foot.
                roof = 101 + (int) Math.round(Math.max(0, peak - 10) * (1 - fade(0, 11, reach)));
            }
        }
        double r = Math.abs(v);
        double talus = (11 + 1.35 * weather) * fade(16, 32, r + 0.4 * weather)
                * (1 - fade(31, 79, Math.abs(u)));
        double outer = (25 + 2 * weather) * fade(24, 60, r + weather)
                * (1 - fade(32, 94, Math.abs(u + 4 * Math.sin(0.09 * v + phase))));
        double ground = Math.max(talus, outer);
        return column(x, z, base, natural, weight, freedom, height, ground, roof);
    }

    private static Column column(int x, int z, double base, double natural, double weight,
                                 double freedom, double height, double ground, int roof) {
        double top = natural + weight * (VALLEY + Math.max(ground, height) - natural);
        double surface = base + freedom * (top - base);
        int floor = 101 + (int) Math.round(ground);
        return new Column(x, z, surface, floor, Math.min(roof, (int) Math.ceil(surface) - 3));
    }
}
