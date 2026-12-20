package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.client.CourtMotion.Pass;
import com.freshfish.mathmaster.client.CourtMotion.Sink;
import com.freshfish.mathmaster.client.CourtMotion.V;

/** A fixed three-plane projection. Changing the viewer, not the projection, reveals the solution. */
public final class CourtArcs {
    private static final double TAU = Math.PI * 2;
    private static final double[] DEPTH = {.36, .57, .79};
    private static final int[] COLORS = {0xFFB039, 0xFFF3CE, 0x52DBFF};
    private static final V Y = new V(0, 1, 0);

    private CourtArcs() {}

    public static void draw(Sink sink, V eye, V center, double time, double progress) {
        V axis = center.minus(eye);
        V right = axis.cross(Y).unit(), up = right.cross(axis).unit();
        double gap = .055 * (1 - progress), sweep = TAU/3 - gap*2;
        for (int layer = 0; layer < 2; layer++) {
            for (int i = 0; i < DEPTH.length; i++) {
                double s = DEPTH[i], r = 5.9 * s;
                V p = eye.plus(axis.mul(s));
                double a = TAU*i/3 + .30 + gap;
                if (layer == 0) {
                    CourtMotion.band(sink, Pass.INK, p, right, up, r, .39*s, a, sweep, 0x222338, .68, 32);
                    CourtMotion.band(sink, Pass.INK, p, right, up, r, .24*s, a, sweep, COLORS[i], 1, 32);
                } else {
                    CourtMotion.band(sink, Pass.GLOW, p, right, up, r, .78*s, a, sweep, COLORS[i], .20, 32);
                    if (progress > 0) {
                        CourtMotion.band(sink, Pass.GLOW, p, right, up, r-.50*s, .11*s, a,
                                sweep*progress, 0xFFFFEE, 1, 24);
                    }
                    double spark = a + (sweep-.12)*(.5 + .5*Math.sin(time*.08+i));
                    CourtMotion.band(sink, Pass.GLOW, p, right, up, r, .37*s, spark, .12, 0xFFFFFF, 1, 3);
                }
            }
        }
    }
}
