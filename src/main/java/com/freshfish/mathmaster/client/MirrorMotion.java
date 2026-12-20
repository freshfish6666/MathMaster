package com.freshfish.mathmaster.client;

import static com.freshfish.mathmaster.dimension.CourtShow.ease;
import static com.freshfish.mathmaster.dimension.MirrorClock.*;
import static java.lang.Math.*;

/** The disc follows the world clock. A broken thread only ripples the affected observer's glass. */
public final class MirrorMotion {
    public record Glass(float silver, float strain, float ripple, float portrait) {}

    private MirrorMotion() {}

    public static float silver(double age) {
        return (float)(ease(0, 72, age)*(1-ease(562, DURATION, age)));
    }

    public static MoonMotion.Disc disc(double time, double age, double dayAngle) {
        double s = silver(age);
        double angle = dayAngle+(toRadians(222)-dayAngle)*s;
        // The two gems are interchangeable. Choose the nearest half-turn independently at
        // each endpoint, while the pair is motionless, to avoid a full orbit during release.
        int anchor = age < 72 ? 0 : DURATION;
        double offset = IEEEremainder(rint(time-age)+anchor, ZenithMotion.ORBIT/2.);
        double orbit = (offset+age-anchor)*TAU/ZenithMotion.ORBIT*(1-s);
        return new MoonMotion.Disc((float)angle,(float)(20+78*s),(float)orbit,(float)s,0);
    }

    public static Glass glass(double age, double personal, double reset, boolean released) {
        float strength = silver(age);
        double hold = released ? 20 : 0;
        double t = reset-hold;
        double pulse = reset < 0 ? 0 : ease(-1,3,t)*(1-ease(3,21,t));
        double visible = reset < 0 ? 1 : 1-ease(-1,4,t)*(1-ease(12,24,t));
        return new Glass(strength,(float)strain(personal),(float)pulse,(float)(visible*ease(20,70,age)));
    }
}
