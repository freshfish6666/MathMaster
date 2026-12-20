package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.StevePhaseTransition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class StevePhaseEnergy {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final double TURN = Math.PI * 2;

    private StevePhaseEnergy() {}

    static float intensity(float age) {
        float rise = StevePhaseTransition.ease((age - StevePhaseTransition.ASCENT_START + 3) / 33F);
        float surge = StevePhaseTransition.ease((age - StevePhaseTransition.GEAR_RELEASE)
                / (StevePhaseTransition.SWORD_DROP - StevePhaseTransition.GEAR_RELEASE));
        return rise * (.89F + .11F * Mth.sin(age * .098F) + .21F * surge);
    }

    static void render(PoseStack stack, MultiBufferSource buffers, float age, Vec3 view) {
        float strength = intensity(age);
        if (strength <= 0) return;
        Vec3 side = UP.cross(view);
        var glow = buffers.getBuffer(StevePhaseTransitionVisuals.GLOW);
        var pose = stack.last().pose();
        glow(glow, pose, new Vec3(0, 1.03, 0), side.scale(2.92), UP.scale(2.45), 0xA71736, (int) (57 * strength));
        glow(glow, pose, new Vec3(0, .78, 0), side.scale(1.63), UP.scale(1.68), 0xEC2A45, (int) (74 * strength));

        for (int column = 0; column < 13; column++) {
            Vec3 before = plumePoint(column, 0, age, strength);
            Vec3 beforeWidth = plumeSpread(column, 0, age, strength, view, side).scale(plumeWidth(column, 0) * strength);
            for (int step = 1; step <= 14; step++) {
                double t = step / 14.0, prev = t - 1 / 14.0;
                Vec3 after = plumePoint(column, t, age, strength);
                Vec3 afterWidth = plumeSpread(column, t, age, strength, view, side).scale(plumeWidth(column, t) * strength);
                float pulse = .78F + .22F * Mth.sin(age * .14F + column * 1.61F);
                int color = column % 4 == 0 ? 0xF65458 : column % 3 == 0 ? 0xDB163C : 0xAC1643;
                softRibbon(glow, pose, before, after, beforeWidth, afterWidth,
                        color, plumeAlpha(prev, strength * pulse), plumeAlpha(t, strength * pulse));
                before = after;
                beforeWidth = afterWidth;
            }
        }
        for (int i = 0; i < 46; i++) {
            double life = ((age * (1.05 + .08 * (i % 4)) + i * 7.19) % 47) / 47;
            double a = i * 2.39996 - age * .055 + life * 2.7;
            double radius = (.34 + (2.9 + .38 * (i % 4)) * life) * strength;
            double height = -.3 + (2.0 + .51 * (i % 5)) * life + .19 * Math.sin(a);
            Vec3 ember = new Vec3(radius * Math.cos(a), height, radius * Math.sin(a));
            double size = (.070 + .04 * (i % 3)) * (1 - .68 * life);
            int alpha = (int) (156 * strength * Math.sin(Math.PI * life));
            glow(glow, pose, ember, side.scale(size), UP.scale(size * 1.8),
                    i % 6 == 0 ? 0xFF7B68 : 0xE12449, alpha);
        }
    }

    private static Vec3 plumePoint(int strand, double t, float age, float strength) {
        double angle = strand * 2.39996 - age * .043 * (strand % 3 + 1) + 1.7 * t + .31 * Math.sin(age * .11 + t * 6.8 + strand);
        double flicker = .90 + .17 * Math.sin(age * .09 + strand * 2.04 - t * 5.5);
        double radius = strength * (.44 + (1.8 + .58 * (strand % 4)) * t * t) * flicker;
        double height = .18 + strength * (.31 * (strand % 3) + (2.3 + .71 * (strand % 5)) * t);
        return new Vec3(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
    }

    private static Vec3 plumeSpread(int strand, double t, float age, float strength, Vec3 view, Vec3 fallback) {
        Vec3 prior = plumePoint(strand, Math.max(0, t - .01), age, strength);
        Vec3 next = plumePoint(strand, Math.min(1, t + .01), age, strength);
        Vec3 spread = next.subtract(prior).cross(view).normalize();
        return spread.lengthSqr() < .01 ? fallback : spread;
    }

    private static double plumeWidth(int strand, double t) {
        return (.31 + .108 * (strand % 4)) * (.55 + .78 * Math.sin(Math.PI * t)) * (1 - .94 * t);
    }

    private static int plumeAlpha(double t, float strength) {
        return (int) (133 * Math.sin(Math.PI * t) * (1 - .55 * t) * strength);
    }

    static void softRibbon(VertexConsumer buffer, Matrix4f pose, Vec3 start, Vec3 end, Vec3 startWidth, Vec3 endWidth,
                           int color, int startAlpha, int endAlpha) {
        StevePhaseTransitionVisuals.quad(buffer, pose, start.subtract(startWidth), start, end, end.subtract(endWidth),
                color, 0, startAlpha, endAlpha, 0);
        StevePhaseTransitionVisuals.quad(buffer, pose, start, start.add(startWidth), end.add(endWidth), end,
                color, startAlpha, 0, 0, endAlpha);
    }

    static void glow(VertexConsumer out, Matrix4f pose, Vec3 center, Vec3 side, Vec3 up, int color, int alpha) {
        double step = TURN / 10;
        for (int i = 0; i < 10; i++) {
            double a = i * step, b = a + step;
            Vec3 x = side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 y = side.scale(Math.cos(b)).add(up.scale(Math.sin(b)));
            Vec3 insideX = center.add(x.scale(.38)), insideY = center.add(y.scale(.38));
            int falloff = (int) (alpha * .42F);
            StevePhaseTransitionVisuals.quad(out, pose, center, insideX, insideY, center,
                    color, alpha, falloff, falloff, alpha);
            StevePhaseTransitionVisuals.quad(out, pose, insideX, center.add(x), center.add(y), insideY,
                    color, falloff, 0, 0, falloff);
        }
    }
}
