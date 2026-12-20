package com.freshfish.mathmaster.client.entity;

import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.line;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.quad;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.tint;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourTempest;
import com.freshfish.mathmaster.entity.FourTrident;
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

final class FourTempestRenderer {
    private static final int GOLD = 0xFFBF59, SILVER = 0xF4F2FF, VIOLET = 0x8E61FF, BLUE = 0x5AB9FF;

    private FourTempestRenderer() {}

    static boolean visible(FourEntity boss, Frustum frustum, double x, double y, double z) {
        int stage = boss.tempestStage();
        if (stage == 0 || stage == FourTempest.REST) return false;
        Vec3 center = boss.tempestCenter();
        return center.distanceToSqr(x, y, z) <= 64 * 64
                && frustum.isVisible(new AABB(center, center)
                        .inflate(FourTempest.RANGE + 1, 4, FourTempest.RANGE + 1).expandTowards(0, 14, 0));
    }

    static void render(FourEntity boss, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers,
                       Frustum frustum) {
        int stage = boss.tempestStage();
        if (stage == 0 || stage == FourTempest.REST || boss.isInvisible()) return;
        var client = Minecraft.getInstance();
        var camera = client.gameRenderer.getMainCamera();
        Vec3 feet = boss.getPosition(partial);
        Vec3 worldCenter = boss.tempestCenter();
        if (worldCenter.distanceToSqr(camera.getPosition()) > 64 * 64) return;
        Vec3 center = worldCenter.subtract(feet);
        Vec3 eye = camera.getPosition().subtract(feet);
        float frame = boss.tempestFrame() + partial;
        Matrix4f matrix = pose.last().pose();
        boolean detail = client.options.particles().get() == ParticleStatus.ALL && eye.distanceToSqr(center) < 34 * 34;
        if (stage == FourTempest.STOMP || stage == FourTempest.RISE) {
            var glow = buffers.getBuffer(PrismBeamRenderType.BEAM);
            stomp(glow, matrix, center, eye, stage, frame, detail);
            return;
        }
        float grow = stage == FourTempest.CHARGE ? .18F + .82F * FourTrident.ease(frame, 0, FourTempest.CHARGE_TICKS) : 1;
        float fade = stage == FourTempest.FALL ? 1 - FourTrident.ease(frame, 0, 10) : 1;
        if (fade <= 0) return;
        float yaw = Mth.rotLerp(partial, boss.yBodyRotO, boss.yBodyRot);
        Vec3 tip = model.tridentTip().yRot(-yaw * Mth.DEG_TO_RAD);
        Vec3 cloud = center.add(0, FourTempest.CLOUD_HEIGHT, 0);
        if (stage == FourTempest.CHARGE) cloud = tip.add(0, .95, 0).lerp(cloud, grow);
        Vec3 cloudWorld = cloud.add(feet);
        double cloudRadius = FourTempest.RANGE * grow;
        if (frustum == null || frustum.isVisible(new AABB(cloudWorld, cloudWorld).inflate(cloudRadius, 4, cloudRadius))) {
            Vec3 view = eye.subtract(cloud).normalize();
            Vec3 right = new Vec3(view.z, 0, -view.x).normalize();
            if (right.lengthSqr() < .5) right = new Vec3(1, 0, 0);
            Vec3 up = view.cross(right).normalize();
            FourStormRenderer.tempestCloud(buffers.getBuffer(FourStormRenderType.CLOUD), matrix, cloud,
                    right, up, grow, fade, detail);
        }
        var glow = buffers.getBuffer(PrismBeamRenderType.BEAM);
        if (stage == FourTempest.CHARGE || stage == FourTempest.LIVE) {
            cloudArcs(glow, matrix, cloud, eye, frame, grow, detail);
            float timeline = stage == FourTempest.CHARGE ? frame : FourTempest.CHARGE_TICKS + frame;
            warnings(glow, matrix, boss, feet, eye, frustum, cloud, timeline, detail);
            if (stage == FourTempest.CHARGE) charge(glow, matrix, center, tip, eye, boss.tempestHeading(), frame);
            else lasers(glow, matrix, boss, feet, tip, worldCenter.y, frame, frustum, detail);
        }
    }

    private static void stomp(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 eye, int stage,
                              float frame, boolean detail) {
        Vec3 origin = center.add(0, .055, 0);
        float burst = stage == FourTempest.RISE ? frame : 0;
        float opacity = stage == FourTempest.STOMP ? FourTrident.ease(frame, 3, FourTempest.PLANT)
                : 1 - FourTrident.ease(burst, 0, 9);
        if (opacity <= 0) return;
        ring(out, matrix, origin, .38 + .45 * burst, .048, tint(BLUE, 155 * opacity), 28);
        ring(out, matrix, origin, .25 + .28 * burst, .08, tint(SILVER, 210 * opacity), 22);
        for (int i = 0; i < (detail ? 9 : 5); i++) {
            Vec3 direction = Vec3.directionFromRotation(0, 41 * i);
            Vec3 a = origin.add(direction.scale(.26));
            Vec3 b = origin.add(direction.scale(.55 + .1 * burst)).add(direction.yRot(.4F).scale(.15));
            Vec3 c = origin.add(direction.scale(1.08 + .22 * burst));
            line(out, matrix, eye, a, b, .049, tint(VIOLET, 153 * opacity));
            line(out, matrix, eye, b, c, .037, tint(GOLD, 202 * opacity));
        }
    }

