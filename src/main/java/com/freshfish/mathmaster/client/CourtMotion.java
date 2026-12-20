package com.freshfish.mathmaster.client;

import static com.freshfish.mathmaster.dimension.CourtShow.*;
import static java.lang.Math.*;

/**
 * Fractional-tick world geometry shared with the offline film. Units are template blocks.
 * The old mirror is vertical. The two lights detach along its normal and turn to face
 * the viewer only as they leave it. The final directions follow the vanilla sky rotation.
 */
public final class CourtMotion {
    public record V(double x, double y, double z) {
        public V plus(V v) { return new V(x + v.x, y + v.y, z + v.z); }
        public V minus(V v) { return new V(x - v.x, y - v.y, z - v.z); }
        public V mul(double s) { return new V(x * s, y * s, z * s); }
        public V mix(V v, double t) { return plus(v.minus(this).mul(t)); }
        public double dot(V v) { return x*v.x + y*v.y + z*v.z; }
        public V cross(V v) { return new V(y*v.z - z*v.y, z*v.x - x*v.z, x*v.y - y*v.x); }
        public double length() { return sqrt(x*x + y*y + z*z); }
        public V unit() { return mul(1 / max(1e-9, length())); }
    }

    public enum Pass { INK, GLOW, SUN, MOON }
    @FunctionalInterface
    public interface Sink {
        void quad(Pass pass, int argb, V a, V b, V c, V d);
    }

    private static final V X = new V(1, 0, 0), Y = new V(0, 1, 0), Z = new V(0, 0, 1);
    static final V RING = new V(70.5, 45.5, 82.5);
    private static final V DIAL = new V(70.5, 75.1, 21.5);
    private static final int GOLD = 0xFFAE37, ICE = 0x56D8FF, PEARL = 0xFFF2CA;
    private static final double TURN = 2 * PI;
    public static final double VAULT_RADIUS = 22.8;
    private final Sink sink;
    private final double t;
    private final V eye, sunlight, worldZ, right, up;
    private final double side;
    private final boolean resonance;

    public CourtMotion(Sink sink, double age, V eye, V sunlight, double side, V worldZ, boolean resonance) {
        this.sink = sink;
        t = age;
        this.eye = eye;
        this.sunlight = sunlight;
        this.worldZ = worldZ;
        this.side = side;
        this.resonance = resonance;
        V front = RING.minus(eye).unit();
        right = abs(front.y) > .998 ? X : front.cross(Y).unit();
        up = right.cross(front).unit();
    }

    public void draw() {
        if (t < 0 || t >= DURATION) return;
        if (t < 186) seal();
        if (t >= 154) {
            build(-1, GOLD);
            build(1, ICE);
            crown();
        }
        if (t >= 72 && t < SKY + 20) {
            flight(-1, GOLD);
            flight(1, ICE);
        }
        if (t >= REWARD - 16) {
            for (int i = -1; i <= 1; i++) {
                V box = new V(70.5 + i*10, 31.55, 86.5);
                flare(box, 1.8, i < 0 ? GOLD : i > 0 ? ICE : PEARL, pulse(REWARD, 16));
                burst(box, i < 0 ? GOLD : i > 0 ? ICE : PEARL, (t-REWARD)/20, 3, 22);
            }
        }
    }

