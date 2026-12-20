package com.freshfish.mathmaster.dimension;

import java.util.Locale;
import java.util.SplittableRandom;

/** One draw per accepted gaze. Impact ticks are relative to its original start, even on late join. */
public enum SolarPattern {
    GAZE(0), METEORS(0), BEAM(0, 250), TWINS(37, 268, 392), TRIPLE(44, 231, 337, 443), BLESSING(0);

    public static final int FALL = 44, GIFT = 230, FLIGHT = 90;
    public static final int THIRD_FULL = 315, THIRD_FADE = 486;
    public static final int GOLD_START = 115, GOLD_EXTRA = 2 * (530 - GOLD_START);
    private static final int[] RAIN = {220, 272, 324, 376, 428, 480};
    private final int separation;
    private final int[] strikes;

    SolarPattern(int separation, int... strikes) {
        this.separation = separation;
        this.strikes = strikes;
    }

    public String command() { return name().toLowerCase(Locale.ROOT); }
    public int beams() { return strikes.length; }
    public int fireTick(int index) { return strikes[index]; }
    public int duration() { return ZenithClock.DURATION + (this == BLESSING ? GOLD_EXTRA : 0); }
    public int follow() { return this == TWINS ? 40 : 20; }
    public int lock() { return this == TWINS ? 30 : 15; }
    public int burn() { return this == BEAM ? 96 : 32; }
    public int lift() { return this == BEAM ? 60 : 20; }
    public int damage() { return this == BEAM ? 18 : this == TWINS ? 5 : this == TRIPLE ? 4 : 0; }

    public int waves() {
        return this == TWINS ? beams() : this == METEORS || this == TRIPLE ? RAIN.length : 0;
    }

    public int waveTick(int index) { return this == TWINS ? fireTick(index) : RAIN[index]; }

    public int meteorCount(int players) {
        int count = 3 + Math.clamp(players, 1, 5);
        return switch (this) {
            case METEORS -> count;
            case TRIPLE -> 2 * count;
            case TWINS -> 2;
            default -> 0;
        };
    }

    public double gravity(double age) {
        if (this != TWINS && this != TRIPLE) return 1;
        double fade = Math.clamp(Math.min((age - 120) / 70, (540 - age) / 54), 0, 1);
        return 1 - (this == TRIPLE ? .68 : .18) * fade * fade * (3 - 2 * fade);
    }

    /** X on the vanilla solar plane at Y=100. The third disc rises between the other two. */
    public double offset(int index) {
        return index == 0 ? -separation : index == 1 ? separation : 0;
    }

    public static SolarPattern roll(long seed, long now) {
        int draw = new SplittableRandom(seed ^ (now * 0xD1342543DE82EF95L + 0x9E3779B97F4A7C15L)).nextInt(100);
        if (draw < 25) return GAZE;
        if (draw < 50) return METEORS;
        if (draw < 70) return BEAM;
        if (draw < 90) return BLESSING;
        return draw == 99 ? TRIPLE : TWINS;
    }
}
