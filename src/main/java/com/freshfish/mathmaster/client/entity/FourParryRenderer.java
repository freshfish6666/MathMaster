package com.freshfish.mathmaster.client.entity;

import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.line;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.quad;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.tint;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourMotion;
import com.freshfish.mathmaster.entity.FourParry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class FourParryRenderer {
    private static final int SILVER = 0xF1FCFF, ICE = 0x78CDFF, VIOLET = 0xAD72FF;
    static final int RANGE = 36;
    private static final Vec3 FINISHER_TIP, FINISHER_AXIS;

    static {
        // Sample the fully extended pose so the wave continues forward as the weapon retracts.
        var rig = new FourRig();
        rig.poseArmed(new FourMotion.Pose(0, 0, 0, 0, 0, 0, 0), 0, 0, 0, 0);
        rig.poseParry(FourParry.LINK, 0);
        var tip = rig.tridentTip();
        FINISHER_TIP = new Vec3(tip.x, 1.501F - tip.y, -tip.z);
        var grip = rig.tridentGrip();
        FINISHER_AXIS = FINISHER_TIP.subtract(new Vec3(grip.x, 1.501F - grip.y, -grip.z)).normalize();
    }

    static void render(FourEntity boss, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers) {
        int stage = boss.parryStage();
        if (stage == 0 || boss.isInvisible()) return;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(boss.getPosition(partial));
        if (eye.lengthSqr() > RANGE * RANGE) return;
        float frame = boss.parryFrame() + partial;
        float yaw = -Mth.rotLerp(partial, boss.yBodyRotO, boss.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 grip = model.tridentGrip().yRot(yaw), tip = model.tridentTip().yRot(yaw);
        Vec3 shaft = tip.subtract(grip).normalize();
        var matrix = pose.last().pose();
        var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
        if (stage == FourParry.GUARD && frame >= FourParry.READY && frame < FourParry.CLOSE) {
            float pulse = .48F + .19F * Mth.sin(frame * .38F);
            line(out, matrix, eye, grip.lerp(tip, .34), tip, .018, tint(ICE, 175 * pulse));
        } else if (stage == FourParry.COUNTER && frame < 5) {
            float t = frame / 5;
            Vec3 center = grip.lerp(tip, .4);
            Vec3 forward = Vec3.directionFromRotation(0, boss.getYRot());
            for (int i = 0; i < 10; i++) {
                double angle = i * 2.4;
                Vec3 ray = shaft.scale(Math.cos(angle)).add(0, Math.sin(angle), 0)
                        .add(forward.scale(.16 + .21 * (i % 3))).normalize();
                line(out, matrix, eye, center.add(ray.scale(t * .78)), center.add(ray.scale(.2 + t * 1.05)),
                        .022 * (1 - t), tint(i % 3 == 0 ? ICE : SILVER, 242 * (1 - t)));
            }
        } else if (stage == FourParry.COUNTER) {
            float time = frame - (frame >= FourParry.SECOND ? FourParry.SECOND : FourParry.FIRST);
            if (time < 0 || time >= 4) return;
            float fade = 1 - time / 4;
            line(out, matrix, eye, tip.subtract(shaft.scale(.47)), tip.add(shaft.scale(.48 + time * .28)),
                    .038 * fade, tint(ICE, 213 * fade));
            line(out, matrix, eye, tip, tip.add(shaft.scale(.35 + time * .18)), .019 * fade, tint(SILVER, 250 * fade));
        } else if (stage == FourParry.LINK) {
            float t = frame / FourParry.LINK_TICKS, fade = 1 - t;
            Vec3 axis = FINISHER_AXIS.yRot(yaw);
            Vec3 right = axis.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(axis);
            Vec3 center = FINISHER_TIP.yRot(yaw).add(axis.scale(.08 + 2.65 * t));
            double radius = .24 + 1.16 * t;
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12, b = (i + 1) * Math.PI / 12;
                Vec3 edgeA = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                Vec3 edgeB = right.scale(Math.cos(b)).add(up.scale(Math.sin(b)));
                Vec3 outerA = center.add(edgeA.scale(radius)), outerB = center.add(edgeB.scale(radius));
                Vec3 back = center.subtract(axis.scale(.38 * fade));
                quad(out, matrix, outerA, back.add(edgeA.scale(radius * .77)), back.add(edgeB.scale(radius * .77)),
                        outerB, tint(VIOLET, 143 * fade));
                line(out, matrix, eye, outerA, outerB, .035 * fade, tint(SILVER, 248 * fade));
            }
            Vec3 start = center.subtract(axis.scale(1.5)), end = center.add(axis.scale(.85 + t));
            Vec3 streak = right.add(up).normalize().scale(.18 * fade);
            quad(out, matrix, start, center.add(streak), end, center.subtract(streak), tint(VIOLET, 170 * fade));
            line(out, matrix, eye, start, end, .038 * fade, tint(SILVER, 246 * fade));
        }
    }
}