    private void seal() {
        double join = ease(0, CLOSE, t);
        double fade = 1 - ease(RELEASE, 179, t);
        V face = RING.plus(Z.mul(side * 2.53));
        if (t < CLOSE + 26) {
            for (int i = 0; i < 3; i++) {
                int tone = i == 0 ? GOLD : i == 1 ? PEARL : ICE;
                double a = .3 + i * TURN / 3 + join * PI;
                V center = face.plus(Z.mul(side * (1-join) * (2-i) * 2.4));
                double r = 5.9 + join * 5.98;
                double k = 1 - ease(CLOSE, CLOSE+26, t);
                double length = (TURN/3) - (1-join)*.18;
                band(Pass.INK,center,X,Y,r,.39,a,length,0x151B35,.76*k,42);
                ring(center, X, Y, r, .22, a, length, tone, k, 42);
                ring(center, X, Y, r, .88, a, length, tone, .18*k, 42);
                flare(center.plus(polar(X, Y, a + length, r)), .56, tone, k);
            }
            V key = face.plus(new V(9, 8, 0));
            double light = pulse(CLOSE, 18);
            flare(key, 4.0, PEARL, light);
            burst(key, PEARL, (t-CLOSE)/26, 7, 42);
            ring(key, X, Y, 1 + 10*ease(CLOSE, CLOSE+22, t), .11, 0, TURN, PEARL,
                    ease(CLOSE-2, CLOSE, t)*(1-ease(CLOSE, CLOSE+22, t)), 56);
        }
        double glass = ease(29, 71, t) * fade;
        if (glass <= 0) return;
        double radius = 10.59 * ease(30, 65, t);
        band(Pass.INK, RING, X, Y, radius/2, radius, 0, TURN, 0x090F29, .94*glass, 92);
        // Twelve narrow indices travel around the rim. Their motion stops before release.
        for (int i = 0; i < 12; i++) {
            double a = TURN*i/12 + .54*ease(CLOSE, RELEASE, t);
            int rgb = i < 6 ? GOLD : ICE;
            ring(RING, X, Y, 9.1, .068, a, .43, rgb, glass, 10);
            line(RING.plus(polar(X,Y,a,8.7)), RING.plus(polar(X,Y,a,9.6)), .092, rgb, glass);
        }
        ring(RING, X, Y, 9.88, .13, 0, TURN, PEARL, glass, 96);
        double ripple = ease(48, 90, t);
        ring(RING, X, Y, 9.8*ripple, .26, 0, TURN, ICE, glass * (1-ripple), 72);
        for (int i = 1; i <= 96; i++) {
            double r = (1 + 8*fract(i*.754877))*ease(48, 69, t);
            V p = RING.plus(polar(X, Y, i*2.4 + t*.007, r));
            dot(p, .018 + .058*fract(i*.73), PEARL, glass*(.55+.45*sin(i+t*.12)));
        }
        double flash = pulse(RELEASE, 12);
        flare(RING, 7.5, PEARL, flash*.84);
        burst(RING, ICE, (t-RELEASE)/43, 15, 82);
    }

    private V path(int sign, double age) {
        return flightPosition(sign, age, eye, sunlight, side);
    }

    static V flightPosition(int sign, double age, V eye, V sunlight, double side) {
        double approach = ease(74, RELEASE, age);
        double depart = ease(RELEASE, 193, age);
        double angle = -.75 * (1-approach) + .30*sin(PI*depart);
        V start = RING.plus(polar(X, Y, angle, sign * (6.6 - 2.1*approach)));
        V arch = start.plus(new V(sign * 9.6 * depart, 20.5 * depart * depart,
                side * (9.7 * sin(depart * PI * .78) + 1.9 * depart)));
        if (age < 193) return arch;
        // First climb above the court, then swing out to the correct hemispheres.
        double climb = ease(193, 238, age);
        V high = arch.plus(new V(sign * (7*climb), 15*climb, -side*6*climb));
        double u = ease(215, SKY, age);
        V startDir = high.minus(eye);
        V endDir = sunlight.mul(-sign);
        V direction = startDir.unit().mix(endDir, u).plus(new V(sign*.38, .65, 0).mul(sin(PI*u))).unit();
        return eye.plus(direction.mul(startDir.length()*(1-u) + 43*u));
    }

    // Rotate a tangent through the shortest arc between two unit normals. Looking
    // straight up or down remains well-defined, unlike crossing the view with Y.
    private static V transport(V tangent, V from, V to) {
        double denom = 1 + from.dot(to);
        if (denom < 1e-7) return tangent.minus(to.mul(tangent.dot(to))).unit();
        return tangent.minus(from.plus(to).mul(tangent.dot(to) / denom)).unit();
    }

