package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.client.CourtMotion.V;
import static com.freshfish.mathmaster.dimension.CourtShow.ease;
import static java.lang.Math.*;

/** The game and the offline film share the same lens and camera in unpadded court coordinates. */
public final class CourtCameraPath {
    public static final int OBSERVATORY = 294;
    public static final int CHESTS = 376;
    private static final V UP = new V(0, 1, 0);

    private CourtCameraPath() {}

    public record Pose(V eye, V forward, double fov) {}

    // Keep the horizontal composition on narrower windows without cropping vertical headroom on ultrawide.
    private static Pose pose(V eye, V direction, double fov, double aspect) {
        double width = max(1, (16.0/9) / max(.5, aspect));
        double vertical = toDegrees(2 * atan(tan(toRadians(fov * .5)) * width));
        return new Pose(eye, direction.unit(), min(100, vertical));
    }

    /** Lock the subject once. A sunrise while panning must not whip the lens through 180 degrees. */
    public static Pose shot(double t, V sun, boolean followMoon, boolean vault, double aspect) {
        if (t >= CHESTS) {
            double q = ease(364, 416, t);
            V eye = new V(70.5, 34.6-q, 105-2*q);
            return pose(eye, new V(70.5, 33.7, 85).minus(eye), 48, aspect);
        }
        if (t >= OBSERVATORY) {
            double q = ease(253, 423, t);
            if (vault) {
                // The arch's underside is visible from the ring even when the far deck isn't streamed.
                V eye = new V(70.5, 39.5, 78.5-4*q);
                return pose(eye, new V(70.5, 67, 34.5).minus(eye), 53, aspect);
            }
            double a = 1.04*(1-q), radius = 65-9*q;
            V eye = new V(70.5+radius*sin(a), 100-15*q, 21.5+radius*cos(a));
            return pose(eye, new V(70.5, 76+9*q, 21.5).minus(eye), 48+4*q, aspect);
        }
        // Stay inside the normal six-chunk view from the two high corners. Widen as the pair splits.
        double push = ease(-35, 143, t), pull = ease(128, 211, t);
        V eye = new V(78-10*push, 43+4*push, 121-8*push).mix(new V(69, 57, 121), pull);
        V target = CourtMotion.RING.plus(UP.mul(19*ease(136, 200, t)+14*ease(194, 232, t)));
        V direction = target.minus(eye).unit();
        if (t > 202) {
            int sign = followMoon ? 1 : -1;
            V ray = CourtMotion.flightPosition(sign, t, eye, sun, 1).minus(eye).unit();
            // A small amount of headroom near the zenith keeps horizontal heading defined at noon.
            double overhead = ease(.935, 1, ray.y());
            V guide = new V(sign*.075*ease(0, .085, sun.z()*-sign), 0, -.075);
            direction = direction.mix(ray.plus(guide.mul(overhead)), ease(202, 245, t));
        }
        return pose(eye, direction, 53-5*push+23*ease(130, 185, t)-28*ease(220, 296, t), aspect);
    }
}
