package com.freshfish.mathmaster.worldgen;

import java.util.SplittableRandom;

import static com.freshfish.mathmaster.worldgen.DigitalGeography.fade;

/** Geometry in treehouse-local coordinates. Each coloured arm forks into two tapered fingers. */
final class CollatzGrove {
    // Other court centres are at least 384 blocks away. Even the outer crowns clear the 156-block apron.
    static final int RADIUS = 204;
    private final Arm[] arms = new Arm[3];

    CollatzGrove(long seed) {
        var random = new SplittableRandom(seed);
        double rotation = random.nextDouble(Math.TAU);
        for (int i = 0; i < arms.length; i++) {
            double bearing = rotation + i * Math.TAU / arms.length + random.nextDouble(-0.22, 0.22);
            arms[i] = new Arm(Math.cos(bearing), Math.sin(bearing), random.nextDouble(127, 169),
                    random.nextDouble(-21, 21));
        }
    }

    double weight(int x, int z) {
        double radius = Math.sqrt(x * x + z * z);
        if (radius <= 72) return 1;
        double cover = 1 - fade(72, 106, radius);
        for (var arm : arms) cover = Math.max(cover, arm.cover(x, z));
        return cover * (1 - fade(185, RADIUS, radius));
    }

    int colour(int x, int z) {
        int best = 0;
        for (int i = 1; i < arms.length; i++) {
            if (arms[i].along(x, z) > arms[best].along(x, z)) best = i;
        }
        return best;
    }

    Arm arm(int index) {
        return arms[index];
    }

    record Arm(double dx, double dz, double length, double bend) {
        double along(int x, int z) {
            return dx * x + dz * z;
        }

        double cover(int x, int z) {
            double along = along(x, z);
            if (along <= 0 || along > length + 32) return 0;
            double t = Math.min(1, along / length);
            double across = dx * z - dz * x - bend * Math.sin(t * Math.PI);
            double fork = 25 * fade(0.58, 1, t);
            double width = 71 - 29 * t - 0.96 * fork;
            double side = Math.abs(across) - fork;
            double tip = Math.max(0, along - length);
            return 1 - fade(width - 18, width + 14, Math.sqrt(side * side + tip * tip));
        }
    }
}
