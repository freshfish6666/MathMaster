package com.freshfish.mathmaster.client.entity;

import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.line;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.quad;
import static com.freshfish.mathmaster.client.entity.FourTridentRenderer.tint;
import static com.freshfish.mathmaster.entity.FourTrident.ease;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourSummon;
import com.freshfish.mathmaster.entity.FourSwap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class FourEchoRenderer {
    private static final int WHITE = 0xF2F6FF, BLUE = 0x84D8FF, VIOLET = 0xA272FF, GOLD = 0xFFDBA4;

    static void render(FourEntity boss, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers) {
        if (!boss.isArmedForm() || boss.isInvisible()) return;
        float cast = boss.summonFrame() - 1 + partial;
        float summon = boss.summonVisualAge(partial);
        float swap = boss.swapVisualAge(partial);
        boolean ring = summon >= 0 && summon < FourSummon.ARMED_VISUAL_TICKS;
        boolean exchange = swap >= 0 && swap < FourSwap.BURST_TICKS;
        if (cast < 0 && !ring && !exchange) return;
        Vec3 feet = boss.getPosition(partial);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 eye = camera.subtract(feet);
        var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
        var matrix = pose.last().pose();
        if (cast >= 0 && eye.lengthSqr() < FourFxRenderer.EFFECT_RANGE_SQ) {
            float yaw = Mth.rotLerp(partial, boss.yBodyRotO, boss.yBodyRot);
            Vec3 tip = model.tridentTip().yRot(-yaw * Mth.DEG_TO_RAD);
            float glow = ease(cast, 2, FourSummon.ARMED_RAISE + 4)
                    * (1 - ease(cast, FourSummon.ARMED_CALL, FourSummon.ARMED_END));
            double turn = cast * .25;
            for (int strand = 0; strand < 3; strand++) {
                int color = strand == 0 ? VIOLET : strand == 1 ? BLUE : GOLD;
                for (int i = 0; i < 12; i++) {
                    Vec3 a = wisp(tip, turn + strand * 2.094, i / 12D, glow);
                    Vec3 b = wisp(tip, turn + strand * 2.094, (i + 1) / 12D, glow);
                    line(out, matrix, eye, a, b, .036 * glow, tint(color, (85 + 11 * i) * glow));
                }
            }
        }
        if (ring) for (Vec3 site : boss.summonVisualSites()) {
            if (site.distanceToSqr(camera) <= FourFxRenderer.EFFECT_RANGE_SQ)
                portal(out, matrix, eye, site.subtract(feet), summon / FourSummon.ARMED_VISUAL_TICKS, false, true);
        }
        if (exchange) for (Vec3 site : boss.swapVisualSites()) {
            if (site.distanceToSqr(camera) > FourFxRenderer.EFFECT_RANGE_SQ) continue;
            boolean burst = boss.swapVisualExchanged();
            float progress = swap / (burst ? FourSwap.BURST_TICKS : FourSwap.WINDUP);
            portal(out, matrix, eye, site.subtract(feet), Math.min(1, progress), true, burst);
        }
    }

    private static Vec3 wisp(Vec3 tip, double turn, double t, float glow) {
        return tip.add(radial(turn - 3.8 * t, (.85 - .68 * t) * glow)).add(0, -.75 + .96 * t, 0);
    }

    private static void portal(VertexConsumer out, Matrix4f matrix, Vec3 eye, Vec3 site, float t,
                               boolean swap, boolean burst) {
        float alpha = burst ? (1 - t) * (1 - .25F * t) : .35F + .65F * t;
        double radius = burst ? .48 + 1.07 * t : 1.05 - .50 * t;
        Vec3 floor = site.add(0, .035, 0);
        ring(out, matrix, eye, floor, radius, t * 1.8, alpha, VIOLET, false);
        ring(out, matrix, eye, floor.add(0, .023, 0), radius * .78, -t * 1.4, alpha, BLUE, true);
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4 + t * 2.2;
            Vec3 root = floor.add(radial(angle, radius * .92));
            Vec3 elbow = root.add(radial(angle + 1.3, .14 + .09 * (i % 3))).add(0, .40 + t, 0);
            Vec3 apex = floor.add(radial(angle + .65, radius * .48))
                    .add(0, (swap ? 1.9 : 1.38) + .45 * (i % 3) + .46 * t, 0);
            line(out, matrix, eye, root, elbow, .024 * alpha, tint(i % 2 == 0 ? GOLD : BLUE, 190 * alpha));
            line(out, matrix, eye, elbow, apex, .018 * alpha, tint(WHITE, 215 * alpha));
            quad(out, matrix, root, elbow, apex, root.add(radial(angle + 1, .15)), tint(VIOLET, 64 * alpha));
        }
    }

    private static void ring(VertexConsumer out, Matrix4f matrix, Vec3 eye, Vec3 center, double radius,
                             double spin, float alpha, int color, boolean broken) {
        for (int i = 0; i < 20; i++) {
            if (broken && i % 5 == 4) continue;
            double a = i * Math.PI / 10 + spin, b = (i + 1) * Math.PI / 10 + spin;
            Vec3 start = center.add(radial(a, radius)), end = center.add(radial(b, radius));
            quad(out, matrix, start, center.add(radial(a, radius - .12)), center.add(radial(b, radius - .12)),
                    end, tint(color, 133 * alpha));
            line(out, matrix, eye, start, end, .017, tint(i % 5 == 0 ? GOLD : WHITE, 220 * alpha));
        }
    }

    private static Vec3 radial(double angle, double radius) {
        return new Vec3(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }
}
