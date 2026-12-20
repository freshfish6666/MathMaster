package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourMotion;
import com.freshfish.mathmaster.entity.FourTrident;
import com.freshfish.mathmaster.entity.FourThrust;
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
import org.joml.Vector3f;

final class FourTridentRenderer {
    private static final int SILVER = 0xF1FCFF, ICE = 0x63D8FF, VIOLET = 0x9864FF, GOLD = 0xFFE2A4;
    private final FourRig trail = new FourRig();

    void render(FourEntity boss, float partial, PoseStack pose, MultiBufferSource buffers, Frustum frustum) {
        if (boss.isInvisible() || (boss.tridentFrame() == 0 && boss.tridentWaveAge() < 0 && boss.thrustFrame() == 0)) return;
        var mc = Minecraft.getInstance();
        Vec3 feet = boss.getPosition(partial);
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        boolean detail = mc.options.particles().get() == ParticleStatus.ALL && eye.distanceToSqr(feet) < 24 * 24;
        var matrix = pose.last().pose();
        if (boss.thrustFrame() != 0 && eye.distanceToSqr(feet) < 48 * 48) {
            Vec3 dir = Vec3.directionFromRotation(0, boss.thrustYaw());
            if (frustum == null || frustum.isVisible(thrustBounds(boss, feet, dir))) {
                float yaw = Mth.rotLerp(partial, boss.yBodyRotO, boss.yBodyRot);
                thrust(buffers.getBuffer(PrismBeamRenderType.BEAM), matrix, boss, partial, yaw, dir,
                        eye.subtract(feet), detail);
            }
        }
        if (boss.tridentFrame() != 0 && eye.distanceToSqr(feet) <= 48 * 48
                && (frustum == null || frustum.isVisible(boss.getBoundingBox().inflate(4)))) {
            var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
            float frame = boss.tridentFrame() - 1 + partial;
            float yaw = Mth.rotLerp(partial, boss.yBodyRotO, boss.yBodyRot);
            var motion = boss.getMotionPose(partial);
            var blade = blade(motion, boss.tickCount + partial, frame, yaw);
            if (frame < FourTrident.WINDUP) {
                float heat = FourTrident.ease(frame, 3, FourTrident.WINDUP);
                line(out, matrix, eye.subtract(feet), blade.tip().lerp(blade.grip(), .7), blade.tip(),
                        .11 * heat, tint(ICE, 156 * heat));
                line(out, matrix, eye.subtract(feet), blade.tip().lerp(blade.grip(), .34), blade.tip(),
                        .038 * heat, tint(SILVER, 232 * heat));
                spark(out, matrix, blade.tip(), eye.subtract(feet), .16 + .10 * heat, heat, GOLD);
            }
            ribbon(out, matrix, motion, boss.tickCount + partial, yaw, frame, FourTrident.WINDUP,
                    FourTrident.SWEEP_END, ICE, detail);
            ribbon(out, matrix, motion, boss.tickCount + partial, yaw, frame, FourTrident.RETURN_START,
                    FourTrident.RELEASE, VIOLET, detail);
            if (frame > FourTrident.WINDUP && frame < FourTrident.SWEEP_END + 8) {
                Vec3 localEye = eye.subtract(feet);
                sweepGlow(out, matrix, localEye, boss.tridentYaw(), frame, detail);
                if (detail) sparks(out, matrix, localEye, boss.tridentYaw(), frame);
            }
        }
        var wave = boss.tridentWave();
        if (wave == null || boss.tridentWaveAge() < 0) return;
        float age = boss.tridentWaveAge() + partial;
        double travel = Math.min(wave.limit(), age * FourTrident.WAVE_SPEED);
        Vec3 middle = wave.point(travel, 0);
        if (middle.distanceToSqr(eye) > 48 * 48
                || (frustum != null && !frustum.isVisible(new AABB(middle, middle).inflate(2.55)))) return;
        crescent(buffers.getBuffer(PrismBeamRenderType.BEAM), matrix, wave, feet, eye, travel, age, detail);
    }