    private static void cloudArcs(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 eye,
                                  float frame, float scale, boolean detail) {
        for (int i = 0; i < (detail ? 5 : 3); i++) {
            float time = frame + i * 8.9F;
            float pulse = 1 - (time % 11) / 6;
            if (pulse <= 0) continue;
            Vec3 dir = Vec3.directionFromRotation(0, time * 2.2F + i * 65);
            Vec3 a = center.add(dir.scale((.175 + i * .063) * FourTempest.RANGE * scale)).add(0, .57 * scale, 0);
            Vec3 b = center.add(dir.yRot(.66F).scale((.5 + i * .07) * FourTempest.RANGE * scale)).add(0, -.61 * scale, 0);
            FourStormBoltRenderer.zigzag(out, matrix, a, b, eye, (int) (time / 11) + i * 31, .49,
                    .066, pulse * scale, 0x899BFF, SILVER);
        }
    }

    private static void warnings(VertexConsumer out, Matrix4f matrix, FourEntity boss, Vec3 feet, Vec3 eye,
                                 Frustum frustum, Vec3 cloud, float timeline, boolean detail) {
        for (var batch : boss.tempestBatches()) {
            float until = batch.strikeAt() - timeline;
            for (Vec3 site : batch.sites()) {
                Vec3 p = site.subtract(feet);
                boolean fired = until <= 0;
                Vec3 upper = new Vec3(p.x, cloud.y, p.z);
                if (frustum != null && !frustum.isVisible(new AABB(site, fired ? upper.add(feet) : site).inflate(1.15))) continue;
                if (!fired) {
                    float progress = 1 - Mth.clamp(until / FourTempest.WARNING, 0, 1);
                    ring(out, matrix, p, FourTempest.STRIKE_RADIUS, .047, tint(GOLD, 115 + 111 * progress), 14);
                    ring(out, matrix, p.add(0, .016, 0), .14 + .64 * progress, .037,
                            tint(SILVER, 45 + 129 * progress), 10);
                } else {
                    float fade = Mth.clamp(1 + until / FourTempest.FLASH, 0, 1);
                    FourStormBoltRenderer.zigzag(out, matrix, upper, p, eye,
                            batch.strikeAt() + (int) (site.x * 53 + site.z * 19), .16, .10, fade, GOLD, SILVER);
                    ring(out, matrix, p, FourTempest.STRIKE_RADIUS * (1.1 - .34 * fade), .08,
                            tint(SILVER, 215 * fade), 13);
                    if (detail) line(out, matrix, eye, p, p.add(.61, .49, .35), .04, tint(GOLD, 228 * fade));
                }
            }
        }
    }

    private static void charge(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 tip, Vec3 eye,
                               float heading, float frame) {
        float heat = FourTrident.ease(frame, 1, FourTempest.CHARGE_TICKS);
        ring(out, matrix, tip, .18 + .62 * heat, .042, tint(VIOLET, 214 * heat), 24);
        ring(out, matrix, tip.add(0, .13, 0), .12 + .43 * heat, .029, tint(SILVER, 243 * heat), 21);
        float flare = FourTrident.ease(frame, 22, FourTempest.CHARGE_TICKS);
        for (int i = 0; i < FourTempest.LASERS; i++) {
            Vec3 foot = FourTempest.laserFoot(tip, center.y, heading, 0, i);
            Vec3 end = tip.lerp(foot, .115);
            line(out, matrix, eye, tip, end, .053 * flare, tint(BLUE, 202 * flare));
        }
    }

    private static void lasers(VertexConsumer out, Matrix4f matrix, FourEntity boss, Vec3 feet, Vec3 tip,
                               double ground, float frame, Frustum frustum, boolean detail) {
        float glow = .94F + .06F * Mth.sin(frame * .41F);
        float fade = 1 - .35F * FourTrident.ease(frame, 94, FourTempest.LIVE_TICKS);
        Vec3 origin = feet.add(tip);
        for (int i = 0; i < FourTempest.LASERS; i++) {
            Vec3 hit = FourTempest.laserEnd(boss, origin, ground, boss.tempestHeading(), frame, i);
            if (frustum != null && !frustum.isVisible(new AABB(origin, hit).inflate(.8))) continue;
            Vec3 end = hit.subtract(feet);
            FourRailgunRenderer.tube(out, matrix, tip, end, FourTempest.LASER_RADIUS,
                    tint(VIOLET, 92 * fade), tint(VIOLET, 75 * fade));
            if (detail) FourRailgunRenderer.tube(out, matrix, tip, end, .25,
                    tint(BLUE, 146 * glow * fade), tint(BLUE, 168 * fade));
            FourRailgunRenderer.tube(out, matrix, tip, end, .093,
                    tint(SILVER, 254 * glow * fade), tint(SILVER, 239 * fade));
        }
    }

    private static void ring(VertexConsumer out, Matrix4f matrix, Vec3 center, double radius, double width,
                             int color, int segments) {
        for (int i = 0; i < segments; i++) {
            double a = Math.TAU * i / segments, b = Math.TAU * (i + 1) / segments;
            Vec3 from = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 to = new Vec3(Math.cos(b), 0, Math.sin(b));
            quad(out, matrix, center.add(from.scale(radius)), center.add(to.scale(radius)),
                    center.add(to.scale(radius + width)), center.add(from.scale(radius + width)), color);
        }
    }
}
