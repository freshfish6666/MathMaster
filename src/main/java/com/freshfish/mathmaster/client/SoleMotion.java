package com.freshfish.mathmaster.client;

import static com.freshfish.mathmaster.dimension.CourtShow.ease;
import static com.freshfish.mathmaster.dimension.SoleMoon.DURATION;
import static java.lang.Math.*;

/** One deterministic sky mesh. No entities, camera coupling or mutable trajectory history. */
public final class SoleMotion {
    private static final int[] BITES = {144,176,205,231,255,277,297,315,332,348,362,375,387,398,408,417,425,432,439,446};
    public static final int COUNT = BITES.length;
    private static final int SEGMENTS = 12;
    private static final double DEPTH = 32;

    private SoleMotion() {}
    public static int bite(int index) { return BITES[index]; }

    public record Frame(double age, float angle, float halfWidth, float orbit, float detail, float growth,
                        float pulse, int phase) {}
    public interface Sink { void vertex(double x, double y, double z, double u, double v); }

    public static float eclipse(double age) {
        return (float)((.49*ease(0, 130, age)+.51*ease(300, 446, age))*(1-ease(675,DURATION,age)));
    }

    public static float music(double age) {
        return (float)((1 - .42*eclipse(age)) * (1 - ease(405, 446, age)*(1 - ease(670, DURATION, age))));
    }

    public static Frame sample(double time, double age, double dayAngle, int phase) {
        double weight = 0, pulse = 0;
        for (int tick : BITES) {
            if (age < tick - 5) break;
            double t = age - tick;
            weight += ease(-5, 4, t);
            pulse = max(pulse, ease(-4, 1, t) * (1 - ease(1, 12, t)));
        }
        double release = ease(675, DURATION, age);
        double growth = weight / COUNT * (1 - release);
        // Rise above the western horizon. The original sky continues to move during the event.
        double angle = dayAngle + (toRadians(222)-dayAngle)*ease(0, 196, age)*(1-release);
        double radius = 20 + 96*growth + pulse*1.4;
        // Converge on a horizontal pair without crossing the phase wrap, then release to the live orbit.
        double turn = TAU / ZenithMotion.ORBIT;
        double offset = IEEEremainder(rint(time-age) + 510, ZenithMotion.ORBIT/2.)*turn;
        double orbit = (offset + (age-510)*turn) * (1-ease(434,510,age)*(1-release));
        return new Frame(age, (float)angle, (float)radius, (float)orbit, (float)ease(21,42,radius),
                (float)growth, (float)pulse, phase);
    }

    // The original quad lies in the XZ plane. Its positive U axis points along -X.
    // Build all companions and their curved wakes behind it in a single POSITION_TEX draw.
    public static void mesh(Frame f, Sink sink) {
        if (f.age < BITES[COUNT-1]) {
            for (int i=0; i<COUNT; ++i) {
                double start = i*5.0;
                if (f.age <= start || f.age >= BITES[i]) continue;
                companion(f, sink, i, f.age-start, BITES[i]-f.age);
            }
        }
        double r = f.halfWidth*DEPTH/100;
        double u = f.phase%4*.25, v = f.phase/4*.5;
        sink.vertex(-r,-DEPTH, r,u+.25,v+.5);
        sink.vertex( r,-DEPTH, r,u,    v+.5);
        sink.vertex( r,-DEPTH,-r,u,    v);
        sink.vertex(-r,-DEPTH,-r,u+.25,v);
    }

    private static void companion(Frame frame, Sink sink, int i, double life, double left) {
        double age = frame.age;
        int ring = i%4;
        double born = ease(0,18,life);
        double pull = ease(70,0,left);
        double tear = ease(39,0,left);
        double struggle = i < 16 ? 0 : ease(107,76,left)*(1-ease(72,39,left));
        double base = .274 + .152*ring + .039*sin(i*41.) + (i == 11 || i == 15 || i == 19 ? .74 : 0);
        double edge = atan(frame.halfWidth*.004375);
        double distance = max(edge+.145+.018*ring,base) + .27*struggle + .03*cos(.022*age+i) + .11*(1-born);
        // Spiral toward the instantaneous limb, with a last outward lurch from the four stragglers.
        double rho = distance + (edge+.012-distance)*pull - .03*ease(10,0,left);
        double theta = TAU*(i/4)/5. + ring*.67 + .0017*age + .000010*age*age
                + .11*sin(.012*age+ring) + .92*pull - .31*struggle;
        double apparent = i == 0 ? .019 : .026 + .031*(.5+.5*sin(7*i+1.2));
        double radius = apparent * born * (1-.96*ease(11,0,left));
        double width = radius * (1+1.35*tear);
        double height = radius * (1-.55*tear);
        double trail = (.10 + .17*ease(110,390,age) + .77*pull) * born;
        if (trail > .02) {
            for (int s=0; s<SEGMENTS; s++) {
                double a = s/(double)SEGMENTS, b = (s+1)/(double)SEGMENTS;
                wake(sink,rho,theta,distance,pull,height,trail,a,1);
                wake(sink,rho,theta,distance,pull,height,trail,a,-1);
                wake(sink,rho,theta,distance,pull,height,trail,b,-1);
                wake(sink,rho,theta,distance,pull,height,trail,b,1);
            }
        }
        double x = cos(theta), y = sin(theta), sr = sin(rho), cr = cos(rho);
        // Out-of-atlas UV cells select the procedural companions. The second index
        // carries the local tidal strain to the fragment shader without extra draws.
        double u = 4*(i+1), v = 4*round(tear*128);
        for (int k=0; k<4; ++k) {
            double a = k==0 || k==3 ? 1.7 : -1.7;
            double b = k<2 ? 1.7 : -1.7;
            double radial = sr+cr*width*a;
            double lateral = height*b-.42*tear*width*a;
            sink.vertex(DEPTH*(-x*radial+y*lateral), DEPTH*(-cr+sr*width*a),
                    DEPTH*(y*radial+x*lateral), u+a,v+b);
        }
    }

    private static void wake(Sink sink, double rho, double theta, double distance, double pull,
                             double size, double length, double t, int side) {
        double angle = theta-t*length;
        double r = rho + (distance-rho)*pull*t + side*size*(.58-.47*t);
        double radial = DEPTH*sin(r);
        sink.vertex(-radial*cos(angle),-DEPTH*cos(r),radial*sin(angle),-1-(1-t)*(1-t)*(.39+.61*pull),side);
    }
}
