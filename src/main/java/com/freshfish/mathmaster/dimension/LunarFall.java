package com.freshfish.mathmaster.dimension;

/** Shared moonfall timeline in game ticks. The gift arrives on the first crest of the light wave. */
public final class LunarFall {
    public static final int DURATION = 600;
    public static final int GIFT = 360;

    private LunarFall() {}

    public static double gravity(double age) {
        double fade = Math.clamp(Math.min((age - 180) / 60, (540 - age) / 60), 0, 1);
        return 1 - .15 * fade * fade * (3 - 2 * fade);
    }
}
