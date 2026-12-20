package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.client.CourtMotion.Pass;
import com.freshfish.mathmaster.client.CourtMotion.Sink;
import com.freshfish.mathmaster.client.CourtMotion.V;
import com.freshfish.mathmaster.dimension.SolarPattern;
import static com.freshfish.mathmaster.dimension.CourtShow.ease;
import static com.freshfish.mathmaster.dimension.SolarPattern.*;
import static java.lang.Math.*;

/** Fractional-tick geometry. Only a server mark produces a reticle, a falling rock or a column. */
public final class SolarEffects {
    private static final V X = new V(1, 0, 0), Y = new V(0, 1, 0), Z = new V(0, 0, 1);
    private static final int FIRE = 0xFF5018, GOLD = 0xFFAF32, PEARL = 0xFFF3BF;
    private final Sink sink;
    private final double age;
    private final V eye;
    private final SolarPattern pattern;
    private final double trailGain;

    public SolarEffects(Sink sink, double age, V eye, SolarPattern pattern, int falling) {
        this.sink = sink;
        this.age = age;
        this.eye = eye;
        this.pattern = pattern;
        // Keep individual rocks and ground warnings legible beneath overlapping additive trails.
        this.trailGain = sqrt(5.0/max(5,falling));
    }

    public void impact(boolean meteor, int tick, int index, V point, V direction, double radius) {
        double t = age - tick;
        int lead = meteor ? FALL : pattern.follow()+pattern.lock();
        if (t < -lead || t >= (meteor ? 20 : pattern.burn()+16)) return;
        V base = point.plus(Y.mul(.075));
        if (t < 0) {
            // The outside boundary holds its size. An inner ring counts down to impact.
            double remaining = min(1, -t/(meteor ? FALL : pattern.lock()));
            double visible = ease(-lead, -lead+5, t);
            int hue = meteor || t <= -pattern.lock() ? FIRE : GOLD;
            ring(base, X, Z, radius, .12, hue, visible, 0, false);
            ring(base, X, Z, radius+.19, .065, PEARL, .75*visible, t*.04, true);
            ring(base, X, Z, radius*remaining, .08, GOLD, .67*visible, 0, false);
            for (int i=0; i<8; i++) {
                V p = base.plus(axis(X, Z, i*TAU/8+t*.04).mul(radius));
                streak(p, p.plus(Y.mul(.28+.46*(1-remaining))), .05, .01, hue, visible);
            }
            if (meteor) meteor(base, direction, -t/FALL, index, visible);
            else {
                double lock = ease(-pattern.lock()-3, -pattern.lock()+2, t);
                streak(base, base.plus(direction.mul(235)), .045+.085*lock, .45, hue, .8*visible);
                ring(base.plus(direction.mul(1.1)), X, Z, radius, .05, GOLD, .65*lock, -t*.045, true);
            }
            return;
        }
        if (t < 20) {
            double k = t/20;
            ring(base, X, Z, radius*(1+1.25*sqrt(k)), .34-.26*k, GOLD, 1-k, 0, false);
            for (int i=0; i<28; i++) {
                double n = fract(i*.618+index*.34);
                V v = axis(X,Z,i*2.4).mul((.11+.33*n)*t);
                V p = base.plus(v).plus(Y.mul(t*(.65-.37*n-.022*t)));
                streak(p, p.minus(v.mul(.15)).plus(Y.mul(.04*t-.6+.37*n)),
                        .09*(1-k), .015, i%3 == 1 ? PEARL : FIRE, 1-k);
            }
        }
        if (!meteor) column(base, direction, radius, t);
    }

