package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FourAerial;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourTempest;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class FourStormRenderer {
    static final double SIZE = Math.cbrt(2);
    private record Lobe(Vec3 offset, double radius, double halfHeight, int tint, int alpha) {
        double extent(Vec3 axis) {
            return Math.hypot(radius * axis.horizontalDistance(), halfHeight * axis.y);
        }
    }

    private static final Lobe[] MAIN_LOBES = {
            new Lobe(new Vec3(0, .01, 0), 1.64, .91, 0x1C1A22, 255),
            new Lobe(new Vec3(-1.22, -.10, .26), 1.23, .70, 0x2D2A35, 248),
            new Lobe(new Vec3(1.06, .12, .45), 1.39, .78, 0x24222C, 251),
            new Lobe(new Vec3(.42, -.13, -1.23), 1.23, .72, 0x25232D, 249),
            new Lobe(new Vec3(-.49, .15, 1.16), 1.26, .72, 0x302D39, 245),
            new Lobe(new Vec3(-.62, .21, -.75), 1.37, .76, 0x292631, 247)
    };
    private static final Lobe[] DETAIL_LOBES = {
            new Lobe(new Vec3(.63, -.24, .99), .91, .50, 0x201C27, 224),
            new Lobe(new Vec3(-1.02, .29, -.78), .87, .62, 0x35313D, 213),
            new Lobe(new Vec3(.88, .33, -.61), 1.02, .63, 0x302D38, 223)
    };

    private FourStormRenderer() {}

    static void tempestCloud(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 right, Vec3 up, float grow,
                             float fade, boolean detail) {
        double wide = FourTempest.RANGE * .398 * grow;
        double deep = 1.80 * grow;
        for (Lobe lobe : MAIN_LOBES) tempestLobe(out, matrix, center, right, up, lobe, wide, deep, fade);
        if (detail) {
            for (Lobe lobe : DETAIL_LOBES) tempestLobe(out, matrix, center, right, up, lobe, wide, deep, fade);
        }
    }

    private static void tempestLobe(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 right, Vec3 up,
                                    Lobe lobe, double wide, double deep, float fade) {
        Vec3 origin = center.add(lobe.offset().multiply(wide, deep, wide));
        Vec3 width = right.scale(lobe.radius() * wide);
        Vec3 height = up.scale(Math.hypot(lobe.radius() * wide * up.horizontalDistance(),
                lobe.halfHeight() * deep * up.y));
        puff(out, matrix, origin, width, height, lobe.tint(), lobe.alpha() * fade);
    }

    static void render(FourEntity entity, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers) {
        if (entity.isInvisible() || entity.aerialStage() != FourAerial.STORM) return;
        float age = entity.aerialFrame() + partial;
        float grow = Mth.clamp(age / (FourAerial.STORM_CHARGE - 3), 0, 1);
        float fade = Mth.clamp((FourAerial.STORM_CHARGE + FourAerial.STORM_RAIN - age) / 7, 0, 1);
        if (grow < .02F || fade <= 0) return;
        var client = Minecraft.getInstance();
        var camera = client.gameRenderer.getMainCamera();
        Vec3 eye = camera.getPosition().subtract(entity.getPosition(partial));
        Vec3 center = new Vec3(0, FourAerial.CLOUD_HEIGHT, 0);
        Vec3 right = axis(camera.rotation().transform(new Vector3f(1, 0, 0)));
        Vec3 up = axis(camera.rotation().transform(new Vector3f(0, 1, 0)));
        Matrix4f matrix = pose.last().pose();
        boolean detail = client.options.particles().get() == ParticleStatus.ALL && eye.lengthSqr() <= 28 * 28;
        double scale = SIZE * (.32 + .68 * grow);
        var cloud = buffers.getBuffer(FourStormRenderType.CLOUD);
        Lobe[] lobes = Arrays.copyOf(MAIN_LOBES, MAIN_LOBES.length + (detail ? DETAIL_LOBES.length : 0));
        if (detail) System.arraycopy(DETAIL_LOBES, 0, lobes, MAIN_LOBES.length, DETAIL_LOBES.length);
        Vec3 view = eye.subtract(center);
        Arrays.sort(lobes, Comparator.comparingDouble(lobe -> lobe.offset().dot(view)));
        for (Lobe lobe : lobes) {
            Vec3 origin = center.add(lobe.offset().scale(scale));
            puff(cloud, matrix, origin, right.scale(lobe.extent(right) * scale), up.scale(lobe.extent(up) * scale),
                    lobe.tint(), lobe.alpha() * grow * fade);
        }
        var arc = buffers.getBuffer(FourStormRenderType.BOLT);
        int seed = (int) (age / 2);
        if (age < FourAerial.STORM_CHARGE) {
            float yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
            Vec3 palm = model.leftPalm().yRot(-yaw * Mth.DEG_TO_RAD);
            FourStormBoltRenderer.zigzag(arc, matrix, palm, center.add(0, -.23, 0), eye, seed, .15, .052, grow * fade);
        }
        int flashes = detail ? 3 : 1;
        for (int i = 0; i < flashes; i++) {
            double t = age * .24 + i * 2.1;
            Vec3 from = center.add(right.scale(Math.cos(t) * scale * 1.94)).add(up.scale(.45 * Math.sin(t)));
            Vec3 to = center.add(right.scale(Math.sin(t * 1.6) * scale * 2.06)).add(up.scale(-.46));
            FourStormBoltRenderer.zigzag(arc, matrix, from, to, eye, seed + i * 3, .16, .083, grow * fade);
        }
        int surfaceArcs = detail ? 3 : 1;
        for (int i = 0; i < surfaceArcs; i++) {
            double turn = age * .125 + i * Math.PI * 2 / surfaceArcs;
            double latitude = .43 * Math.sin(age * .16 + i * 2.4);
            Vec3 from = surfacePoint(center, scale, turn, latitude);
            Vec3 to = surfacePoint(center, scale, turn + .63, latitude + .32);
            float flicker = (float) (.70 + .28 * Math.sin(age * 1.9 + i * 4));
            FourStormBoltRenderer.zigzag(arc, matrix, from, to, eye, seed + i * 7, .13, .082,
                    grow * fade * flicker, 0xA6BFF0, 0xFAFDFF);
        }
    }

    private static Vec3 surfacePoint(Vec3 center, double scale, double angle, double latitude) {
        double radius = 2.42 * Math.cos(latitude) * scale;
        return center.add(radius * Math.cos(angle), Math.sin(latitude) * .94 * scale, radius * Math.sin(angle));
    }

    private static void puff(VertexConsumer out, Matrix4f matrix, Vec3 p, Vec3 x, Vec3 y, int rgb, double alpha) {
        int tint = ((int) alpha << 24) | rgb;
        vertex(out, matrix, p.subtract(x).add(y), 0, 0, tint);
        vertex(out, matrix, p.add(x).add(y), 1, 0, tint);
        vertex(out, matrix, p.add(x).subtract(y), 1, 1, tint);
        vertex(out, matrix, p.subtract(x).subtract(y), 0, 1, tint);
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Vec3 p, int u, int v, int tint) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setUv(u, v).setColor(tint);
    }

    private static Vec3 axis(Vector3f v) { return new Vec3(v.x, v.y, v.z); }
}
