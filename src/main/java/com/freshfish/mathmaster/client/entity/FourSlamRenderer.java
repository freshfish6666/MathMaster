package com.freshfish.mathmaster.client.entity;

import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.line;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.quad;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.tint;
import static com.freshfish.mathmaster.entity.FourTrident.ease;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourSlam;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class FourSlamRenderer {
    private static final int WHITE = 0xF2FAFF, ICE = 0x82D9FF, VIOLET = 0x9866FF, GOLD = 0xFFE6A9;
    static final double RANGE_SQ = 40 * 40;

    static void render(FourEntity boss, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers) {
        int stage = boss.slamStage();
        if (stage == 0 || boss.isInvisible()) return;
        Vec3 feet = boss.getPosition(partial);
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(feet);
        if (eye.lengthSqr() > RANGE_SQ) return;
        float frame = boss.slamFrame() + partial;
        boolean quick = boss.slamQuick();
        float yaw = Mth.rotLerp(partial, boss.yBodyRotO, boss.yBodyRot);
        Vec3 tip = model.tridentTip().yRot(-yaw * Mth.DEG_TO_RAD);
        var matrix = pose.last().pose();
        var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
        if (stage == FourSlam.SWEEP) {
            float draw = ease(frame, 2, FourSlam.STRIKE);
            line(out, matrix, eye, tip.add(0, -.42, 0), tip, .036 * draw, tint(WHITE, 222 * draw));
            if (frame >= FourSlam.STRIKE - 1) upwardArc(out, matrix, eye, yaw, tip, frame);
        }
        if (stage == FourSlam.RISE || stage == FourSlam.AIM || stage == FourSlam.DIVE) {
            Vec3 grip = model.tridentGrip().yRot(-yaw * Mth.DEG_TO_RAD);
            float charge = stage == FourSlam.RISE ? .48F * frame / FourSlam.riseTicks(quick)
                    : stage == FourSlam.AIM ? .48F + .52F * ease(frame, 0, FourSlam.aimTicks(quick)) : 1;
            line(out, matrix, eye, grip, tip, .082 * charge, tint(VIOLET, 190 * charge));
            line(out, matrix, eye, grip.lerp(tip, .30), tip, .029 * charge, tint(WHITE, 247 * charge));
            for (int i = 0; i < 5; i++) {
                double angle = i * 1.2566 + frame * .42;
                Vec3 point = tip.add(radial(angle, .21 + .28 * charge)).add(0, .18 + .22 * Math.sin(angle), 0);
                line(out, matrix, eye, point, point.lerp(tip, .73), .026 * charge, tint(i % 2 == 0 ? ICE : GOLD, 195 * charge));
            }
        }
        Vec3 site = boss.slamSite();
        if (site != null) {
            Vec3 ground = site.subtract(feet).add(0, .045, 0);
            if (stage == FourSlam.IMPACT) impact(out, matrix, eye, ground, frame);
            if (stage == FourSlam.AIM || stage == FourSlam.DIVE) {
                float progress = stage == FourSlam.DIVE ? 1 : ease(frame, FourSlam.lockTick(quick) - 1, FourSlam.aimTicks(quick));
                ring(out, matrix, eye, ground, FourSlam.SHOCK_RADIUS, .035, (.55F + .45F * progress), VIOLET);
                ring(out, matrix, eye, ground.add(0, .025, 0), .32 + 1.05 * progress, .025, .75F, ICE);
            }
        }
    }

    private static void upwardArc(VertexConsumer out, Matrix4f matrix, Vec3 eye, float yaw, Vec3 tip, float frame) {
        float progress = ease(frame, FourSlam.STRIKE - 2, FourSlam.STRIKE + 1);
        float fade = 1 - .69F * ease(frame, FourSlam.STRIKE + 1, FourSlam.BRANCH);
        float flash = Math.max(0, 1 - Math.abs(frame - FourSlam.STRIKE) * .58F);
        Vec3 a = risingEdge(yaw, 0);
        for (int i = 1; i <= 18; i++) {
            float t = progress * i / 18;
            Vec3 b = risingEdge(yaw, t);
            double width = .24 + (.34 + .25 * flash) * Math.sin(Math.PI * t);
            Vec3 inner = new Vec3(0, -.74 * width, 0);
            float alpha = fade * (.42F + .58F * i / 18);
            quad(out, matrix, a.add(inner), b.add(inner), b, a, tint(ICE, 164 * alpha));
            line(out, matrix, eye, a, b, (.056 + .041 * flash) * alpha, tint(WHITE, 245 * alpha));
            if (i % 3 == 0) line(out, matrix, eye, b, b.add(0, .13 + t * .33, -.13), .021, tint(GOLD, 157 * alpha));
            a = b;
        }
        for (int i = 0; i < 7; i++) {
            double angle = i * 2.4;
            Vec3 ray = radial(angle, .28 + .12 * (i % 3)).add(0, .32 + .13 * (i % 4), 0);
            line(out, matrix, eye, tip.add(ray.scale(.27)), tip.add(ray), .038 * flash,
                    tint(i % 3 == 0 ? GOLD : WHITE, 234 * flash));
        }
    }

    private static Vec3 risingEdge(float yaw, float progress) {
        double reach = FourSlam.SWEEP_RADIUS * (.66 + .34 * Math.sin(Math.PI * progress));
        float angle = (float) (yaw + Mth.lerp(progress, -FourSlam.SWEEP_HALF_ANGLE, FourSlam.SWEEP_HALF_ANGLE));
        return Vec3.directionFromRotation(0, angle).scale(reach).add(0, .74 + 1.92 * progress, 0);
    }

    private static void impact(VertexConsumer out, Matrix4f matrix, Vec3 eye, Vec3 floor, float frame) {
        float t = Math.clamp(frame / FourSlam.IMPACT_TICKS, 0, 1);
        float fade = 1 - t;
        double spread = .34 + (FourSlam.SHOCK_RADIUS - .34) * ease(frame, 0, 10);
        ring(out, matrix, eye, floor, spread, .061, fade, VIOLET);
        ring(out, matrix, eye, floor.add(0, .034, 0), spread * .89, .026, fade, ICE);
        float flash = 1 - ease(frame, 1, 5);
        line(out, matrix, eye, floor, floor.add(0, 2.65, 0), .30 * flash, tint(WHITE, 240 * flash));
        line(out, matrix, eye, floor, floor.add(0, 3.5, 0), .10 * flash, tint(ICE, 240 * flash));
        for (int i = 0; i < 12; i++) {
            double angle = i * (Math.PI / 6) + .21 * Math.sin(i * 3);
            Vec3 a = floor.add(radial(angle, .16));
            Vec3 b = floor.add(radial(angle + .12, spread * .49)).add(0, .04, 0);
            Vec3 c = floor.add(radial(angle - .11, spread * (.88 + .08 * (i % 2))));
            line(out, matrix, eye, a, b, .036 * fade, tint(VIOLET, 213 * fade));
            line(out, matrix, eye, b, c, .024 * fade, tint(ICE, 238 * fade));
            Vec3 shard = b.lerp(c, .23).add(0, (.28 + .13 * (i % 4)) * Math.sin(Math.PI * t), 0);
            line(out, matrix, eye, shard, shard.add(radial(angle, .26)).add(0, .13, 0), .025 * fade,
                    tint(i % 3 == 0 ? GOLD : WHITE, 221 * fade));
        }
    }

    private static void ring(VertexConsumer out, Matrix4f matrix, Vec3 eye, Vec3 center, double radius,
                             double width, float fade, int color) {
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI / 14, b = (i + 1) * Math.PI / 14;
            Vec3 edgeA = center.add(radial(a, radius)), edgeB = center.add(radial(b, radius));
            quad(out, matrix, edgeA, center.add(radial(a, radius - width * 2)),
                    center.add(radial(b, radius - width * 2)), edgeB, tint(color, 166 * fade));
            line(out, matrix, eye, edgeA, edgeB, width * .39, tint(WHITE, 189 * fade));
        }
    }

    private static Vec3 radial(double angle, double radius) {
        return new Vec3(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }
}
