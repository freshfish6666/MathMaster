package com.freshfish.mathmaster.ritual;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Stable antipodal Fibonacci directions: a sphere, never a horizontal cross or a moving random spray. */
public final class ZAltarRays {
    public static final int DURATION = 60;
    public static final double MAX_LENGTH = 8;
    public static final List<Vec3> DIRECTIONS = directions();
    private ZAltarRays() {}
    private static List<Vec3> directions() {
        List<Vec3> result = new ArrayList<>(64);
        double goldenAngle = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < 32; i++) {
            double y = (i + .5) / 32, radius = Math.sqrt(1 - y * y), angle = i * goldenAngle;
            Vec3 direction = new Vec3(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            result.add(direction); result.add(direction.scale(-1));
        }
        return List.copyOf(result);
    }
    public static double length(float progress) { return Mth.lerp(Mth.clamp(progress, 0, 1), 1.0, MAX_LENGTH); }
    public static double width(float progress) { return Mth.lerp(Mth.clamp(progress, 0, 1), .012, .10); }
    public static int color(float progress) {
        float p = Mth.clamp(progress, 0, 1);
        int alpha = (int)Mth.lerp(p, 55, 235), red = (int)Mth.lerp(p, 165, 255);
        return (alpha << 24) | (red << 16) | (12 << 8) | 24;
    }
}
