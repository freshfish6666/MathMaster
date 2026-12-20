package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.dimension.ZenosDreamBlackFog;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Fixed four scrolling layers; coordinates are made camera-relative before converting to float. */
public final class ZenosDreamBlackFogMesh {
    public static final int LAYERS = 4, MAX_RADIUS = 512, TILE = 64;
    public static final double VISUAL_BOTTOM = -128, VISUAL_TOP = 512;
    private ZenosDreamBlackFogMesh() {}
    public static void core(VertexConsumer sink, Matrix4f pose, Vec3 camera, double front, double radius) {
        radius = Math.clamp(radius, 0, MAX_RADIUS);
        double x = front - 5;
        vertex(sink, pose, camera, x, VISUAL_BOTTOM, camera.z - radius, 0, 0, 255, false);
        vertex(sink, pose, camera, x, VISUAL_TOP, camera.z - radius, 0, 0, 255, false);
        vertex(sink, pose, camera, x, VISUAL_TOP, camera.z + radius, 0, 0, 255, false);
        vertex(sink, pose, camera, x, VISUAL_BOTTOM, camera.z + radius, 0, 0, 255, false);
    }
    public static void clouds(VertexConsumer sink, Matrix4f pose, Vec3 camera, double front, double radius, double seconds) {
        radius = Math.clamp(radius, 0, MAX_RADIUS);
        double start = Math.floor((camera.z - radius) / TILE) * TILE;
        for (int order = 0; order < LAYERS; order++) {
            int layer = camera.x >= front - 2 ? LAYERS - 1 - order : order;
            for (double z = start; z < camera.z + radius; z += TILE) {
                double lowZ = Math.max(camera.z - radius, z), highZ = Math.min(camera.z + radius, z + TILE);
                for (double y = VISUAL_BOTTOM; y < VISUAL_TOP; y += TILE) {
                    double highY = Math.min(VISUAL_TOP, y + TILE);
                    cloudVertex(sink, pose, camera, front, lowZ, y, layer, seconds);
                    cloudVertex(sink, pose, camera, front, lowZ, highY, layer, seconds);
                    cloudVertex(sink, pose, camera, front, highZ, highY, layer, seconds);
                    cloudVertex(sink, pose, camera, front, highZ, y, layer, seconds);
                }
            }
        }
    }
    private static void cloudVertex(VertexConsumer sink, Matrix4f pose, Vec3 camera, double front,
            double z, double y, int layer, double seconds) {
        double wave = Math.sin(z / 13 + y / 17 + seconds * .6 + layer * 2.1);
        double x = front - layer * 1.15 - (layer == 0 ? 0 : .3 + .3 * wave);
        // Wrap the shared origin, not individual vertices: UVs must stay continuous across repeat seams.
        double u = (camera.z / 128 + seconds * (.011 + layer * .003) + layer * .27) % 1 + (z - camera.z) / 128;
        double v = (seconds * (.017 - layer * .002) + layer * .19) % 1 + y / 128;
        vertex(sink, pose, camera, x, y, z, (float) u, (float) v, (int) (205 + 25 * wave), true);
    }
    private static void vertex(VertexConsumer sink, Matrix4f pose, Vec3 camera, double x, double y, double z,
            float u, float v, int alpha, boolean textured) {
        var vertex = sink.addVertex(pose, (float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z));
        if (textured) vertex.setUv(u, v);
        vertex.setColor(textured ? 12 : 4, textured ? 9 : 3, textured ? 17 : 7, alpha);
    }
}
