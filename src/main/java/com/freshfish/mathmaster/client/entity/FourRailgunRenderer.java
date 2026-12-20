package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourRailgun;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class FourRailgunRenderer {
    private static final int SIDES = 10;
    private static final double TAU = 2 * Math.PI;

    private FourRailgunRenderer() {}

    static void render(FourEntity entity, FourModel model, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, Frustum frustum, boolean bodyVisible) {
        int frame = entity.railgunFrame();
        if (frame == 0 || entity.isInvisible()) return;
        var timing = FourRailgun.timing(entity.isArmedForm());
        float elapsed = frame - 1 + partialTick;
        var matrix = pose.last().pose();
        if (frame - 1 < timing.fire()) {
            if (!bodyVisible) return;
            float yaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            float head = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.getYHeadRot());
            float pitch = entity.getViewXRot(partialTick);
            float strength = FourRailgun.poseStrength(elapsed, timing);
            Vec3 palm = chargeOrigin(entity, model, yaw, head, pitch, strength);
            charge(buffers.getBuffer(PrismBeamRenderType.BEAM), matrix, palm, elapsed / timing.fire(), strength);
            return;
        }

        float beamAge = elapsed - timing.fire();
        var path = remainingPath(entity.railgunPath(), beamAge);
        if (path.size() < 2) return;
        var client = Minecraft.getInstance();
        Vec3 eye = client.gameRenderer.getMainCamera().getPosition();
        boolean fullDetail = client.options.particles().get() == ParticleStatus.ALL;
        Vec3 position = entity.getPosition(partialTick);
        VertexConsumer buffer = null;
        double feather = 1.4 * Mth.clamp(beamAge / 2, 0, 1);
        double distance = 0;
        for (int i = 1; i < path.size(); i++) {
            Vec3 start = path.get(i - 1);
            Vec3 end = path.get(i);
            double length = start.distanceTo(end);
            var bounds = new AABB(start, end).inflate(FourRailgun.BEAM_RADIUS);
            if (frustum != null && !frustum.isVisible(bounds)) {
                distance += length;
                continue;
            }
            if (buffer == null) buffer = buffers.getBuffer(PrismBeamRenderType.BEAM);
            Vec3 from = start.subtract(position);
            Vec3 to = end.subtract(position);
            boolean detail = fullDetail && bounds.distanceToSqr(eye) <= 24 * 24;
            double fadingLength = Math.clamp(feather - distance, 0, length);
            Vec3 lit = length > 0 ? from.lerp(to, fadingLength / length) : to;
            float endAlpha = fadeAlongTail(distance + length, feather);
            if (fadingLength > 0) {
                beam(buffer, matrix, from, lit, fadeAlongTail(distance, feather), endAlpha, detail);
            }
            if (fadingLength < length) beam(buffer, matrix, lit, to, 1, 1, detail);
            distance += length;
        }
    }

    static Vec3 chargeOrigin(FourEntity entity, FourModel model, float body, float yaw, float pitch, float strength) {
        if (!entity.isArmedForm()) return FourRailgun.muzzle(Vec3.ZERO, body, yaw, pitch, strength);
        return model.leftPalm().yRot(-body * Mth.DEG_TO_RAD)
                .add(Vec3.directionFromRotation(pitch, yaw).scale(.095 * strength));
    }

    static List<Vec3> remainingPath(List<Vec3> path, float beamAge) {
        if (path.size() < 2 || beamAge >= FourRailgun.BEAM_TICKS) return List.of();
        if (beamAge <= 0) return path;
        double length = 0;
        for (int i = 1; i < path.size(); i++) length += path.get(i - 1).distanceTo(path.get(i));
        double consumed = length * beamAge / FourRailgun.BEAM_TICKS;
        for (int i = 1; i < path.size(); i++) {
            Vec3 from = path.get(i - 1), to = path.get(i);
            double segment = from.distanceTo(to);
            if (consumed < segment) {
                var remaining = new ArrayList<Vec3>(path.size() - i + 1);
                remaining.add(from.lerp(to, consumed / segment));
                remaining.addAll(path.subList(i, path.size()));
                return remaining;
            }
            consumed -= segment;
        }
        return List.of();
    }

    private static float fadeAlongTail(double distance, double feather) {
        return feather == 0 ? 1 : (float) Math.clamp(distance / feather, 0, 1);
    }

    private static void beam(VertexConsumer out, Matrix4f pose, Vec3 from, Vec3 to, float start, float end,
                             boolean detail) {
        tube(out, pose, from, to, FourRailgun.BEAM_RADIUS, tint(0xFF4924, 75, start), tint(0xFF4924, 75, end));
        if (detail) tube(out, pose, from, to, .64, tint(0xFF7429, 142, start), tint(0xFF7429, 142, end));
        tube(out, pose, from, to, .19, tint(0xFFE3A6, 238, start), tint(0xFFE3A6, 238, end));
    }

    private static void charge(VertexConsumer out, Matrix4f pose, Vec3 center, float progress, float strength) {
        double size = (.09 + .20 * progress) * strength;
        if (size < .01) return;
        crystal(out, pose, center, size, tint(0xFF8D42, 164, strength));
        crystal(out, pose, center, size * .42, tint(0xFFF2BD, 235, strength));
    }

    static void tube(VertexConsumer out, Matrix4f pose, Vec3 from, Vec3 to, double radius,
                     int startColor, int endColor) {
        Vec3 direction = to.subtract(from).normalize();
        if (direction.lengthSqr() < .5) return;
        Vec3 axis = Math.abs(direction.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side = direction.cross(axis).normalize().scale(radius);
        Vec3 up = direction.cross(side).normalize().scale(radius);
        Vec3 previous = side;
        for (int i = 1; i <= SIDES; i++) {
            double angle = i * TAU / SIDES;
            Vec3 next = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            vertex(out, pose, from.add(previous), startColor);
            vertex(out, pose, to.add(previous), endColor);
            vertex(out, pose, to.add(next), endColor);
            vertex(out, pose, from.add(next), startColor);
            previous = next;
        }
    }

    static void crystal(VertexConsumer out, Matrix4f pose, Vec3 center, double size, int color) {
        Vec3 top = center.add(0, size, 0);
        Vec3 bottom = center.add(0, -size, 0);
        Vec3[] rim = {center.add(size, 0, 0), center.add(0, 0, size),
                center.add(-size, 0, 0), center.add(0, 0, -size)};
        for (int i = 0; i < rim.length; i++) {
            Vec3 a = rim[i], b = rim[(i + 1) % rim.length];
            vertex(out, pose, top, color);
            vertex(out, pose, a, color);
            vertex(out, pose, b, color);
            vertex(out, pose, b, color);
            vertex(out, pose, bottom, color);
            vertex(out, pose, b, color);
            vertex(out, pose, a, color);
            vertex(out, pose, a, color);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Vec3 point, int color) {
        out.addVertex(pose, (float) point.x, (float) point.y, (float) point.z).setColor(color);
    }

    private static int tint(int rgb, int alpha, float fade) {
        return ((int) (alpha * fade) << 24) | rgb;
    }
}