    static boolean visible(FourEntity boss, Frustum frustum, double x, double y, double z) {
        if (boss.thrustFrame() != 0 && boss.distanceToSqr(x, y, z) < 48 * 48
                && frustum.isVisible(thrustBounds(boss, boss.position(), Vec3.directionFromRotation(0, boss.thrustYaw())))) {
            return true;
        }
        if (boss.tridentFrame() != 0 && boss.distanceToSqr(x, y, z) < 48 * 48
                && frustum.isVisible(boss.getBoundingBox().inflate(4))) return true;
        var wave = boss.tridentWave();
        if (wave == null || boss.tridentWaveAge() < 0) return false;
        var point = wave.point(Math.min(wave.limit(), boss.tridentWaveAge() * FourTrident.WAVE_SPEED), 0);
        return point.distanceToSqr(x, y, z) < 48 * 48 && frustum.isVisible(new AABB(point, point).inflate(3.0));
    }

    private static AABB thrustBounds(FourEntity boss, Vec3 feet, Vec3 direction) {
        return new AABB(feet.subtract(direction.scale(Math.min(4, boss.thrustTraveled()))),
                feet.add(direction.scale(boss.thrustRoute()))).inflate(2.5, 3, 2.5);
    }

    private void thrust(VertexConsumer out, Matrix4f matrix, FourEntity boss, float partial, float yaw, Vec3 dir,
                        Vec3 eye, boolean detail) {
        float frame = boss.thrustFrame() - 1 + partial;
        trail.poseThrust(frame);
        var blade = new Blade(worldOffset(trail.tridentTip(), yaw), worldOffset(trail.tridentGrip(), yaw));
        Vec3 side = new Vec3(dir.z, 0, -dir.x);
        if (frame < FourThrust.DASH) {
            float heat = FourTrident.ease(frame, 1, FourThrust.LOCK);
            int lanes = detail ? 3 : 1;
            for (int i = 0; i < lanes; i++) {
                double angle = frame * .6 + i * Math.PI * 2 / lanes;
                double span = (.14 - heat * .072) * (i == 0 && lanes == 1 ? 0 : 1);
                Vec3 offset = side.scale(span * Math.cos(angle)).add(0, span * Math.sin(angle), 0);
                double head = .45 + .54 * ((frame * .137 + i * .31) % 1);
                line(out, matrix, eye, blade.at(head - .39).add(offset), blade.at(head).add(offset.scale(.55)),
                        .041 * heat, tint(i == 1 ? VIOLET : ICE, heat * 224));
            }
            if (frame >= FourThrust.LOCK) {
                float glow = .62F + .38F * FourTrident.ease(frame, FourThrust.LOCK, FourThrust.DASH);
                Vec3 floor = new Vec3(0, .045, 0);
                Vec3 end = floor.add(dir.scale(boss.thrustRoute()));
                line(out, matrix, eye, floor, end, .05, tint(ICE, 146 * glow));
                line(out, matrix, eye, floor, end, .017, tint(SILVER, 234 * glow));
                spark(out, matrix, blade.tip(), eye, .24, glow, SILVER);
            }
            return;
        }
        float fade = 1 - FourTrident.ease(frame, FourThrust.RECOVERY, FourThrust.RECOVERY + 8);
        if (fade <= 0 || boss.thrustTraveled() <= .001) return;
        Vec3 tip = blade.tip();
        Vec3 wake = dir.scale(-Math.min(boss.thrustTraveled(), 4) * (.48 + .52 * fade));
        for (int i = -1; i <= 1; i++) {
            Vec3 prong = tip.add(side.scale(i * .20));
            Vec3 back = prong.add(wake).add(side.scale(i * .24)).add(0, -.26, 0);
            line(out, matrix, eye, back, prong, .15 * fade, tint(i == 0 ? VIOLET : ICE, 116 * fade));
            line(out, matrix, eye, back.lerp(prong, .29), prong, .034 * fade, tint(SILVER, 224 * fade));
        }
        Vec3 floor = new Vec3(0, .09, 0);
        line(out, matrix, eye, floor.add(wake), floor, .14 * fade, tint(ICE, 104 * fade));
        if (detail) {
            float brake = FourTrident.ease(frame, FourThrust.RECOVERY, FourThrust.RECOVERY + 7);
            for (int i = 0; i < 7; i++) {
                double branch = (i % 2 == 0 ? 1 : -1) * (.16 + i * .06 + brake * .63);
                Vec3 start = floor.add(wake.scale(.08 + i * .15)).add(side.scale(branch)).add(0, .03 + brake * .19, 0);
                line(out, matrix, eye, start, start.add(dir.scale(-.28)).add(side.scale(branch * .32)).add(0, .13, 0),
                        .019, tint(GOLD, 180 * fade));
            }
        }
    }

