package com.freshfish.mathmaster.dimension;

import java.util.SplittableRandom;

/** Shared tick timeline. Scheduling uses monotonic game time, not the adjustable day clock. */
public final class ZenithClock {
    public static final int SLIT = 40;
    public static final int OPEN = 80;
    public static final int SEARCH = 120;
    public static final int TRACK = 180;
    public static final int CLOSE = 500;
    public static final int DURATION = 560;

    private static final int WINDOW = 2400;

    private ZenithClock() {}

    /** One opportunity per window, 60–180 seconds apart. Missed opportunities never play on entry. */
    public static boolean due(long seed, long now) {
        if (now < 0 || now % 20 != 0) return false;
        long window = now / WINDOW;
        var random = new SplittableRandom(seed ^ (window * 0x9E3779B97F4A7C15L + 0x71CE3ED59C561867L));
        return random.nextInt(5) == 0 && now % WINDOW == 600 + 20 * random.nextInt(61);
    }

    /** Independent night roll. Adding moonfall must not move any existing solar opportunities. */
    public static boolean moonDue(long seed, long now) {
        return due(seed ^ 0xA20D8B5996BF17E3L, now);
    }
}
