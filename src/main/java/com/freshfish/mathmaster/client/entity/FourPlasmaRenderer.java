package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourPlasma;
import com.freshfish.mathmaster.entity.FourPlasmaCharge;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class FourPlasmaRenderer extends EntityRenderer<FourPlasmaCharge> {
    private static final double TAU = 2 * Math.PI;

    public FourPlasmaRenderer(EntityRendererProvider.Context context) { super(context); }

    static void renderCast(FourEntity entity, float partial, PoseStack pose, MultiBufferSource buffers) {
        int stage = entity.plasmaStage();
        if (entity.isInvisible() || stage < FourPlasma.RISE || stage > FourPlasma.SHATTER) return;
        float frame = entity.plasmaFrame() + partial;
        Vec3 center = new Vec3(0, FourPlasma.ORB_HEIGHT, 0);
        var client = Minecraft.getInstance();
        Vec3 eye = client.gameRenderer.getMainCamera().getPosition().subtract(entity.getPosition(partial));
        boolean detail = client.options.particles().get() == ParticleStatus.ALL && eye.lengthSqr() < 32 * 32;
        var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
        var matrix = pose.last().pose();
        double spin = (entity.tickCount + partial) * .11;
        if (stage == FourPlasma.SHATTER || stage == FourPlasma.BURST) {
            boolean release = stage == FourPlasma.BURST;
            double fade = Math.max(0, 1 - frame / (release ? 14 : 8));
            if (fade == 0) return;
            double radius = release ? 4 : entity.plasmaShatterSize() * .5;
            ring(out, matrix, center, radius * (1 + frame * .10), .10 + .17 * fade, spin, 1,
                    color(release ? 0xD9ABFF : 0xA055FF, 215 * fade));
            if (release) {
                sphere(out, matrix, center, radius * (1 + frame * .035), detail ? 10 : 8,
                        0xAC50FF, (int) (118 * fade * fade));
                ring(out, matrix, center, radius * (1 + frame * .12), .11 + .24 * fade, -spin, -.54,
                        color(0xE476FF, 230 * fade));
                double flash = Math.max(0, 1 - frame / 8);
                if (flash > 0) {
                    ring(out, matrix, Vec3.ZERO, FourPlasma.BURST_RADIUS, .10 + .27 * flash, spin, 0,
                            color(0xF1C7FF, 164 * flash));
                }
            }
            int count = detail ? 16 : 8;
            for (int i = 0; i < count; i++) {
                double angle = i * TAU / count + spin;
                double y = .84 * Math.sin(i * 2.38);
                Vec3 axis = new Vec3(Math.cos(angle), y, Math.sin(angle)).normalize();
                Vec3 from = center.add(axis.scale(radius * (.35 + frame * .095)));
                Vec3 to = from.add(axis.scale((release ? 1.6 : .55) * fade + .22));
                FourStormBoltRenderer.zigzag(out, matrix, from, to, eye, i * 7, .11, .075,
                        (float) fade, 0x8263FF, 0xF7FFFF);
            }
            return;
        }
        double radius = FourPlasma.diameter(stage == FourPlasma.CHARGE ? frame : 0) * .5;
        sphere(out, matrix, center, radius, detail ? 12 : 8, 0x7526F5, 59);
        sphere(out, matrix, center, radius * .71, detail ? 10 : 8, 0xAC55FF, 97);
        sphere(out, matrix, center, radius * (.34 + .035 * Math.sin(spin * 3)), 8, 0xF0DAFF, 205);
        int strands = detail ? 7 : 3;
        for (int i = 0; i < strands; i++) {
            double angle = spin * (i % 2 == 0 ? 1 : -1) + i * 2.4;
            filament(out, matrix, center, radius, angle, i * 1.45,
                    i % 3 == 0 ? 0xF777FF : i % 3 == 1 ? 0xA26DFF : 0xE4CAFF);
        }
        if (detail) {
            for (int i = 0; i < 4; i++) {
                double angle = spin * 1.3 + i * TAU / 4;
                Vec3 from = center.add(spherePoint(angle, Math.sin(angle) * .72, radius));
                Vec3 to = center.add(spherePoint(angle + .78, Math.cos(angle) * .66, radius));
                FourStormBoltRenderer.zigzag(out, matrix, from, to, eye, (int) frame + i * 4,
                        .11 * radius, .034 * radius + .012, .77F, 0x9165FF, 0xF4FCFF);
            }
        }
    }

    private static void filament(VertexConsumer out, Matrix4f matrix, Vec3 center, double radius,
                                 double angle, double tilt, int tint) {
        int steps = 15;
        Vec3 last = filamentPoint(angle, tilt, radius, 0);
        for (int i = 1; i <= steps; i++) {
            double a = (i - 1D) / steps, b = i / (double) steps;
            Vec3 next = filamentPoint(angle, tilt, radius, b);
            double fadeA = Math.sin(a * Math.PI), fadeB = Math.sin(b * Math.PI);
            Vec3 edgeA = last.normalize().scale(radius * (.013 + .032 * fadeA));
            Vec3 edgeB = next.normalize().scale(radius * (.013 + .032 * fadeB));
            vertex(out, matrix, center.add(last.subtract(edgeA)), color(tint, 185 * fadeA));
            vertex(out, matrix, center.add(next.subtract(edgeB)), color(tint, 185 * fadeB));
            vertex(out, matrix, center.add(next.add(edgeB)), color(0xF5C9FF, 220 * fadeB));
            vertex(out, matrix, center.add(last.add(edgeA)), color(0xF5C9FF, 220 * fadeA));
            last = next;
        }
    }

    private static Vec3 filamentPoint(double angle, double tilt, double radius, double t) {
        double phase = angle + t * 3.8;
        double latitude = .30 * Math.sin(t * 8.3 + angle) + .19 * Math.sin(t * 17 - angle * 2);
        return spherePoint(phase, latitude, radius * (.94 + .08 * Math.sin(phase * 2.1 + tilt)))
                .xRot((float) tilt);
    }

    @Override
    public void render(FourPlasmaCharge charge, float yaw, float partial, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
        var matrix = pose.last().pose();
        double pulse = .88 + .12 * Math.sin((charge.tickCount + partial) * .68);
        Vec3 eye = entityRenderDispatcher.camera.getPosition().subtract(charge.getPosition(partial));
        boolean detail = eye.lengthSqr() < 20 * 20;
        sphere(out, matrix, Vec3.ZERO, FourPlasmaCharge.RADIUS * pulse, detail ? 6 : 4, 0x9F50FF, 126);
        sphere(out, matrix, Vec3.ZERO, FourPlasmaCharge.RADIUS * .48, 4, 0xF7DBFF, 233);
        Vec3 direction = charge.getDeltaMovement().normalize();
        if (direction.lengthSqr() < .5) return;
        Vec3 side = direction.cross(eye).normalize();
        if (side.lengthSqr() < .5) side = direction.cross(new Vec3(0, .4, 1)).normalize();
        double length = Math.min(2.8, Math.max(0, charge.tickCount - 1 + partial) * charge.getDeltaMovement().length());
        if (length <= .02) return;
        trail(out, matrix, direction, side, length, .38, 0xAD4DFF, 164);
        if (detail) trail(out, matrix, direction, side, length * .82, .13, 0xF5C0FF, 210);
    }

    private static void trail(VertexConsumer out, Matrix4f matrix, Vec3 direction, Vec3 side,
                              double length, double width, int tint, int alpha) {
        Vec3 previous = Vec3.ZERO;
        Vec3 previousEdge = side.scale(width);
        for (int i = 1; i <= 4; i++) {
            double progress = i / 4D;
            Vec3 next = direction.scale(-length * progress);
            Vec3 edge = side.scale(width * (1 - progress));
            int head = color(tint, alpha * (1 - (i - 1) / 4D));
            int tail = color(tint, alpha * (1 - progress));
            vertex(out, matrix, previous.subtract(previousEdge), head);
            vertex(out, matrix, next.subtract(edge), tail);
            vertex(out, matrix, next.add(edge), tail);
            vertex(out, matrix, previous.add(previousEdge), head);
            previous = next;
            previousEdge = edge;
        }
    }

    private static void sphere(VertexConsumer out, Matrix4f matrix, Vec3 center, double radius,
                               int segments, int rgb, int alpha) {
        int layers = segments / 2;
        for (int row = 0; row < layers; row++) {
            double bottom = Math.PI * (row / (double) layers - .5);
            double top = Math.PI * ((row + 1D) / layers - .5);
            for (int i = 0; i < segments; i++) {
                double a = i * TAU / segments, b = (i + 1) * TAU / segments;
                int tint = color(rgb, alpha * (.78 + .22 * Math.sin(i * 1.8 + row * .53)));
                vertex(out, matrix, center.add(spherePoint(a, bottom, radius)), tint);
                vertex(out, matrix, center.add(spherePoint(b, bottom, radius)), tint);
                vertex(out, matrix, center.add(spherePoint(b, top, radius)), tint);
                vertex(out, matrix, center.add(spherePoint(a, top, radius)), tint);
            }
        }
    }

    private static void ring(VertexConsumer out, Matrix4f matrix, Vec3 center, double radius,
                             double width, double spin, double tilt, int tint) {
        for (int i = 0; i < 18; i++) {
            double a = spin + i * TAU / 18, b = spin + (i + 1) * TAU / 18;
            vertex(out, matrix, center.add(ringPoint(a, radius - width, tilt)), tint);
            vertex(out, matrix, center.add(ringPoint(b, radius - width, tilt)), tint);
            vertex(out, matrix, center.add(ringPoint(b, radius + width, tilt)), tint);
            vertex(out, matrix, center.add(ringPoint(a, radius + width, tilt)), tint);
        }
    }

    private static Vec3 ringPoint(double angle, double radius, double tilt) {
        return new Vec3(radius * Math.cos(angle), 0, radius * Math.sin(angle)).xRot((float) tilt);
    }

    private static Vec3 spherePoint(double angle, double latitude, double radius) {
        double horizontal = radius * Math.cos(latitude);
        return new Vec3(horizontal * Math.cos(angle), radius * Math.sin(latitude), horizontal * Math.sin(angle));
    }

    private static int color(int rgb, double alpha) { return (int) alpha << 24 | rgb; }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 point, int tint) {
        out.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z).setColor(tint);
    }

    @Override public ResourceLocation getTextureLocation(FourPlasmaCharge charge) { return TextureAtlas.LOCATION_BLOCKS; }
}