    private V flightAxis(int sign, V normal) {
        // LevelRenderer UVs after the daily sky rotation: sun U is world +Z,
        // moon U is -Z. With an outward normal both have the same texture top.
        V axis = worldZ.mul(-sign);
        if (t >= SKY) return axis;
        if (t <= 168) return transport(X.mul(-side), Z.mul(-side), normal);
        // Carry the final orientation back along the curve at fixed game-time
        // knots. No frame history is needed for late arrivals or low frame rates.
        V last = sunlight.mul(-sign);
        for (int tick = SKY-5; tick > t && tick >= 215; tick -= 5) {
            V ray = path(sign, tick).minus(eye);
            if (ray.length() < 1e-7) continue;
            V next = ray.unit();
            axis = transport(axis, last, next);
            last = next;
        }
        if (t >= 215) return transport(axis, last, normal);
        // Measure the roll at a fixed point so the climb itself cannot reverse it mid-turn.
        V anchor = transport(X.mul(-side), Z.mul(-side), last);
        double roll = atan2(axis.dot(last.cross(anchor)), axis.dot(anchor));
        V mirror = transport(X.mul(-side), Z.mul(-side), normal);
        return polar(mirror, normal.cross(mirror), roll * ease(168, 215, t), 1);
    }

    private void flight(int sign, int tone) {
        double appearing = ease(72, 99, t);
        // A later court sends reflections into the existing sky. Contract them into
        // a single ripple at conjunction without covering the permanent sun and moon.
        double join = resonance ? ease(229, SKY, t) : 0;
        double alpha = appearing * (resonance ? .84*(1-join) : 1-ease(SKY, SKY+20, t));
        if (appearing <= 0) return;
        V p = path(sign, t);
        double distance = p.minus(eye).length();
        double lift = ease(RELEASE, RELEASE + 38, t);
        V outward = Z.mul(-side);
        V ray = distance < 1e-7 ? outward : p.minus(eye).unit();
        V n = ray;
        if (lift < 1) {
            // A spectator can walk behind the glass during release, even exactly opposite it.
            double cosine = clamp(outward.dot(ray), -1, 1);
            V bend = ray.minus(outward.mul(cosine));
            n = polar(outward, bend.length() < 1e-7 ? Y : bend.unit(), lift*acos(cosine), 1);
        }
        V a = flightAxis(sign, n);
        V b = n.cross(a);
        if (resonance && t > SKY - 10) {
            double h = ease(SKY - 10, SKY + 20, t);
            ring(p,a,b,distance*(.10+.23*h),.14,0,TURN,tone,sin(h*PI),72);
            flare(p,3.2,tone,pulse(SKY,10));
        }
        if (alpha <= 0) return;
        double half = (1.5 + 3.45*appearing + 3.2*lift);
        half += ((sign < 0 ? .30 : .20) * distance - half) * ease(216, SKY, t);
        half *= 1 - .85*join;
        double radius = half * (sign < 0 ? .5 : .68);
        if (t > RELEASE) {
            for (int strand = -1; strand <= 1; strand++) {
                V last = p;
                for (int i = 1; i <= 34; i++) {
                    double q = i/34.0;
                    double tailAge = max(RELEASE, t-q*29);
                    V dot = path(sign, tailAge).plus(a.mul(strand*.29*sin(q*PI)))
                            .plus(b.mul(strand*.28*sin(q*PI*2)));
                    line(last, dot, (.16 + .24*(1-q))*(strand == 0 ? 1 : .40), tone,
                            (1-q)*alpha*(strand == 0 ? .86 : .53));
                    if (strand == 0) line(last, dot, .94, tone, .13*alpha*(1-q));
                    last = dot;
                }
            }
        }
        double outline = alpha*(1-ease(194, 257, t));
        // Keep the crescent and solar core readable over bright masonry and the ribbon heads.
        double core = half * (sign < 0 ? .344 : .438);
        band(Pass.INK,p,a,b,core/2,core,0,TURN,0x060A1B,.93*alpha*(1-ease(225,270,t)),56);
        ring(p, a, b, radius, .09, 0, TURN, tone, outline, 56);
        ring(p, a, b, radius*1.16, .055, t*.032*sign, PI*1.42, tone, .78*outline, 46);
        for (int i = 0; i < 20; i++) {
            V pos = p.plus(polar(a, b, i*2.4 + t*.025*sign, radius*(1.07+.38*fract(i*.46))));
            dot(pos, .06, tone, outline*(.54+.46*sin(i*1.7+t*.175)));
        }
        flare(p, radius*2.7, tone, .08*outline);
        picture(sign < 0 ? Pass.SUN : Pass.MOON, p, a, b, half, alpha);
    }