    private void column(V base, V sun, double radius, double t) {
        V x = sun.cross(Z).unit(), z = x.cross(sun);
        // Keep the terrain legible when an observer is inside the shaft.
        double outside = ease(radius*.7, radius*1.5, eye.minus(base).cross(sun).length());
        int burn = pattern.burn();
        double light = (.14+.86*outside)*(1-ease(burn-16,burn,t));
        double width = radius*(1-.78*ease(burn-25,burn,t));
        if (pattern == BEAM && t < burn) {
            ring(base,X,Z,radius,.12,GOLD,.86,0,false);
            ring(base,X,Z,radius+.18,.06,PEARL,.72,t*.055,true);
        }
        V end = base.plus(sun.mul(256));
        if (light > 0) {
            // Extend through the contact plane so even a tilted column meets the depth-tested ground.
            V root = base.minus(sun.mul(min(7, width*1.15/sun.y())));
            for (int i=0; i<6; i++) {
                double size = width*(.72+i*.22);
                streak(root, end, size, size*1.14, i<2 ? GOLD : FIRE, (.21-.034*i)*light);
            }
            streak(root, end, width*.53, width*.6, PEARL, light);
            for (int i=0; i<8; i++) {
                double step = width*.20;
                ring(base,X,Z,.06+i*step,step+.002,i < 4 ? GOLD : FIRE,
                        light*pow(1-i/8.,2),0,false);
            }
            for (int i=0; i<16; i++) {
                V edge = axis(x,z,TAU*i/16 + t*.033).mul(width*(1+.11*sin(t*.31+i)));
                V p = root.plus(edge);
                streak(p, end.plus(edge), .045, .13, i%3 == 0 ? PEARL : GOLD, .75*light);
            }
        }
        for (int i=0; i<5; i++) {
            double h = t*(.44+i*.24)-i*3;
            if (h <= 0) continue;
            V center = base.plus(sun.mul(h));
            double a = (1-ease(burn-5,burn+16,t)) * ease(0,3,h);
            ring(center,x,z,width+.5+i*.13,.11,i%2 == 0 ? PEARL : GOLD,.82*a,t*.09+i,true);
        }
    }

    private void meteor(V base, V source, double u, int index, double opacity) {
        V p = base.plus(source.mul(85*u*(1.34-.34*u)));
        V x = source.cross(Z).unit(), z = x.cross(source);
        V tail = p.plus(source.mul(14));
        for (int i=0; i<4; i++) {
            streak(p, tail, .52+i*.46, .017, i == 0 ? PEARL : FIRE, (.72-.205*i)*opacity*trailGain);
        }
        for (int i=0; i<13; i++) {
            double h = fract(i*.618-age*.032);
            V off = axis(x,z,2.4*i+index).mul(.7+h);
            V spark = p.plus(off).plus(source.mul(11*h));
            streak(spark, spark.plus(source.mul(2.7)), .105, .01, i%3 == 1 ? PEARL : FIRE, opacity*(1-h)*trailGain);
        }
        // Staggered basalt plates expose the incandescent core between their edges.
        V a = axis(x,z,age*.16+index), b = a.cross(source);
        V c = axis(b,source,age*.09+index), d = a.cross(c);
        V view = eye.minus(p);
        for (int i=0; i<3; i++) {
            V n = i == 0 ? a : i == 1 ? c : d;
            V h = i == 0 ? c : i == 1 ? d : a;
            V v = n.cross(h);
            V outward = n.mul(copySign(1,n.dot(view)));
            V center = p.plus(outward.mul(.67));
            tile(center,h.mul(.67),v.mul(.67),0xFF9212,opacity);
            for (int j=0; j<9; j++) {
                double f = fract(.37*i+.81*j+.53*index);
                V plate = center.plus(h.mul(.44*(j%3-1))).plus(v.mul(.44*(j/3-1)))
                        .plus(outward.mul(.02+f*.09));
                int tone = f < .20 ? 0xD54614 : f < .55 ? 0x842821 : i == 0 ? 0x462130 : 0x321D29;
                tile(plate,h.mul(.17+.057*f),v.mul(.21-.034*f),tone,opacity);
            }
        }
    }

    public record Flight(V center, double yaw, double roll, double scale) {}

    /** Rise vertically out of the newly opened hollow, then accelerate toward the chosen sun. */
    public Flight loft(int tick, int index, V origin, V direction) {
        double t = age - tick;
        if (t < 0 || t >= FLIGHT) return null;
        double u = t/FLIGHT;
        double takeoff = ease(0,18,t);
        double size = 1 - ease(42,FLIGHT,t);
        V center = origin.plus(Y.mul(2.2*takeoff+5*u)).plus(direction.mul(145*u*u*u));
        V side = direction.cross(Z).unit(), up = side.cross(direction);
        for (int i=0; i<10; i++) {
            double h = fract(i*.618 + t*.038);
            V ember = center.plus(axis(side,up,i*2.4+u*5).mul((.6+.32*h)*size))
                    .minus(direction.mul(h*(.4+u*8)));
            streak(ember,ember.minus(direction.mul(.08+u*.48)),.052,.014,i%3==0 ? PEARL : GOLD,
                    (1-h)*takeoff*size);
        }
        if (t < 20) ring(origin.plus(Y.mul(.53)),X,Z,.42+t*.055,.04,GOLD,1-t/20.,t*.05,true);
        return new Flight(center, (.9+.14*index)*u*TAU*takeoff, (index%2==0 ? 1 : -1)*u*4*takeoff, size);
    }

