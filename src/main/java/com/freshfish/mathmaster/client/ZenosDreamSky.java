package com.freshfish.mathmaster.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Small camera-centered dome: soft vertical colors, without textures or celestial bodies. */
public final class ZenosDreamSky {
    public static final int TOP = 0xA6A4D3, HORIZON = 0xB6CED6, BOTTOM = 0x8B91BA;
    public static final int STORM_TOP = 0x25283E, STORM_HORIZON = 0x4A5267, STORM_BOTTOM = 0x30364B;
    private static final int SEGMENTS = 32, BANDS = 16;
    private ZenosDreamSky() {}

    public static void light(Vector3f colors, float storm, int blockLight, boolean flash) {
        float dim = Math.clamp(storm, 0, 1) * .30f * (1 - Math.clamp(blockLight, 0, 15) / 15f);
        if (flash) dim *= .15f;
        colors.mul(1 - dim, 1 - dim * .92f, 1 - dim * .75f);
    }

    public static void emit(VertexConsumer sink, Matrix4f matrix) {
        emit(sink, matrix, 0, 0);
    }
    public static void emit(VertexConsumer sink, Matrix4f matrix, float storm, float flash) {
        emit(sink, matrix, storm, flash, 0, 0);
    }
    public static void emit(VertexConsumer sink, Matrix4f matrix, float storm, float flash, float shadow, double distance) {
        for (int band = 0; band < BANDS; band++) {
            double low = -Math.PI / 2 + Math.PI * band / BANDS;
            double high = -Math.PI / 2 + Math.PI * (band + 1) / BANDS;
            for (int segment = 0; segment < SEGMENTS; segment++) {
                double left = Math.PI * 2 * segment / SEGMENTS, right = Math.PI * 2 * (segment + 1) / SEGMENTS;
                vertex(sink, matrix, low, left, storm, flash, shadow, distance); vertex(sink, matrix, high, left, storm, flash, shadow, distance);
                vertex(sink, matrix, high, right, storm, flash, shadow, distance); vertex(sink, matrix, low, right, storm, flash, shadow, distance);
            }
        }
    }
    private static void vertex(VertexConsumer sink, Matrix4f matrix, double latitude, double longitude, float storm, float flash, float shadow, double distance) {
        double y = Math.sin(latitude), radius = 16 * Math.cos(latitude);
        int color = color(y, storm, flash);
        double dx = Math.cos(latitude) * Math.cos(longitude);
        double facing = Math.clamp(-dx * 1.7 + .65 - Math.max(0, distance) / 384, 0, 1);
        color = mix(color, 0x030207, shadow * facing);
        sink.addVertex(matrix, (float) (radius * Math.cos(longitude)), (float) (16 * y), (float) (radius * Math.sin(longitude)))
                .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, 255);
    }
    public static int color(double height) {
        return color(height, 0, 0);
    }
    public static int color(double height, float storm, float flash) {
        double blend = Math.pow(Math.min(1, Math.abs(height)), .7);
        int horizon = mix(HORIZON, STORM_HORIZON, storm);
        int end = height >= 0 ? mix(TOP, STORM_TOP, storm) : mix(BOTTOM, STORM_BOTTOM, storm);
        return mix(mix(horizon, end, blend), 0xCCD9FF, Math.clamp(flash, 0, 1) * .45);
    }
    private static int mix(int start, int end, double blend) {
        blend = Math.clamp(blend, 0, 1);
        int color = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = (start >> shift) & 255, to = (end >> shift) & 255;
            color |= (int) Math.round(from + (to - from) * blend) << shift;
        }
        return color;
    }
}
