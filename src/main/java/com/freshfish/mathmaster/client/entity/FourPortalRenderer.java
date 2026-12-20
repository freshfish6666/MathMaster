package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourPortal;
import com.freshfish.mathmaster.entity.FourTrident;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class FourPortalRenderer {
    private static final double TAU = 2 * Math.PI;
    private static final int ROSE = 0xFF6CBA, LILAC = 0x9E88FF, GOLD = 0xFFD6A4;

    private record Plane(Vec3 side, Vec3 up) {
        static Plane normal(Vec3 direction) {
            Vec3 axis = Math.abs(direction.y) > .94 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 side = direction.cross(axis).normalize();
            return new Plane(side, side.cross(direction).normalize());
        }

        Vec3 at(Vec3 center, double angle, double radius) {
            return center.add(side.scale(radius * Math.cos(angle))).add(up.scale(radius * Math.sin(angle)));
        }
    }

    private record VisibleGate(Plane plane, Vec3 center, float age, boolean showVortex, boolean near,
                               Vec3 beamFrom, Vec3 beamTo) {}

    private FourPortalRenderer() {}

    static void render(FourEntity entity, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers,
                       Frustum frustum, boolean bodyVisible) {
        if (entity.portalFrame() == 0 || entity.isInvisible()) return;
        int tick = entity.portalFrame() - 1;
        float age = tick + partial;
        Vec3 position = entity.getPosition(partial);
        var client = Minecraft.getInstance();
        Vec3 eye = client.gameRenderer.getMainCamera().getPosition().subtract(position);
        boolean fullDetail = client.options.particles().get() == ParticleStatus.ALL;
        boolean handDetail = fullDetail && eye.lengthSqr() <= 24 * 24;
        double spin = age * .19;
        Matrix4f matrix = pose.last().pose();

        var timing = FourPortal.timing(entity.isArmedForm());
        int openTicks = timing.openTicks();
        float localFade = timing.thrown()
                ? FourTrident.ease(age, 0, 9) * (1 - FourTrident.ease(age, timing.endTick() - 8, timing.endTick()))
                : FourPortal.poseStrength(age, timing);
        double localRadius = openingRadius(age, timing.thrown() ? 9 : openTicks) * timing.handScale() * localFade;
        Vec3 palm = Vec3.ZERO;
        Plane handPlane = null;
        boolean localVisible = timing.thrown() ? eye.lengthSqr() <= 48 * 48 : bodyVisible;
        if (localVisible && localFade > (timing.thrown() ? .01F : .05F)) {
            float yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
            float transfer = timing.thrown() ? FourTrident.ease(age, FourPortal.TOSS_START, FourPortal.TOSS_END) : 0;
            Vec3 back = Vec3.directionFromRotation(0, yaw).scale(-1);
            Vec3 behind = back.scale(1.05).add(0, 2.49 + .05 * Math.sin(age * .26), 0);
            float toss = timing.thrown() ? FourPortal.toss(age) : 0;
            Vec3 normal = Vec3.directionFromRotation(Mth.lerp(toss, entity.portalAimPitch(), FourPortal.TOSS_PITCH),
                    entity.portalAimYaw() - FourPortal.TOSS_TURN * toss);
            if (transfer >= 1) {
                palm = behind;
                handPlane = Plane.normal(back);
            } else {
                Vec3 inHand = model.leftPalm().yRot(-yaw * Mth.DEG_TO_RAD).add(normal.scale(.27));
                palm = inHand.lerp(behind, transfer).add(new Vec3(.30, .37, 0).yRot(-yaw * Mth.DEG_TO_RAD)
                        .scale(Math.sin(Math.PI * transfer)));
                handPlane = Plane.normal(normal.lerp(back, transfer).normalize());
            }
            Vec3 center = position.add(palm);
            if (timing.thrown() && frustum != null && !frustum.isVisible(new AABB(center, center).inflate(localRadius + .15))) handPlane = null;
        }
        var gates = new ArrayList<VisibleGate>();
        int visibleVortices = 0;
        for (var gate : entity.portalGates()) {
            float localAge = age - gate.openedAt();
            Vec3 remote = gate.origin().subtract(position);
            if (!visible(localAge, remote, eye, openTicks)) continue;
            boolean vortex = frustum == null || frustum.isVisible(new AABB(gate.origin(), gate.origin()).inflate(1.25));
            Vec3 beamFrom = null;
            Vec3 beamTo = null;
            int flight = tick - gate.openedAt() - openTicks;
            double last = flight * FourPortal.SPEED;
            if (flight >= 0 && last < gate.limit()) {
                double front = Mth.lerp(partial, last, Math.min(gate.limit(), last + FourPortal.SPEED));
                double rear = Math.max(0, front - FourPortal.PULSE_LENGTH);
                if (front - rear > .005) {
                    Vec3 from = gate.origin().add(gate.direction().scale(rear));
                    Vec3 to = gate.origin().add(gate.direction().scale(front));
                    if (frustum == null || frustum.isVisible(new AABB(from, to).inflate(FourPortal.RADIUS))) {
                        beamFrom = from.subtract(position);
                        beamTo = to.subtract(position);
                    }
                }
            }
            if (!vortex && beamFrom == null) continue;
            if (vortex) visibleVortices++;
            gates.add(new VisibleGate(Plane.normal(gate.direction()), remote, localAge, vortex,
                    eye.distanceToSqr(remote) <= 24 * 24, beamFrom, beamTo));
        }
        if (handPlane == null && gates.isEmpty()) return;
        boolean remoteDetail = fullDetail && visibleVortices <= 3;
        if (handPlane != null || visibleVortices > 0) {
            var dark = buffers.getBuffer(FourStormRenderType.BOLT);
            if (handPlane != null) disk(dark, matrix, handPlane, palm, localRadius, handDetail ? 28 : 18, localFade);
            for (var gate : gates) {
                if (!gate.showVortex()) continue;
                disk(dark, matrix, gate.plane(), gate.center(), openingRadius(gate.age(), openTicks),
                        remoteDetail && gate.near() ? 28 : 18, fade(gate.age(), openTicks));
            }
        }

        var glow = buffers.getBuffer(PrismBeamRenderType.BEAM);
        if (handPlane != null) {
            vortex(glow, matrix, handPlane, palm, localRadius, -spin, handDetail ? 28 : 18, localFade, handDetail);
        }
        for (var gate : gates) {
            boolean detail = remoteDetail && gate.near();
            if (gate.showVortex()) {
                vortex(glow, matrix, gate.plane(), gate.center(), openingRadius(gate.age(), openTicks),
                        gate.age() * .19, detail ? 28 : 18, fade(gate.age(), openTicks), detail);
            }
            if (gate.beamFrom() != null) {
                laser(glow, matrix, gate.plane(), gate.beamFrom(), gate.beamTo(), FourPortal.RADIUS, 0xA26CFF, 126);
                if (detail) laser(glow, matrix, gate.plane(), gate.beamFrom(), gate.beamTo(), .29, 0x78D6FF, 208);
                laser(glow, matrix, gate.plane(), gate.beamFrom(), gate.beamTo(), .105, 0xECF8FF, 252);
            }
        }
    }

    private static boolean visible(float age, Vec3 site, Vec3 eye, int openTicks) {
        return age >= 0 && age < openTicks + FourPortal.CLOSE_TICKS
                && site.distanceToSqr(eye) <= 48 * 48;
    }

    private static float fade(float age, int openTicks) {
        return Mth.clamp(1 - (age - openTicks) / FourPortal.CLOSE_TICKS, 0, 1);
    }

    private static double openingRadius(float age, int openTicks) {
        float t = Mth.clamp(age / openTicks, 0, 1);
        return .12 + .86 * t * t * (3 - 2 * t);
    }

    private static void disk(VertexConsumer out, Matrix4f matrix, Plane plane, Vec3 center, double radius,
                             int segments, double fade) {
        int middle = color(0x21132D, fade * 214);
        int edge = color(0x54244F, fade * 128);
        for (int i = 0; i < segments; i++) {
            vertex(out, matrix, center, middle);
            vertex(out, matrix, plane.at(center, i * TAU / segments, radius), edge);
            vertex(out, matrix, plane.at(center, (i + 1) * TAU / segments, radius), edge);
            vertex(out, matrix, center, middle);
        }
    }

    private static void vortex(VertexConsumer out, Matrix4f matrix, Plane plane, Vec3 center, double radius,
                               double spin, int segments, double fade, boolean detail) {
        for (int i = 0; i < segments; i++) {
            double a = i * TAU / segments, b = (i + 1) * TAU / segments;
            double pulse = .56 + .44 * Math.sin(a * 4 + spin);
            band(out, matrix, plane, center, a, b, radius, radius, .075 * radius,
                    color(palette(a + spin), fade * (144 + 95 * pulse)));
        }
        int arms = detail ? 3 : 2;
        int steps = detail ? 12 : 8;
        for (int arm = 0; arm < arms; arm++) {
            double start = spin + arm * TAU / arms;
            for (int i = 0; i < steps; i++) {
                double a = i / (double) steps, b = (i + 1D) / steps;
                band(out, matrix, plane, center, start + a * 5.9, start + b * 5.9,
                        radius * (.09 + .89 * a), radius * (.09 + .89 * b),
                        radius * (.042 + .043 * a), color(palette(start + a * 3), fade * (89 + 143 * a)));
            }
        }
        if (!detail) return;
        for (int i = 0; i < 9; i++) {
            double angle = spin * 1.23 + i * TAU / 9;
            double flicker = .6 + .4 * Math.sin(spin * 2 + i);
            band(out, matrix, plane, center, angle, angle + .11, radius * 1.055,
                    radius * (1.09 + .08 * flicker), radius * .018, color(GOLD, fade * flicker * 210));
        }
    }

    private static void band(VertexConsumer out, Matrix4f matrix, Plane plane, Vec3 center, double a, double b,
                             double first, double second, double width, int color) {
        vertex(out, matrix, plane.at(center, a, first - width), color);
        vertex(out, matrix, plane.at(center, b, second - width), color);
        vertex(out, matrix, plane.at(center, b, second + width), color);
        vertex(out, matrix, plane.at(center, a, first + width), color);
    }

    private static void laser(VertexConsumer out, Matrix4f matrix, Plane plane, Vec3 from, Vec3 to,
                              double radius, int rgb, int alpha) {
        int tail = color(rgb, alpha * .23), head = color(rgb, alpha);
        for (int i = 0; i < 8; i++) {
            double a = i * TAU / 8, b = (i + 1) * TAU / 8;
            vertex(out, matrix, plane.at(from, a, radius * .83), tail);
            vertex(out, matrix, plane.at(to, a, radius), head);
            vertex(out, matrix, plane.at(to, b, radius), head);
            vertex(out, matrix, plane.at(from, b, radius * .83), tail);
        }
    }

    private static int palette(double angle) {
        double blend = (1 + Math.sin(angle)) * .5;
        return blend < .66 ? FastColor.ARGB32.lerp((float) (blend / .66), ROSE, LILAC)
                : FastColor.ARGB32.lerp((float) ((blend - .66) / .34), LILAC, GOLD);
    }

    private static int color(int rgb, double alpha) { return (int) Math.clamp(alpha, 0, 255) << 24 | rgb; }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 p, int tint) {
        out.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(tint);
    }
}
