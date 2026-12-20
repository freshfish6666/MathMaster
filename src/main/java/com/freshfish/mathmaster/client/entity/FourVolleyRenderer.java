package com.freshfish.mathmaster.client.entity;

import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.line;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.quad;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.tint;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourTrident;
import com.freshfish.mathmaster.entity.FourVolley;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class FourVolleyRenderer {
    private static final int SILVER = 0xF4FAFF, ICE = 0x61C8FF, VIOLET = 0x8569ED, GOLD = 0xFFE0A0;

    private FourVolleyRenderer() {}

    static boolean visible(FourEntity boss, Frustum frustum, double x, double y, double z) {
        if (boss.volleyFrame() == 0) return false;
        var eye = new Vec3(x, y, z);
        if (boss.distanceToSqr(eye) < 48 * 48 && frustum.isVisible(formationBounds(boss))) return true;
        for (var shot : boss.volleyShots()) {
            float flight = boss.volleyFrame() - 1 - shot.fire();
            if (flight < 0 || flight * FourVolley.SPEED > shot.limit() + 4) continue;
            Vec3 p = shot.origin().add(shot.direction().scale(Math.min(shot.limit(), flight * FourVolley.SPEED)));
            if (p.distanceToSqr(eye) < 48 * 48 && frustum.isVisible(new AABB(p, p).inflate(4))) return true;
        }
        return false;
    }

    static void render(FourEntity boss, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers,
                       Frustum frustum) {
        if (boss.volleyFrame() == 0 || boss.isInvisible()) return;
        var mc = Minecraft.getInstance();
        Vec3 base = boss.getPosition(partial);
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition().subtract(base);
        boolean detail = mc.options.particles().get() == ParticleStatus.ALL && eye.lengthSqr() < 28 * 28;
        float age = boss.volleyFrame() - 1 + partial;
        float yaw = Mth.rotLerp(partial, boss.yBodyRotO, boss.yBodyRot);
        Vec3 forward = Vec3.directionFromRotation(0, yaw);
        Vec3 tip = model.tridentTip().yRot(-yaw * Mth.DEG_TO_RAD);
        var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
        var matrix = pose.last().pose();
        if (age < FourVolley.LAST && eye.lengthSqr() < 48 * 48
                && (frustum == null || frustum.isVisible(formationBounds(boss)))) {
            int count = boss.volleyCount();
            for (int i = 0; i < count; i++) {
                int until = FourVolley.fireTick(i, count);
                if (age >= until) continue;
                Vec3 slot = FourVolley.slot(i, count, yaw);
                float reveal = FourTrident.ease(age, 1 + Math.abs((float) (i / 2 - (count / 2 - 1) * .5)) * 2,
                        FourVolley.FIRST);
                if (reveal <= .01F) continue;
                float ready = FourTrident.ease(age, until - FourVolley.LOCK, until - 1);
                Vec3 head = slot.add(0, -.48 * (1 - reveal) + .046 * Math.sin(age * .18 + i), 0);
                float slant = (i / 2 - (count / 2 - 1) * .5F) * 4;
                Vec3 idleAim = Vec3.directionFromRotation(-18 + ready * 13, yaw + slant * (1 - ready));
                trident(out, matrix, eye, head, idleAim, reveal, .48F + .52F * ready, ready, detail);
                if (ready > .5F && detail) {
                    Vec3 mote = head.add(forward.scale(.39));
                    line(out, matrix, eye, head, mote, .08 * ready, tint(SILVER, 180 * ready));
                }
            }
            float pulse = FourTrident.ease(age, 5, FourVolley.FIRST);
            line(out, matrix, eye, tip.subtract(forward.scale(.15)), tip.add(forward.scale(.22)),
                    pulse * .045, tint(ICE, 165 * pulse));
        }
        for (var shot : boss.volleyShots()) {
            float flight = age - shot.fire();
            if (flight < 0) continue;
            double travel = flight * FourVolley.SPEED;
            if (travel > shot.limit() + 4) continue;
            Vec3 head = shot.origin().subtract(base).add(shot.direction().scale(Math.min(shot.limit(), travel)));
            if (eye.distanceToSqr(head) > 48 * 48
                    || (frustum != null && !frustum.isVisible(new AABB(head.add(base), head.add(base)).inflate(4)))) continue;
            if (travel >= shot.limit()) {
                float fade = (float) (1 - (travel - shot.limit()) / 4);
                if (shot.limit() < FourVolley.RANGE - .01) {
                    line(out, matrix, eye, head.add(0, -.22, 0), head.add(0, .42, 0), .10 * fade, tint(GOLD, 218 * fade));
                    line(out, matrix, eye, head, head.subtract(shot.direction().scale(.8)), .095 * fade, tint(SILVER, 215 * fade));
                }
                continue;
            }
            trident(out, matrix, eye, head, shot.direction(), 1, 1, 1, detail);
            Vec3 tail = head.subtract(shot.direction().scale(Math.min(travel, 3.1) + .62));
            line(out, matrix, eye, tail, head, .106, tint(ICE, 123));
            if (detail) line(out, matrix, eye, tail.lerp(head, .38), head, .030, tint(SILVER, 197));
        }
    }

    private static AABB formationBounds(FourEntity boss) {
        return boss.getBoundingBox().inflate(6, 3, 6);
    }

    private static void trident(VertexConsumer out, Matrix4f matrix, Vec3 eye, Vec3 tip, Vec3 dir,
                                float scale, float opacity, float ready, boolean detail) {
        scale *= 2;
        Vec3 axis = dir.cross(new Vec3(0, 1, 0)).normalize();
        if (axis.lengthSqr() < .5) axis = new Vec3(1, 0, 0);
        if (Math.abs(axis.dot(eye.subtract(tip).normalize())) > .86) axis = dir.cross(axis).normalize();
        double length = 1.86 * scale;
        Vec3 fork = tip.subtract(dir.scale(.46 * scale));
        Vec3 handle = tip.subtract(dir.scale(length));
        line(out, matrix, eye, handle, fork, .040 * scale, tint(VIOLET, opacity * 200));
        line(out, matrix, eye, handle.lerp(fork, .10), fork, .019 * scale, tint(ICE, opacity * 225));
        blade(out, matrix, fork, tip, axis.scale(.08 * scale), tint(SILVER, opacity * 245));
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3 side = axis.scale(sign * .23 * scale);
            Vec3 shoulder = fork.add(side).subtract(dir.scale(.08 * scale));
            Vec3 edge = shoulder.add(dir.scale(.28 * scale));
            line(out, matrix, eye, fork, shoulder, .040 * scale, tint(ICE, 222 * opacity));
            blade(out, matrix, shoulder, edge, axis.scale(.055 * scale), tint(SILVER, 233 * opacity));
        }
        if (detail) {
            line(out, matrix, eye, fork.subtract(dir.scale(.24 * scale)), fork, .058 * scale,
                    tint(ready > .5 ? GOLD : ICE, 175 * opacity));
        }
    }

    static void blade(VertexConsumer out, Matrix4f matrix, Vec3 from, Vec3 to, Vec3 side, int color) {
        Vec3 middle = from.lerp(to, .55);
        quad(out, matrix, from, middle.add(side), to, middle.subtract(side), color);
    }
}
