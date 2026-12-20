package com.freshfish.mathmaster.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

final class FairyTankTentacles {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final int SIDES = 5;
    private static final double[] RADII = {.105, .086, .065, .039, 0};
    private static final int[] COLORS = {0xFF542831, 0xFF863A47, 0xFF9C4D58, 0xFF7D3C50, 0xFFB27479};
    private static final Vec3[][] HULL = {
            {new Vec3(-.97, 1.44, -.86), new Vec3(-1.18, 1.42, -.77), new Vec3(-1.25, 1.26, -.59),
                    new Vec3(-1.22, 1.13, -.42), new Vec3(-1.18, 1.24, -.33)},
            {new Vec3(.98, 1.37, .42), new Vec3(1.12, 1.36, .56), new Vec3(1.24, 1.31, .70),
                    new Vec3(1.22, 1.17, .78), new Vec3(1.17, 1.11, .68)}
    };
    private static final Vec3[][] TURRET = {
            {new Vec3(-.48, 2.15, .31), new Vec3(-.66, 2.18, .29), new Vec3(-.75, 2.23, .43),
                    new Vec3(-.78, 2.12, .53), new Vec3(-.73, 2.02, .47)},
            {new Vec3(.44, 2.16, -.84), new Vec3(.61, 2.19, -.93), new Vec3(.71, 2.10, -1.07),
                    new Vec3(.75, 2.02, -1.15), new Vec3(.71, 2.09, -1.25)}
    };

    private FairyTankTentacles() {}

    static void renderHull(PoseStack.Pose pose, VertexConsumer out, float age, int light, int overlay) {
        render(HULL[0], pose, out, age, light, overlay);
        render(HULL[1], pose, out, age + 17, light, overlay);
    }

    static void renderTurret(PoseStack.Pose pose, VertexConsumer out, float age, int light, int overlay) {
        render(TURRET[0], pose, out, age + 29, light, overlay);
        render(TURRET[1], pose, out, age + 43, light, overlay);
    }

    private static void render(Vec3[] path, PoseStack.Pose pose, VertexConsumer out, float age, int light, int overlay) {
        Vec3[] centers = new Vec3[path.length];
        for (int i = 0; i < path.length; i++) {
            double bend = i * i / 16.0;
            centers[i] = path[i].add(0, bend * Math.sin(age * .13 + i * .65) * .06,
                    bend * Math.sin(age * .095 + i * .8) * .035);
        }
        Vec3[] previousRing = null, previousNormals = null;
        for (int i = 0; i < centers.length; i++) {
            Vec3 tangent = centers[Math.min(i + 1, centers.length - 1)].subtract(centers[Math.max(i - 1, 0)]).normalize();
            Vec3 side = tangent.cross(UP).normalize();
            Vec3 normal = side.cross(tangent);
            Vec3[] ring = new Vec3[SIDES], normals = new Vec3[SIDES];
            for (int j = 0; j < SIDES; j++) {
                double angle = Math.TAU * j / SIDES;
                normals[j] = side.scale(Math.cos(angle)).add(normal.scale(Math.sin(angle)));
                ring[j] = centers[i].add(normals[j].scale(RADII[i]));
            }
            if (previousRing != null) {
                for (int j = 0; j < SIDES; j++) {
                    int next = (j + 1) % SIDES;
                    vertex(pose, out, previousRing[j], previousNormals[j], COLORS[i - 1], light, overlay);
                    vertex(pose, out, ring[j], normals[j], COLORS[i], light, overlay);
                    vertex(pose, out, ring[next], normals[next], COLORS[i], light, overlay);
                    vertex(pose, out, previousRing[next], previousNormals[next], COLORS[i - 1], light, overlay);
                }
            }
            previousRing = ring;
            previousNormals = normals;
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Vec3 p, Vec3 n, int color, int light, int overlay) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(.5F, .5F)
                .setOverlay(overlay).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
