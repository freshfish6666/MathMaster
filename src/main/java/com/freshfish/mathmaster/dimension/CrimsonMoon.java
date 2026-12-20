package com.freshfish.mathmaster.dimension;

/** One game clock for the falling moon, the exposed surface and the return to normal gravity. */
public final class CrimsonMoon {
    public static final int DURATION = 900;
    public static final int START = 140;
    public static final int END = 760;
    public static final int POLLUTION = 5;

    private CrimsonMoon() {}

    public static boolean active(double age) {
        return age >= START && age < END;
    }

    public static double gravity(double age) {
        double t = Math.clamp(Math.min(age / START, (DURATION - age) / (DURATION - END)), 0, 1);
        return 1 - .42 * t * t * (3 - 2 * t);
    }
}