    private void build(int sign, int tone) {
        double begin = 154 + (sign > 0 ? 10 : 0);
        if (t < begin || t >= 358) return;
        double k = 1 - ease(315,358,t);
        V foot = new V(70.5 + sign*32, 58, 24);
        V corner = new V(70.5 + sign*20, 76, 17);
        V last = null;
        for (int i=0; i<=56; i++) {
            double q = i/56.0, age = t - q*44;
            if (age < begin) break;
            double h = ease(begin, begin+36, age);
            V p = RING.plus(Y.mul(9)).mix(foot,h)
                    .plus(new V(sign*15,15,0).mul(sin(h*PI)))
                    .mix(corner, ease(begin+36,begin+101,age))
                    .mix(DIAL, ease(begin+101, begin+158, age));
            if (last != null) {
                line(last,p,.21,tone,k*(1-q));
                line(last,p,.85,tone,k*(1-q)*.23);
            } else flare(p,2.6,tone,k);
            last = p;
        }
        burst(foot, tone, (t-begin-36)/32, 9, 52);
        burst(corner, tone, (t-begin-101)/38, 12, 54);
        for (int i=0;i<3;i++) {
            double h = (t - begin - 33 - 26*i)/56;
            if (h <= 0 || h >= 1) continue;
            V p = foot.mix(corner,h);
            ring(p, X, Z, 4+7*h, .15, sign*t*.05, TURN*.82,tone,k*sin(PI*h),60);
        }
    }

    private void crown() {
        if (t < 272) return;
        double fade = 1 - ease(REWARD,DURATION,t);
        double light = ease(272,338,t)*fade;
        // The high station looks up into the vault. Repeat the chart below its deck,
        // in the clear band between the original bridge and the new stonework.
        V vault = new V(70.5,64.4,34.5);
        double bloom = ease(298,355,t);
        double spin = (1-bloom)*1.9;
        double r = 6 + (VAULT_RADIUS - 6)*bloom;
        if (bloom > 0) {
            for (int i=0;i<12;i++) {
                double a = TURN*i/12 + spin;
                int tone = i<6 ? ICE : GOLD;
                ring(vault,X,Z,r,.21,a,.47,tone,light,18);
                V p = vault.plus(polar(X,Z,a,r));
                line(p,vault.plus(polar(X,Z,a,r-2.8)),.22,PEARL,light);
                dot(p,.33,tone,light);
            }
            double shine = pulse(FINISH_BUILD,22);
            for (int i=0;i<8;i++) {
                double a = TURN*i/8 - spin;
                V tip = vault.plus(polar(X,Z,a,r*(i%2==0?.78:.56)));
                for (int dir = -1; dir <= 1; dir += 2) {
                    V inner = vault.plus(polar(X,Z,a+dir*TURN/16,r*.25));
                    line(tip,inner,.24,i%2==0?GOLD:ICE,light);
                    line(tip,inner,.82,PEARL,shine*.23);
                }
            }
            flare(vault,5.4,PEARL,shine);
            burst(vault,ICE,(t-FINISH_BUILD)/30,17,54);
        }
        for (int j=0; j<2; j++) {
            int tone = j==0 ? GOLD : ICE;
            int sign = j==0 ? -1 : 1;
            for (int i=0; i<3; i++) {
                double h = (t-272-26*i)/72;
                if (h<0 || h>1) continue;
                V p = DIAL.plus(Y.mul(2+25*h));
                double spread = 23*(1-h*h)+1;
                double a = PI*j+4*h;
                ring(p,X,Z,spread,.22,a,2.90,tone,sin(PI*h)*fade,64);
                flare(p.plus(polar(X,Z,a+2.9,spread)),1.8,tone,sin(PI*h)*fade);
            }
            for (int i=0; i<56; i++) {
                double u = fract(t*.013 + i*.5354);
                double a = i*1.718 + sign*t*.021;
                V p = DIAL.plus(polar(X,Z,a,9+12*fract(i*.83))).plus(Y.mul(u*24));
                dot(p,.05+.23*fract(i*.37),tone,light*sin(PI*u));
            }
        }
        V top = DIAL.plus(Y.mul(28.5));
        double flash = pulse(FINISH_BUILD, 22);
        line(DIAL,top,.25,PEARL,flash);
        line(DIAL,top,1.3,GOLD,flash*.28);
        flare(top,9,PEARL,flash);
        burst(top,GOLD,(t-FINISH_BUILD)/30,19,98);
        for (int j=0;j<2;j++) {
            double h = ease(344+14*j,400,t);
            ring(top,X,Z,32*h,.28,0,TURN,j==0?ICE:PEARL,sin(PI*h),100);
        }
    }

