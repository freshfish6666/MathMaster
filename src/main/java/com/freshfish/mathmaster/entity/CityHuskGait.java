package com.freshfish.mathmaster.entity;

/** Shared distance clock for the planted feet and the server's footfalls. */
public final class CityHuskGait {
    public static final int UNITS_PER_BLOCK = 4096;
    public static final int STEP_UNITS = 6656;
    public static final int CYCLE = STEP_UNITS * 2;
    public static final int INITIAL_DISTANCE = STEP_UNITS / 2;
    public static final float STEP_LENGTH = (float) STEP_UNITS / UNITS_PER_BLOCK;

    private CityHuskGait() {}

    public static float phase(float units) {
        return (float)(units - STEP_UNITS * Math.floor(units / STEP_UNITS)) / STEP_UNITS;
    }

    public static boolean leftSupports(float units) {
        return Math.floorMod((int)Math.floor(units / STEP_UNITS), 2) == 0;
    }

    public static float forwardOffset(float phase, boolean support) {
        float smooth = phase * phase * (3 - 2 * phase);
        return STEP_LENGTH * (support ? .5F - phase : -.5F - phase + 2 * smooth);
    }
}
