package com.freshfish.mathmaster.entity;

import net.minecraft.util.Mth;

public enum SteveSwordAttack {
    SINGLE(5, 7, 12, 0, 0),
    DOUBLE(5, 18, 24, 8, 13),
    SIDE_STEP(8, 10, 16, 1, 5),
    GUARD(0, 22, 28, 0, 0),
    SPIN(7, 34, 38, 0, 0),
    SLAM(13, 17, 25, 0, 0),
    AXE_CHOP(8, 15, 16, 0, 0),
    PEARL_THROW(5, 8, 9, 0, 0),
    LIFT_SWEEP(6, 20, 24, 0, 0),
    MACE_SMASH(0, 5, 11, 0, 0),
    ROD_CAST(5, 20, 23, 0, 0),
    ROD_REEL(0, 22, 24, 0, 0),
    ROLL_SLASH(16, 19, 24, 0, 0),
    DISPENSER_VOLLEY(SteveDispenserVolley.ASCENT_TICKS, SteveDispenserVolley.LAST_SHOT_TICK,
            SteveDispenserVolley.DURATION_TICKS, 0, 0);

    public static final int FIRST_FOLLOW_THROUGH_TICK = 7;
    public static final int RETURN_DRAW_TICK = 14;
    public static final int RETURN_CONTACT_TICK = 16;
    public static final int EARLY_RECOVERY_TICKS = 5;

    public static final int GUARD_RAISED_TICK = 4;
    public static final int SPIN_START_TICK = 2;
    public static final int SPIN_END_TICK = 34;
    public static final int SPIN_WIND_END_TICK = SPIN_END_TICK - 1;
    public static final int SLAM_HOLD_TICKS = 7;
    public static final int SWEEP_CONTACT_TICK = 17;
    public static final int ROLL_END_TICK = 8;
    public static final int ROLL_LOCK_TICK = 10;

    private final int contact;
    private final int followThrough;
    private final int duration;
    private final int firstStep;
    private final int lastStep;

    SteveSwordAttack(int contact, int followThrough, int duration, int firstStep, int lastStep) {
        this.contact = contact;
        this.followThrough = followThrough;
        this.duration = duration;
        this.firstStep = firstStep;
        this.lastStep = lastStep;
    }

    public int contactTick() {
        return contact;
    }

    public int followThroughTick() {
        return followThrough;
    }

    public int durationTicks() {
        return duration;
    }

    public float stepProgress(float age) {
        if (firstStep == 0) {
            return 0;
        }
        return Math.max(0, Math.min(1, (age - firstStep + 1) / (lastStep - firstStep + 1)));
    }

    boolean isCounter() {
        return this == GUARD || this == SPIN;
    }

    // Do not cancel a scheduled contact to dodge an arrow or roll away.
    // An abandoned combo can still yield as soon as its target escapes.
    boolean canYieldToEvasion(int age) {
        return switch (this) {
            case SINGLE, SIDE_STEP, DOUBLE -> age > followThrough;
            default -> false;
        };
    }

    static float spinProgress(float age) {
        return Mth.clamp((age - SPIN_START_TICK) / (SPIN_END_TICK - SPIN_START_TICK), 0, 1);
    }

    public static float spinDegrees(float age) {
        float progress = spinProgress(age);
        // Smooth the start and finish while keeping the middle fast enough to read as a spin.
        float ramp = .12F;
        float edge = Math.min(progress, 1 - progress);
        float angle = edge < ramp ? edge * edge / (2 * ramp) : edge - ramp / 2;
        return 2160.0F * (progress < .5F ? angle / (1 - ramp) : 1 - angle / (1 - ramp));
    }

    public static float rollProgress(float age) {
        float progress = Mth.clamp(age / ROLL_END_TICK, 0, 1);
        return progress * progress * (3 - 2 * progress);
    }

    public static float rollTuck(float age) {
        return Mth.sin(Mth.PI * Mth.clamp(age / ROLL_END_TICK, 0, 1));
    }

    static SteveSwordAttack fromId(byte id) {
        return switch (id) {
            case 1 -> DOUBLE;
            case 2 -> SIDE_STEP;
            case 3 -> GUARD;
            case 4 -> SPIN;
            case 5 -> SLAM;
            case 6 -> AXE_CHOP;
            case 7 -> PEARL_THROW;
            case 8 -> LIFT_SWEEP;
            case 9 -> MACE_SMASH;
            case 10 -> ROD_CAST;
            case 11 -> ROD_REEL;
            case 12 -> ROLL_SLASH;
            case 13 -> DISPENSER_VOLLEY;
            default -> SINGLE;
        };
    }
}
