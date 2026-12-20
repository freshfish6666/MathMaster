package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourTransformation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

final class FourTransformationRenderer {
    static final double HEIGHT = 44;
    private static final double MAX_RADIUS = 2.5;
    private static final int SEGMENTS = 40;
    private static final int RIBBON_SEGMENTS = 32;
    private static final int[] RING_STARTS = {4, 19, 33, 45, 56, 65, 73};
    private static final int SILVER = 0xB5D7FF, WHITE = 0xFFF7EE, GOLD = 0xFFD9A2;
    private static final int[] RIBBON_TINTS = {0x9CE8FF, 0xC4AAFF, GOLD};

    private FourTransformationRenderer() {}

    static boolean active(int stage) {
        return stage == FourTransformation.COLUMN || stage == FourTransformation.REVEAL;
    }

    static void render(FourEntity boss, float partial, PoseStack pose, MultiBufferSource buffers) {
        int stage = boss.transformationStage();
        if (!active(stage) || boss.isInvisible()) return;
        var client = Minecraft.getInstance();
        double distance = client.gameRenderer.getMainCamera().getPosition().distanceToSqr(boss.getPosition(partial));
        if (distance > 72 * 72) return;
        float frame = boss.transformationAge() + partial;
        boolean revealing = stage == FourTransformation.REVEAL;
        float age = revealing ? FourTransformation.COLUMN_TICKS + frame : frame;
        float charge = Math.min(1F, age / FourTransformation.COLUMN_TICKS);
        float fade = revealing ? 1F - smooth(frame / FourTransformation.REVEAL_TICKS) : 1F;
        if (fade <= 0) return;
        double radius = Mth.lerp(smooth(charge), .065, MAX_RADIUS);
        double bottom = age < 5 ? HEIGHT * Math.pow(1 - age / 5, 2) : 0;
        Matrix4f matrix = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(PrismBeamRenderType.BEAM);
        tube(out, matrix, radius, bottom, color(SILVER, (58 + 26 * charge) * fade));
        tube(out, matrix, radius * .70, bottom, color(SILVER, (72 + 39 * charge) * fade));
        tube(out, matrix, radius * .29, bottom, color(WHITE, (154 + 37 * charge) * fade));
        if (bottom > .01) return;
        float ribbonStrength = smooth((age - 5) / 25) * fade;
        boolean detail = distance <= 28 * 28 && client.options.particles().get() == ParticleStatus.ALL;
        if (ribbonStrength > 0) {
            for (int i = 0; i < (detail ? 3 : 2); i++) {
                ribbon(out, matrix, radius, age, i, ribbonStrength);
            }
            if (detail) motes(out, matrix, radius, age, ribbonStrength);
        }
        for (int start : RING_STARTS) {
            float t = (age - start) / 29F;
            if (t <= 0 || t >= 1) continue;
            double size = .28 + t * (5.4 + start / 31D);
            double opacity = Math.min(1, t * 8) * (1 - t) * fade;
            ring(out, matrix, size, .085 + .075 * t, start > 62 ? GOLD : SILVER, opacity);
        }
    }

    private static void ribbon(VertexConsumer out, Matrix4f matrix, double radius, float age, int strand, float opacity) {
        double previousX = 0, previousY = 0, previousZ = 0, previousWidth = 0;
        int previousColor = 0;
        int tint = RIBBON_TINTS[strand];
        int clear = color(tint, 0);
        for (int i = 0; i <= RIBBON_SEGMENTS; i++) {
            double t = i / (double) RIBBON_SEGMENTS;
            double angle = strand * 2.094 - age * .16 + t * (7.4 + .4 * strand);
            double orbit = radius + .31 + .31 * t + .18 * Math.sin(angle * 2 + strand);
            double x = orbit * Math.cos(angle), z = orbit * Math.sin(angle);
            double y = .28 + (4.2 + strand * .72) * t + .17 * Math.sin(angle * 1.8 + age * .14);
            double envelope = Math.sin(t * Math.PI);
            double width = .055 + .17 * envelope;
            int glow = color(tint, 192 * opacity * envelope);
            if (i > 0) {
                vertex(out, matrix, previousX, previousY - previousWidth, previousZ, clear);
                vertex(out, matrix, x, y - width, z, clear);
                vertex(out, matrix, x, y, z, glow);
                vertex(out, matrix, previousX, previousY, previousZ, previousColor);
                vertex(out, matrix, previousX, previousY, previousZ, previousColor);
                vertex(out, matrix, x, y, z, glow);
                vertex(out, matrix, x, y + width, z, clear);
                vertex(out, matrix, previousX, previousY + previousWidth, previousZ, clear);
            }
            previousX = x;
            previousY = y;
            previousZ = z;
            previousWidth = width;
            previousColor = glow;
        }
    }

    private static void motes(VertexConsumer out, Matrix4f matrix, double radius, float age, float opacity) {
        for (int i = 0; i < 12; i++) {
            double rise = (age * .032 + i / 12D) % 1;
            double angle = i * 2.39996 - age * .10;
            double orbit = radius + .48 + .42 * Math.sin(i * 3.7);
            double x = orbit * Math.cos(angle), z = orbit * Math.sin(angle);
            double y = .18 + 5.1 * rise;
            double width = .043 + .023 * (i % 3);
            int glow = color(RIBBON_TINTS[i % 3], 185 * opacity * Math.sin(Math.PI * rise));
            vertex(out, matrix, x, y - .15, z, glow);
            vertex(out, matrix, x + width * Math.sin(angle), y, z - width * Math.cos(angle), glow);
            vertex(out, matrix, x, y + .15, z, glow);
            vertex(out, matrix, x - width * Math.sin(angle), y, z + width * Math.cos(angle), glow);
        }
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void tube(VertexConsumer out, Matrix4f matrix, double radius, double bottom, int color) {
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, b = (i + 1) * Math.PI / 12;
            double ax = radius * Math.cos(a), az = radius * Math.sin(a);
            double bx = radius * Math.cos(b), bz = radius * Math.sin(b);
            vertex(out, matrix, ax, bottom, az, color);
            vertex(out, matrix, bx, bottom, bz, color);
            vertex(out, matrix, bx, HEIGHT, bz, color);
            vertex(out, matrix, ax, HEIGHT, az, color);
        }
    }

    private static void ring(VertexConsumer out, Matrix4f matrix, double radius, double width, int tint, double alpha) {
        int center = color(tint, 230 * alpha), edge = color(tint, 0);
        for (int i = 0; i < SEGMENTS; i++) {
            double a = i * 2 * Math.PI / SEGMENTS, b = (i + 1) * 2 * Math.PI / SEGMENTS;
            band(out, matrix, a, b, radius - width, radius, edge, center);
            band(out, matrix, a, b, radius, radius + width, center, edge);
        }
    }

    private static void band(VertexConsumer out, Matrix4f matrix, double a, double b, double inner, double outer,
                             int inside, int outside) {
        vertex(out, matrix, inner * Math.cos(a), .04, inner * Math.sin(a), inside);
        vertex(out, matrix, outer * Math.cos(a), .04, outer * Math.sin(a), outside);
        vertex(out, matrix, outer * Math.cos(b), .04, outer * Math.sin(b), outside);
        vertex(out, matrix, inner * Math.cos(b), .04, inner * Math.sin(b), inside);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, double x, double y, double z, int color) {
        out.addVertex(matrix, (float) x, (float) y, (float) z).setColor(color);
    }

    private static int color(int rgb, double alpha) { return (int) alpha << 24 | rgb; }
}
