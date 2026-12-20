package com.freshfish.mathmaster.client;

import static com.freshfish.mathmaster.dimension.CourtShow.ease;
import static com.freshfish.mathmaster.dimension.LunarFall.*;
import static java.lang.Math.*;

/** Camera-independent lunar trajectory. All observers see the same western horizon at the tide. */
public final class MoonMotion {
    public record Disc(float angle, float halfWidth, float orbit, float detail, float surge) {}

    private MoonMotion() {}

    public static float light(double age) {
        return (float)(ease(44, GIFT, age) * (1 - ease(474, DURATION, age)));
    }

    public static Disc sample(double time, double age, double dayAngle) {
        double descend = ease(72, GIFT, age) * (1 - ease(477, DURATION, age));
        double swell = ease(100, 277, age) * (1 - ease(480, DURATION, age));
        double surge = ease(GIFT-35, GIFT, age) * (1 - ease(GIFT, GIFT+62, age));
        double tremor = ease(0, 48, age) * (1 - ease(70, 125, age));
        double angle = dayAngle + (toRadians(245) - dayAngle) * descend
                + tremor * (.0019*sin(age*.42) + .0009*sin(age*.83));
        // The illustrated disc occupies 28/64 of the quad radius. At closest approach
        // its apparent diameter is 68 degrees, with room for both satellites outside it.
        double radius = 20 + 101*swell + 33*descend + 2.2*surge;
        // Add whole turns so the satellites return to the world orbit at exactly the right phase.
        double orbit = ZenithMotion.orbit(time, Double.POSITIVE_INFINITY) + 3*TAU*ease(0, DURATION, age);
        return new Disc((float)angle, (float)radius, (float)orbit,
                (float)ease(21, 69, radius), (float)surge);
    }
}
