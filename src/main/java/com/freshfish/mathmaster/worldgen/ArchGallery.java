package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.worldgen.CaveNetwork.Column;
import com.freshfish.mathmaster.worldgen.DigitalGeography.Form;
import com.freshfish.mathmaster.worldgen.DigitalGeography.Site;

import static com.freshfish.mathmaster.worldgen.DigitalGeography.fade;

/** The two sides of an existing dry pass descend to opposite ends of one vaulted ring. */
final class ArchGallery {
    static final int REACH = 161;
    static final int FLOOR = 69;
    static final int END = 55;

    private ArchGallery() {}

    static int radius(Site site) {
        return (site.form() == Form.TWIN_RIDGE ? 35 : 39) + (int) Math.round(2 * Math.cos(site.phase()));
    }

    static Column interior(Site site, int u, int v, double detail) {
        double phase = site.phase();
        int length = Math.abs(v);
        int sign = v < 0 ? -1 : 1;
        int stair = 0, vault = 0, window = 0;
        if (length >= 12 && length <= END) {
            double t = Math.clamp((length - 15) / 38.0, 0, 1);
            double centre = sign * (5 * (1 - t) + Math.sin(Math.PI * t) * (5 + 2 * Math.sin(phase + sign)));
            double off = Math.abs(u - centre);
            double width = 4.7 + 0.9 * Math.cos(t * 3 * Math.PI + phase) + 0.45 * detail;
            if (off < width) {
                stair = 101 - (int) Math.round(32 * t);
                vault = stair + 4 + (int) Math.round((4 + 2 * Math.cos(phase + t * 8))
                        * Math.sqrt(1 - off * off / (width * width)));
            }
        }

        // A horizontal lancet bends back out to the daylight of the pass. Leave its walking floor intact.
        double side = sign * u;
        if (side >= 3 && side <= 36 && length >= 7 && length <= 24) {
            double t = (side - 3) / 33;
            double d = Math.abs(length - (19 - 9 * t * t + 1.3 * Math.sin(Math.PI * t)));
            if (d < 3.3) window = 104 + (int) Math.round(5 * Math.sqrt(1 - d * d / 10.89));
        }

        double along = u / (double) radius(site);
        double across = v / (double) END;
        double radius = Math.hypot(along, across);
        double wave = 2 * Math.sin(phase + v * 0.12) * along * across + 1.5 * detail;
        double distance = Math.abs((radius - 1) * 41 + wave);
        double ring = 1 - fade(1.5, 5.8 + 1.1 * Math.cos(phase + u * 0.23), distance);
        double crosscut = 1 - fade(2.3, 5.5, Math.abs(v - 1.2 * Math.sin(u / 9.0)));
        double passage = Math.max(ring, crosscut);
        int floor = 0, roof = 0;
        if (passage > 0) {
            double rise = Math.sin(phase + along * 3) * fade(5, 24, Math.abs(u)) * fade(6, 25, length);
            floor = FLOOR + (int) Math.round(2 * rise);
            roof = floor + 3 + (int) Math.round(passage * (5 + 1.2 * Math.sin(phase + v * 0.4)));
        }

        // The fluted hall has a clear central aisle and six or eight load-bearing rock columns.
        double pillar = 100;
        if (Math.abs(u) < 26 && length < 26) {
            double theta = Math.atan2(v, u);
            int count = site.form() == Form.TWIN_RIDGE ? 6 : 8;
            double wall = 21.5 + 1.9 * Math.cos(count * theta + phase) + 1.8 * detail;
            double q = Math.hypot(u, v) / wall;
            if (q < 1) {
                floor = FLOOR;
                roof = Math.max(roof, FLOOR + 4 + (int) Math.round(18 * Math.sqrt(1 - q * q)));
                double sector = Math.TAU / count;
                double angle = (Math.floor(theta / sector) + 0.5) * sector;
                double r = 12.6 + 0.9 * Math.sin(3 * angle + phase);
                double du = u - r * Math.cos(angle), dv = v - r * Math.sin(angle);
                pillar = du * du + dv * dv;
            }
        }
        if (stair == 0 && window == 0 && floor == 0) return Column.UNCHANGED;
        return new Column(floor, roof, pillar, stair, vault, window);
    }
}