    private void burst(V p,int tone,double life,double distance,int count) {
        if (life <= 0 || life >= 1) return;
        for (int i=0; i<count; i++) {
            double y = 2*fract(i*.56984)-1;
            double r = sqrt(1-y*y);
            V dir = polar(X,Z,i*2.399963,r).plus(Y.mul(y));
            V step = dir.mul(distance*(.30+.70*fract(i*.41421)));
            V spark = p.plus(step.mul(1-pow(1-life,3))).minus(Y.mul(distance*.35*life*life));
            dot(spark, (.054+.135*fract(i*.317))*min(1,distance*.22),tone,1-life*life);
            line(spark, spark.minus(step.mul(.16*(1-life))), .055, PEARL, .89*(1-life));
        }
    }

    private void flare(V p,double radius,int tone,double strength) {
        if (strength <= .005) return;
        for (int i=1;i<=6;i++) dot(p, radius*i/6, tone,strength*.19*(1-i/7.0));
        for (int i=0;i<4;i++) {
            V a = polar(right,up,i*PI/2, radius * (i%2==0 ? 1.6 : .86));
            V b = polar(right,up,(i+1)*PI/2,radius*.055);
            sink.quad(Pass.GLOW,color(PEARL,strength),p.plus(a),p.plus(b),p,p.minus(b));
        }
        dot(p,radius*.16,PEARL,strength);
    }

    private void dot(V p,double radius,int tone,double alpha) {
        if (alpha < .004) return;
        V u = right.mul(radius), v = up.mul(radius);
        sink.quad(Pass.GLOW,color(tone,alpha),p.plus(u),p.plus(v),p.minus(u),p.minus(v));
    }

    private void line(V from,V to,double width,int tone,double alpha) {
        if (alpha < .004) return;
        V w = from.minus(to).cross(eye.minus(from)).unit().mul(width/2);
        sink.quad(Pass.GLOW,color(tone,alpha),from.plus(w),to.plus(w),to.minus(w),from.minus(w));
    }

    private void picture(Pass pass,V p,V a,V b,double half,double alpha) {
        V u = a.mul(half), v = b.mul(half);
        sink.quad(pass,color(0xFFFFFF,alpha),p.minus(u).plus(v),p.plus(u).plus(v),
                p.plus(u).minus(v),p.minus(u).minus(v));
    }

    private void ring(V p,V a,V b,double radius,double width,double start,double sweep,int tone,double alpha,int n) {
        band(Pass.GLOW,p,a,b,radius,width,start,sweep,tone,alpha,n);
    }

    private void band(Pass pass,V p,V a,V b,double radius,double width,double start,double sweep,int tone,double alpha,int n) {
        band(sink, pass, p, a, b, radius, width, start, sweep, tone, alpha, n);
    }

    static void band(Sink sink,Pass pass,V p,V a,V b,double radius,double width,double start,double sweep,int tone,double alpha,int n) {
        if (alpha < .004) return;
        int rgba = color(tone,alpha);
        V x = null, y = null;
        for (int i=0;i<=n;i++) {
            V r = polar(a,b,start + sweep*i/n,1);
            V lo = p.plus(r.mul(max(0,radius-width/2))), hi = p.plus(r.mul(radius+width/2));
            if (i>0) sink.quad(pass,rgba,x,y,hi,lo);
            x=lo; y=hi;
        }
    }

    private static V polar(V a,V b,double theta,double radius) {
        return a.mul(radius*cos(theta)).plus(b.mul(radius*sin(theta)));
    }

    private static int color(int rgb,double alpha) { return ((int)(255*Math.clamp(alpha,0,1)) << 24) | rgb; }
    private static double fract(double x) { return x-floor(x); }
    private double pulse(double center,double half) { return 1 - ease(0,half,abs(t-center)); }
}