    private record Blade(Vec3 tip, Vec3 grip) {
        Vec3 at(double length) { return grip.lerp(tip, length); }
    }

    private Blade blade(FourMotion.Pose motion, float age, float frame, float yaw) {
        trail.poseArmed(motion, age, 0, 0, 0, frame);
        return new Blade(worldOffset(trail.tridentTip(), yaw), worldOffset(trail.tridentGrip(), yaw));
    }

    private static Vec3 worldOffset(Vector3f point, float yaw) {
        return new Vec3(point.x, 1.501F - point.y, -point.z).yRot(-yaw * Mth.DEG_TO_RAD);
    }

    private void ribbon(VertexConsumer out, Matrix4f matrix, FourMotion.Pose motion, float age, float yaw,
                        float frame, int start, int end, int color, boolean detail) {
        if (frame <= start || frame >= end + 9) return;
        int samples = detail ? 13 : 7;
        float first = Math.max(start, frame - 9), last = Math.min(frame, end);
        float alpha = 1 - FourTrident.ease(frame, end, end + 9);
        Blade a = blade(motion, age, first, yaw);
        for (int i = 1; i <= samples; i++) {
            float t = i / (float) samples;
            Blade b = blade(motion, age, Mth.lerp(t, first, last), yaw);
            float fade = alpha * (.13F + t * .87F);
            quad(out, matrix, a.at(.26), a.at(1.04), b.at(1.04), b.at(.26), tint(color, 166 * fade));
            quad(out, matrix, a.at(.92), a.at(1.08), b.at(1.08), b.at(.92), tint(SILVER, 240 * fade));
            if (detail) quad(out, matrix, a.at(.66).add(0, .065, 0), a.at(.80).add(0, .065, 0),
                    b.at(.80).add(0, .065, 0), b.at(.66).add(0, .065, 0), tint(GOLD, 113 * fade));
            a = b;
        }
    }

    private static void sparks(VertexConsumer out, Matrix4f matrix, Vec3 eye, float yaw, float frame) {
        for (int i = 0; i < 10; i++) {
            float when = FourTrident.WINDUP + i * .45F;
            float time = frame - when;
            if (time < 0 || time >= 6) continue;
            Vec3 dir = Vec3.directionFromRotation(0, yaw + FourTrident.sweepAngle(when));
            Vec3 center = dir.scale(2.65 + (i % 3) * .25 + time * .125).add(0, 1.40 + time * (.08 - .019 * (i % 3)), 0);
            Vec3 end = center.add(dir.scale(.18 + .025 * (i % 4))).add(0, .13, 0);
            line(out, matrix, eye, center, end, .026, tint(i % 3 == 0 ? SILVER : GOLD, 225 * (1 - time / 6)));
        }
    }

    private static void sweepGlow(VertexConsumer out, Matrix4f matrix, Vec3 eye, float yaw, float frame, boolean detail) {
        int samples = detail ? 22 : 12;
        float from = Math.max(FourTrident.WINDUP, frame - 7);
        float to = Math.min(FourTrident.SWEEP_END, frame);
        if (to <= from) return;
        Vec3 center = new Vec3(0, 1.28, 0);
        Vec3 a = FourTrident.sweepEdge(center, yaw, from);
        float fade = 1 - FourTrident.ease(frame, FourTrident.SWEEP_END, FourTrident.SWEEP_END + 8);
        for (int i = 1; i <= samples; i++) {
            float t = i / (float) samples;
            Vec3 b = FourTrident.sweepEdge(center, yaw, Mth.lerp(t, from, to));
            float glow = fade * (.18F + .82F * t);
            double height = .045 + .15 * Math.sin(Math.PI * t);
            quad(out, matrix, a.lerp(center, .42).add(0, height, 0), a, b, b.lerp(center, .42).add(0, height, 0),
                    tint(ICE, 108 * glow));
            line(out, matrix, eye, a, b, .033 + .037 * t, tint(SILVER, 210 * glow));
            a = b;
        }
    }