    /** Distant trails have no ground impact. Shafts and dust stay on a world grid as the player moves. */
    public void sky(V sunlight) {
        if (pattern.waves() > 0) {
            double fade = ease(140,188,age)*(1-ease(480,515,age));
            if (fade <= 0) return;
            int count = pattern == TWINS ? 52 : pattern == TRIPLE ? 288 : 144;
            for (int i=0; i<count; i++) {
                double k = fract(age*(.011+.007*fract(.34*i))+i*.618);
                V p = eye.plus(axis(X,Z,i*2.4).mul(73+28*cos(i))).plus(new V(-45*k,92-83*k,0));
                V tail = p.plus(new V(8,15,0));
                double alpha = fade*sin(PI*k);
                streak(p, tail, .37, .02, FIRE, .56*alpha);
                streak(p, tail, .14, .01, PEARL, alpha);
            }
        } else if (pattern == BLESSING) {
            double gift = ZenithMotion.blessing(age);
            if (gift <= 0) return;
            int cx = (int)floor(eye.x()/9), cz = (int)floor(eye.z()/9);
            for (int i=cx-4; i<=cx+4; i++) for (int j=cz-4; j<=cz+4; j++) {
                double h = fract(sin(i*17.19+j*93.23)*43758.545);
                double x = i*9+4*sin(h*17+age*.013), z = j*9+3*cos(h*29+age*.011);
                double range = hypot(x-eye.x(),z-eye.z());
                double power = gift*(1-ease(22,35,range))*(.62+.38*sin(h*35+age*.067));
                if (power < .02) continue;
                V p = new V(x,eye.y(),z);
                V low = p.minus(sunlight.mul(12)), high = p.plus(sunlight.mul(75));
                double glow = power*ease(1,5,range);
                for (int m=1; m<=4; m++) {
                    streak(low, high, (.6+.23*h)*m, .12*m, GOLD, .044*glow);
                }
                streak(low, high, .24+.3*h, .12, PEARL, .05*glow);
                for (int m=0; m<3; m++) {
                    double t = fract(h+.33*m+age*.009);
                    V star = p.plus(new V(1.4*cos(13*h+m),12*t-4,1.4*sin(31*h+m)));
                    double alpha = sin(PI*t)*power;
                    streak(star.minus(Y.mul(.14)),star.plus(Y.mul(.14)),.036,.022,PEARL,alpha);
                    streak(star.minus(X.mul(.11)),star.plus(X.mul(.11)),.025,.025,GOLD,alpha);
                }
            }
        }
    }

    private static double fract(double v) { return v-floor(v); }

    private static V axis(V a, V b, double angle) {
        return a.mul(cos(angle)).plus(b.mul(sin(angle)));
    }

    private static int color(int rgb, double alpha) {
        return rgb | (int)round(255*clamp(alpha,0,1)) << 24;
    }

    private void tile(V p, V a, V b, int rgb, double alpha) {
        sink.quad(Pass.INK,color(rgb,alpha),p.minus(a).minus(b),p.plus(a).minus(b),
                p.plus(a).plus(b),p.minus(a).plus(b));
    }

    private void streak(V p, V q, double start, double end, int rgb, double alpha) {
        V side = q.minus(p).cross(eye.minus(p)).unit();
        V a = side.mul(start), b = side.mul(end);
        sink.quad(Pass.GLOW,color(rgb,alpha),p.minus(a),p.plus(a),q.plus(b),q.minus(b));
    }

    private void ring(V p, V x, V y, double radius, double width, int rgb, double alpha, double phase, boolean gaps) {
        if (alpha < .005 || radius < .045) return;
        int tint = color(rgb,alpha);
        V a = axis(x,y,phase);
        for (int i=1; i<=48; i++) {
            V b = axis(x,y,phase+i*TAU/48);
            if (!gaps || i%6 < 4) {
                sink.quad(Pass.GLOW,tint,p.plus(a.mul(radius)),p.plus(a.mul(radius+width)),
                        p.plus(b.mul(radius+width)),p.plus(b.mul(radius)));
            }
            a = b;
        }
    }
}
