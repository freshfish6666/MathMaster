package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.dimension.SolarPattern;
import static com.freshfish.mathmaster.dimension.SolarPattern.*;
import static com.freshfish.mathmaster.dimension.ZenithClock.*;
import static java.lang.Math.*;

/** Shared by the sky shader driver and the standalone renderer. All times are game ticks. */
public final class ZenithMotion {
    private static final double TURN = 2 * PI;
    // A quarter turn is invisible on the fourfold sun. Resume at the world phase without a jump.
    private static final double QUARTER = (CLOSE + DURATION - SLIT) * .5;
    public static final int ORBIT = 480;

    public record Eye(float spin, float change, float open, float x, float y, float focus, float pulse) {}
    public record Suns(float width, float split, float third, float gift, float left, float right, float middle,
                       float orbit) {}

    private ZenithMotion() {}

    private static double ramp(double a, double b, double t) {
        double u = clamp((t-a)/(b-a), 0, 1);
        return u*u*(3-2*u);
    }

    public static double shade(double age) {
        return ramp(0, SEARCH, age) * (1 - ramp(CLOSE, DURATION, age));
    }

    public static double skyShade(SolarPattern pattern, double age) {
        // Only the golden light outlasts the original eye and music envelope.
        if (pattern == BLESSING && age > CLOSE) age = max(CLOSE, age - GOLD_EXTRA);
        return shade(age);
    }

    public static float width(SolarPattern pattern) {
        return pattern.beams() > 1 ? 76 : 30;
    }

    public static Suns suns(SolarPattern pattern, double age) {
        double split = pattern.offset(1) * ramp(SEARCH, 190, age) * (1-ramp(490, 542, age));
        double third = pattern == TRIPLE ? ramp(210, THIRD_FULL, age) * (1-ramp(THIRD_FADE, 517, age)) : 0;
        double gift = pattern == BLESSING ? blessing(age) : 0;
        return new Suns(width(pattern), (float)split, (float)third, (float)gift,
                charge(pattern, 0, age), charge(pattern, 1, age), charge(pattern, 2, age), (float)(age*TURN/176));
    }

    public static float blessing(double age) {
        return (float)(ramp(GOLD_START, GIFT, age) * (1-ramp(410+GOLD_EXTRA, 530+GOLD_EXTRA, age)));
    }

    private static float charge(SolarPattern pattern, int index, double age) {
        if (index >= pattern.beams()) return 0;
        double t = age - pattern.fireTick(index);
        return (float)(ramp(-pattern.lock(), 0, t) * (1-ramp(2, pattern.burn(), t)));
    }

    // The first court launches the exact static sprites. Start at their orientation and smoothly
    // join the nearest equivalent world phase. Subsequent courts leave the moving sky alone.
    private static double angle(double time, double period, int symmetry, double sinceJoin) {
        double value = TURN * (time % period) / period;
        if (sinceJoin < 100) {
            // Take the remainder in whole ticks. Rounding each frame in radians can flip the
            // chosen direction at exactly half a symmetric arc.
            double initial = IEEEremainder(rint(time - sinceJoin), period / symmetry);
            value -= (TURN * initial / period) * (1-ramp(0, 100, sinceJoin));
        }
        return value;
    }

    public static float orbit(double time, double sinceJoin) {
        return (float)angle(time, ORBIT, 2, sinceJoin);
    }

    private static double stopped(double age) {
        if (age <= 0 || age >= DURATION) return 0;
        if (age < SLIT) return age*age / (2*SLIT);
        double restart = max(0, age-CLOSE);
        return age - SLIT*.5 - restart*restart / (2*(DURATION-CLOSE));
    }

    /** Coordinates in the sun's own UV plane. A lagging eye follows the target even in first person. */
    public static Eye eye(double time, double sinceJoin, double age, double visible, double u, double v) {
        float spin = (float)angle(time - stopped(age), QUARTER*4, 4, sinceJoin);
        if (age < 0 || age >= DURATION) return new Eye(spin, 0, 0, 0, 0, 0, 0);
        double change = ramp(SLIT, OPEN, age) * (1-ramp(CLOSE+35, DURATION, age));
        double lid = ramp(OPEN, SEARCH, age) * (1-ramp(CLOSE, CLOSE+35, age));
        double blink = ramp(325, 328, age) * (1-ramp(329, 335, age));
        double lock = ramp(TRACK-9, TRACK, age) * visible;
        double scan = ramp(SEARCH-7, SEARCH+11, age);
        double sx = -.70 + 1.35*ramp(SEARCH+25, SEARCH+34, age);
        double sy = -.23 + .62*ramp(SEARCH+25, SEARCH+34, age);
        double lost = ramp(TRACK, TRACK+24, age);
        sx += (.76*sin(age*.078)-sx)*lost;
        sy += (.41*cos(age*.109)-sy)*lost;
        // Saturate at the rim, even for a distant observer or after a teleport.
        double distance = hypot(u, v);
        double weight = lock / (7 + distance);
        double x = sx*scan*(1-lock) + u*weight + .038*sin(age*.19);
        double y = sy*scan*(1-lock) + v*weight + .042*cos(age*.075);
        double pulse = .5+.5*cos((age-TRACK)*.16);
        return new Eye(spin, (float)change, (float)(lid*(1-blink)),
                (float)x, (float)y, (float)lock, (float)pulse);
    }
}