    private static void crescent(VertexConsumer out, Matrix4f matrix, FourTrident.Wave wave, Vec3 feet, Vec3 eye,
                                 double travel, float age, boolean detail) {
        float stop = (float) Math.ceil(wave.limit() / FourTrident.WAVE_SPEED);
        float fade = 1 - FourTrident.ease(age, stop, stop + FourTrident.IMPACT_TICKS);
        if (fade <= 0) return;
        Vec3 forward = wave.forward();
        Vec3 acrossWave = Vec3.directionFromRotation(0, wave.yaw() + 90);
        int segments = detail ? 24 : 14;
        for (int i = 0; i < segments; i++) {
            double a = 2D * i / segments - 1, b = 2D * (i + 1) / segments - 1;
            Vec3 from = wave.point(travel, a).subtract(feet), to = wave.point(travel, b).subtract(feet);
            double belly = Math.sqrt(Math.max(0, 1 - Math.pow((a + b) * .5, 2)));
            Vec3 aft = forward.scale(-(.12 + .78 * belly)).add(acrossWave.scale(-.22 * belly))
                    .add(0, .33 * belly, 0);
            Vec3 rise = new Vec3(0, .045 + .075 * belly, 0);
            quad(out, matrix, from, from.add(aft).subtract(rise), to.add(aft).subtract(rise), to, tint(VIOLET, 146 * fade));
            quad(out, matrix, from, from.add(aft.scale(.28)).add(rise), to.add(aft.scale(.28)).add(rise), to,
                    tint(ICE, 129 * fade));
            line(out, matrix, eye.subtract(feet), from, to, (.033 + .044 * belly) * fade, tint(SILVER, 236 * fade));
            if (detail && i % 4 == 0) {
                double length = travel > .4 ? Math.min(travel, .65 + .35 * Math.sin(age * .7 + i)) : travel;
                Vec3 echo = from.subtract(forward.scale(length));
                line(out, matrix, eye.subtract(feet), echo, echo.subtract(forward.scale(.14)).add(0, .085, 0),
                        .022, tint(GOLD, 139 * belly * fade));
            }
        }
        if (wave.limit() < FourTrident.WAVE_RANGE && age >= stop) {
            Vec3 p = wave.point(travel, 0).subtract(feet);
            spark(out, matrix, p, eye.subtract(feet), .36 + .42 * (1 - fade), fade, SILVER);
            spark(out, matrix, p, eye.subtract(feet), .67 + .37 * (1 - fade), fade * .60F, VIOLET);
        }
    }

    private static void spark(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 eye, double size, float alpha, int color) {
        if (alpha <= .01) return;
        Vec3 up = new Vec3(0, size, 0);
        Vec3 side = eye.subtract(center).cross(up).normalize().scale(size);
        line(out, matrix, eye, center.subtract(up), center.add(up), size * .12, tint(color, 228 * alpha));
        line(out, matrix, eye, center.subtract(side), center.add(side), size * .085, tint(color, 208 * alpha));
    }

    static void line(VertexConsumer out, Matrix4f matrix, Vec3 eye, Vec3 start, Vec3 end, double width, int color) {
        if (width < .001 || start.distanceToSqr(end) < .00001) return;
        Vec3 side = end.subtract(start).cross(eye.subtract(start)).normalize().scale(width);
        quad(out, matrix, start.subtract(side), start.add(side), end.add(side), end.subtract(side), color);
    }

    static void quad(VertexConsumer out, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        vertex(out, matrix, a, color);
        vertex(out, matrix, b, color);
        vertex(out, matrix, c, color);
        vertex(out, matrix, d, color);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 p, int color) {
        out.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(color);
    }

    static int tint(int rgb, double alpha) { return rgb | ((int) Math.clamp(alpha, 0, 255) << 24); }
}
