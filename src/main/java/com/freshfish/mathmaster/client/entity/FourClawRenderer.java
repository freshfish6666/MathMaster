package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FourClaw;
import com.freshfish.mathmaster.entity.FourEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class FourClawRenderer {
    private static final int VIOLET = 0xA279FF, WHITE = 0xF1E4FF;

    private FourClawRenderer() {}

    static void render(FourEntity boss, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers) {
        int stage = boss.clawStage();
        if (stage == 0 || stage == FourClaw.RECOVERY_STAGE || boss.isArmedForm() || boss.isInvisible()) return;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 position = boss.getPosition(partial);
        Vec3 eye = camera.getPosition().subtract(position);
        if (eye.lengthSqr() > 36 * 36) return;
        float age = boss.clawAge() + partial;
        int seed = boss.tickCount / 2;
        float bodyYaw = Mth.rotLerp(partial, boss.yBodyRotO, boss.yBodyRot);
        Vec3 palm = (boss.clawRight() ? model.rightPalm() : model.leftPalm()).yRot(-bodyYaw * Mth.DEG_TO_RAD);
        var out = buffers.getBuffer(FourStormRenderType.BOLT);
        var matrix = pose.last().pose();
        if (stage == FourClaw.HOLD_STAGE) {
            if (!(boss.level().getEntity(boss.clawTarget()) instanceof Player victim)) return;
            Vec3 feet = victim.getPosition(partial).subtract(position);
            Vec3 torso = feet.add(0, victim.getBbHeight() * .62, 0);
            arc(out, matrix, palm, torso, eye, seed, .22, .09, 1F);
            arc(out, matrix, palm, torso.add(0, -.28, 0), eye, seed + 31, .30, .035, .8F);
            for (int i = 0; i < 3; i++) {
                double a = age * .24 + i * 2.1;
                double radius = victim.getBbWidth() * .72;
                Vec3 from = feet.add(radius * Math.cos(a), victim.getBbHeight() * .2, radius * Math.sin(a));
                Vec3 bend = feet.add(radius * Math.cos(a + 1.6), victim.getBbHeight() * .61, radius * Math.sin(a + 1.6));
                Vec3 to = feet.add(radius * Math.cos(a + 3.5), victim.getBbHeight() * .95, radius * Math.sin(a + 3.5));
                arc(out, matrix, from, bend, eye, seed + i * 5, .12, .037, .9F);
                arc(out, matrix, bend, to, eye, seed + i * 7 + 1, .12, .037, .9F);
            }
            return;
        }
        float progress = stage == FourClaw.SWEEP_STAGE ? age / FourClaw.SWEEP : 0;
        float grow = stage == FourClaw.SWEEP_STAGE ? 1 : FourClaw.lift((age - 5) / 22F);
        if (grow <= 0) return;
        float heading = FourClaw.sweepYaw(boss.clawYaw(), boss.clawRight(), progress);
        Vec3 forward = Vec3.directionFromRotation(FourClaw.sweepPitch(progress), heading);
        Vec3 side = new Vec3(forward.z, 0, -forward.x).normalize();
        Vec3 up = forward.cross(side).normalize();
        double span = Math.clamp(FourClaw.REACH - palm.dot(forward), 2.45, 3.60) * grow;
        Vec3[] knuckles = new Vec3[3];
        for (int digit = -1; digit <= 1; digit++) {
            Vec3 knuckle = palm.add(forward.scale(span * .25)).add(side.scale(digit * .56 * grow))
                    .add(up.scale(.18 * grow));
            knuckles[digit + 1] = knuckle;
            Vec3 curve = palm.add(forward.scale(span * (digit == 0 ? .72 : .65)))
                    .add(side.scale(digit * 1.03 * grow)).add(up.scale(.65 * grow));
            Vec3 tip = palm.add(forward.scale(span * (digit == 0 ? 1 : .88)))
                    .add(side.scale(digit * .91 * grow)).subtract(up.scale(.39 * grow));
            if (segment(boss, out, matrix, position, palm, knuckle, eye, seed + digit * 11, .14, grow)
                    && segment(boss, out, matrix, position, knuckle, curve, eye, seed + digit * 11 + 1, .12, grow)) {
                segment(boss, out, matrix, position, curve, tip, eye, seed + digit * 11 + 2, .10, grow);
            }
        }
        segment(boss, out, matrix, position, knuckles[0], knuckles[1], eye, seed + 27, .09, grow * .65F);
        segment(boss, out, matrix, position, knuckles[1], knuckles[2], eye, seed + 29, .09, grow * .65F);
    }

    private static boolean segment(FourEntity boss, VertexConsumer out, Matrix4f matrix, Vec3 position,
                                   Vec3 from, Vec3 to, Vec3 eye, int seed, double width, float opacity) {
        var hit = boss.level().clip(new ClipContext(from.add(position), to.add(position),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
        boolean clear = hit.getType() == HitResult.Type.MISS;
        Vec3 end = clear ? to : hit.getLocation().subtract(position);
        arc(out, matrix, from, end, eye, seed, width * .7, width, opacity);
        return clear;
    }

    private static void arc(VertexConsumer out, Matrix4f matrix, Vec3 from, Vec3 to, Vec3 eye,
                            int seed, double offset, double width, float opacity) {
        if (from.distanceToSqr(to) > .001) {
            FourStormBoltRenderer.zigzag(out, matrix, from, to, eye, seed, offset, width, opacity, VIOLET, WHITE);
        }
    }
}
