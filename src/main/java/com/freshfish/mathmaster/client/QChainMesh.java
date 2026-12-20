package com.freshfish.mathmaster.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** One reusable eight-sided link. The pitch stays fixed as each link disappears into the hand. */
final class QChainMesh {
    static final RenderType METAL = RenderType.entityCutoutNoCull(
            ResourceLocation.withDefaultNamespace("textures/misc/white.png"));
    private static final double PITCH = .31;
    private static final QChainMesh LINK = new QChainMesh(8, .089F, .192F, .022F);
    private static final QChainMesh RING = new QChainMesh(16, .202F, .202F, .037F);
    private static final int[] IRON = {0xff889199, 0xff303340, 0xff53606b, 0xff232431};
    private static final int[] GOLD = {0xffffd878, 0xff8b5127, 0xffd89c3d, 0xff704225};
    private final float[][] rim;

    private QChainMesh(int sides, float radiusX, float radiusY, float bevel) {
        rim = new float[sides * 4][3];
        for (int i = 0; i < sides; i++) {
            double angle = (i + .5) * Math.PI * 2 / sides;
            for (int j = 0; j < 4; j++) {
                float delta = j == 0 || j == 3 ? bevel : -bevel;
                float[] corner = rim[4 * i + j];
                corner[0] = (radiusX + delta) * (float)Math.cos(angle);
                corner[1] = (radiusY + delta) * (float)Math.sin(angle);
                corner[2] = j < 2 ? bevel : -bevel;
            }
        }
    }

    static void draw(Matrix4f pose, VertexConsumer out, Camera camera, Vec3 hand, Vec3 tip, float flash) {
        var line = tip.subtract(hand);
        double length = line.length();
        if (length < .13) return;
        Vec3 axis = line.scale(1 / length);
        var up = new Vec3(camera.getUpVector());
        Vec3 side = axis.cross(Math.abs(up.dot(axis)) < .96 ? up : new Vec3(camera.getLeftVector())).normalize();
        Vec3 depth = side.cross(axis);
        var local = new Matrix4f().m00((float)side.x).m01((float)side.y).m02((float)side.z)
                .m10((float)axis.x).m11((float)axis.y).m12((float)axis.z)
                .m20((float)depth.x).m21((float)depth.y).m22((float)depth.z);
        var frame = new Matrix4f(pose);
        int index = 0;
        for (double at = .26; at < length - .05; at += PITCH) {
            Vec3 center = tip.subtract(axis.scale(at));
            frame.set(pose).translate((float)center.x, (float)center.y, (float)center.z)
                    .mul(local).rotateY((index++ % 2 == 0) ? .65F : -.9208F);
            if (length - at < .19) frame.scale(1, (float)((length - at) / .19), 1);
            LINK.render(out, frame, IRON, 0);
        }
        // Keep the Q readable at steep angles. A short full-bright pulse acknowledges a real latch.
        Vec3 center = tip.subtract(axis.scale(.11));
        float scale = (float)Math.min(1, length / .82) * (1 + flash * .32F);
        frame.set(pose).translate((float)center.x, (float)center.y, (float)center.z)
                .rotate(camera.rotation()).scale(scale);
        RING.render(out, frame, GOLD, flash);
        frame.translate(.17F, -.17F, .041F).rotateZ(.7854F);
        int tint = FastColor.ARGB32.lerp(flash, GOLD[0], 0xfffffff3);
        vertex(out, frame, -.03F, -.135F, 0, tint);
        vertex(out, frame, .03F, -.135F, 0, tint);
        vertex(out, frame, .03F, .135F, 0, tint);
        vertex(out, frame, -.03F, .135F, 0, tint);
    }

    private void render(VertexConsumer out, Matrix4f frame, int[] palette, float flash) {
        for (int i = 0; i < rim.length; i += 4) {
            int next = (i + 4) % rim.length;
            for (int j = 0; j < 4; j++) {
                int corner = (j + 1) % 4;
                int color = flash > 0 ? FastColor.ARGB32.lerp(flash, palette[j], 0xfffffff3) : palette[j];
                vertex(out, frame, rim[i + j], color);
                vertex(out, frame, rim[next + j], color);
                vertex(out, frame, rim[next + corner], color);
                vertex(out, frame, rim[i + corner], color);
            }
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f frame, float[] p, int color) {
        vertex(out, frame, p[0], p[1], p[2], color);
    }

    private static void vertex(VertexConsumer out, Matrix4f frame, float x, float y, float z, int color) {
        out.addVertex(frame, x, y, z).setColor(color).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
