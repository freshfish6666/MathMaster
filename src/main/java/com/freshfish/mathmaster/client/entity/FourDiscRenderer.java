package com.freshfish.mathmaster.client.entity;

import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.line;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.quad;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.tint;
import static com.freshfish.mathmaster.client.entity.FourVolleyRenderer.blade;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourDisc;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourTrident;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class FourDiscRenderer {
    private static final double RANGE_SQ = 44 * 44;
    private static final int SILVER = 0xEFF8FF, ICE = 0x79D1FF, VIOLET = 0x9865FA, GOLD = 0xFFE5A4;

    static boolean visible(FourEntity boss, Frustum frustum, double x, double y, double z) {
        long now = boss.level().getGameTime();
        for (var disc : boss.discs()) {
            double age = now - disc.released();
            if (age >= FourDisc.FLIGHT_TICKS + FourDisc.FADE_TICKS) continue;
            Vec3 point = disc.point(age);
            if (point.distanceToSqr(x, y, z) < RANGE_SQ && frustum.isVisible(bounds(point))) return true;
        }
        return false;
    }

    static void render(FourEntity boss, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers,
                       Frustum frustum) {
        var discs = boss.discs();
        if (boss.isInvisible() || (boss.discFrame() == 0 && discs.isEmpty())) return;
        var mc = Minecraft.getInstance();
        Vec3 base = boss.getPosition(partial);
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 eye = camera.subtract(base);
        var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
        var matrix = pose.last().pose();
        if (boss.discFrame() > 0 && eye.lengthSqr() < RANGE_SQ) {
            float time = boss.discFrame() - 1 + partial;
            boolean second = boss.discDouble() && time >= FourDisc.SECOND - FourDisc.SECOND_WINDUP;
            float age = time - (second ? FourDisc.SECOND : FourDisc.FIRST);
            float glow = FourTrident.ease(age, -6, 0) * (1 - FourTrident.ease(age, 0, 4));
            float yaw = Mth.rotLerp(partial, boss.yBodyRotO, boss.yBodyRot);
            Vec3 grip = model.tridentGrip().yRot(-yaw * Mth.DEG_TO_RAD);
            Vec3 tip = model.tridentTip().yRot(-yaw * Mth.DEG_TO_RAD);
            line(out, matrix, eye, grip.lerp(tip, .48), tip, .09 * glow, tint(VIOLET, 154 * glow));
            line(out, matrix, eye, grip.lerp(tip, .61), tip, .035 * glow, tint(SILVER, 250 * glow));
        }
        long now = boss.level().getGameTime();
        for (var disc : discs) {
            float age = Math.max(0, now - disc.released() + partial);
            if (age >= FourDisc.FLIGHT_TICKS + FourDisc.FADE_TICKS) continue;
            Vec3 world = disc.point(age);
            if (world.distanceToSqr(camera) > RANGE_SQ || (frustum != null && !frustum.isVisible(bounds(world)))) continue;
            Vec3 center = world.subtract(base);
            Vec3 forward = Vec3.directionFromRotation(0, disc.yaw());
            Vec3 across = new Vec3(-forward.z, .27 * disc.side(), forward.x).normalize();
            if (age < FourDisc.FLIGHT_TICKS) {
                wheel(out, matrix, eye, center, forward, across, age * 1.10F, disc.side());
                guide(out, matrix, eye, base, disc, age);
            } else {
                burst(out, matrix, eye, center, forward, across, (age - FourDisc.FLIGHT_TICKS) / FourDisc.FADE_TICKS);
            }
        }
    }

    private static void wheel(VertexConsumer out, Matrix4f matrix, Vec3 eye, Vec3 center, Vec3 forward, Vec3 across,
                              float age, int side) {
        float spin = age * side;
        Vec3 axis = offset(forward, across, spin, 1);
        Vec3 width = offset(forward, across, spin + Math.PI / 2, 1);
        Vec3 tip = center.add(axis.scale(1.68)), fork = center.add(axis.scale(.88));
        Vec3 handle = center.add(axis.scale(-1.57));
        line(out, matrix, eye, handle, fork, .086, tint(VIOLET, 237));
        line(out, matrix, eye, handle, fork, .034, tint(ICE, 252));
        blade(out, matrix, fork, tip, width.scale(.19), tint(SILVER, 255));
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3 barb = fork.add(width.scale(sign * .42)).subtract(axis.scale(.18));
            line(out, matrix, eye, fork, barb, .065, tint(ICE, 248));
            blade(out, matrix, barb, barb.add(axis.scale(.59)), width.scale(.105), tint(SILVER, 247));
        }
        for (int strand = 0; strand < 2; strand++) {
            double start = spin + strand * Math.PI;
            for (int i = 0; i < 12; i++) {
                double a = start - i * .215 * side, b = a - .215 * side;
                float fade = 1 - i / 12F;
                Vec3 outerA = center.add(offset(forward, across, a, FourDisc.RADIUS));
                Vec3 outerB = center.add(offset(forward, across, b, FourDisc.RADIUS));
                double inner = FourDisc.RADIUS - (.18 + .24 * fade);
                quad(out, matrix, outerA, outerB, center.add(offset(forward, across, b, inner)),
                        center.add(offset(forward, across, a, inner)), tint(VIOLET, fade * 183));
                line(out, matrix, eye, outerA, outerB, .037 * fade, tint(strand == 0 ? ICE : SILVER, fade * 245));
            }
        }
    }

    private static void guide(VertexConsumer out, Matrix4f matrix, Vec3 eye, Vec3 base, FourDisc.View disc, float age) {
        Vec3 a = disc.point(age + .9).subtract(base).add(0, -.14, 0);
        for (int i = 1; i <= 6; i++) {
            Vec3 b = disc.point(age + .9 + i * .67).subtract(base).add(0, -.14, 0);
            line(out, matrix, eye, a, b, .016, tint(ICE, 84 - i * 10));
            a = b;
        }
    }

    private static void burst(VertexConsumer out, Matrix4f matrix, Vec3 eye, Vec3 center, Vec3 forward, Vec3 across,
                              float age) {
        for (int i = 0; i < 12; i++) {
            double angle = i * 2.4;
            Vec3 ray = offset(forward, across, angle, .62 + .13 * (i % 5)).add(0, .08 * (i % 4), 0);
            line(out, matrix, eye, center.add(ray.scale(.65 + age)), center.add(ray.scale(1 + 1.25 * age)),
                    .031 * (1 - age), tint(i % 4 == 0 ? GOLD : SILVER, 212 * (1 - age)));
        }
    }

    private static Vec3 offset(Vec3 forward, Vec3 across, double angle, double radius) {
        return forward.scale(Math.cos(angle) * radius).add(across.scale(Math.sin(angle) * radius));
    }

    private static AABB bounds(Vec3 point) { return new AABB(point, point).inflate(5, 1.7, 5); }
}
