package com.freshfish.mathmaster.client;

import static com.freshfish.mathmaster.dimension.CourtShow.ease;
import static com.freshfish.mathmaster.dimension.CrimsonMoon.*;
import static java.lang.Math.*;

/** The tide, its reflection on the ground and the sky plane use the same game clock. */
public final class CrimsonMotion {
    public record Frame(MoonMotion.Disc disc, float veil, float radius, float offset) {}

    private CrimsonMotion() {}

    public static float eclipse(double age) {
        return (float)(ease(0,55,age)*(1-ease(800,DURATION,age)));
    }

    public static float light(double age) {
        double beat = .89 + .07*cos((age-START)*.073) + .04*sin(age*.114);
        double tide = ease(18,START,age)*(1-.46*ease(435,584,age));
        return (float)((beat*tide+.21*ease(610,650,age))*(1-ease(END,798,age)));
    }

    public static float music(double age) {
        return (float)(1-ease(0,44,age)*(1-ease(800,DURATION,age)));
    }

    public static Frame sample(double time, double age, double dayAngle) {
        double veil = ease(5,83,age)*(1-ease(864,DURATION,age));
        double retreat = ease(782,864,age);
        double descent = ease(0,START,age)*(1-ease(782,DURATION,age));
        double lift = ease(395,580,age)*(1-retreat);
        // The first disc subtends 83 degrees. Its lower edge sets behind the western horizon.
        // Unfold the wider sky plane only after the original satellite pair has faded.
        double angle = dayAngle + (toRadians(230) - dayAngle)*descent;
        double breadth = .20 + 1.82*ease(0,START,age);
        double plane = .20 + (breadth-.20 + .96*ease(210,375,age))*(1-retreat);
        double breathing = (.010*sin(age*.073)+.004*cos(age*.113))*ease(82,140,age)*(1-ease(400,510,age));
        double radius = breadth*.4375*(1+breathing) * (1-.735*ease(395,580,age));
        // On the way back the cold disc meets the ordinary moon at its real apparent radius.
        radius += (.20*.4375-radius)*retreat;
        var disc = new MoonMotion.Disc((float)angle,(float)(100*plane),
                ZenithMotion.orbit(time,Double.POSITIVE_INFINITY),0,0);
        return new Frame(disc,(float)veil,(float)radius,(float)(toRadians(-22)*lift));
    }
}
