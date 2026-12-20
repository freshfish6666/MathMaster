package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.CourtShow;
import com.freshfish.mathmaster.dimension.MirrorClock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Silver threads tighten from the wrists, shoulders and finally knees toward the visible moon. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class MirrorThreads {
    private static final Vec3[] joints = new Vec3[6];
    private static boolean posed;

    private MirrorThreads() {}

    @SubscribeEvent
    public static void pose(RenderPlayerEvent.Post event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var camera = mc.gameRenderer.getMainCamera();
        if (player == null || event.getEntity() != player || !camera.isDetached()
                || ZenithSky.mirrorAge(event.getPartialTick()) < 40) return;
        var buffers = event.getMultiBufferSource();
        if (buffers != mc.renderBuffers().bufferSource() && buffers != mc.renderBuffers().outlineBufferSource()) return;

        // Read the final vanilla arm and leg rotations. Do not touch the model or the mirror pass.
        var model = event.getRenderer().getModel();
        var stack = new PoseStack();
        float partial = event.getPartialTick();
        stack.mulPose(event.getPoseStack().last().pose());
        float scale = player.getScale();
        stack.scale(scale, scale, scale);
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        float swim = player.getSwimAmount(partial);
        if (swim > 0) {
            stack.mulPose(Axis.XP.rotationDegrees(swim * (-90 - (player.isInWater() ? player.getXRot() : 0))));
            if (player.isVisuallySwimming()) stack.translate(0, -1, .3);
        }
        stack.scale(-.9375F, -.9375F, .9375F);
        stack.translate(0, -1.501F, 0);

        joints[0] = joint(stack, model.rightArm, 9);
        joints[1] = joint(stack, model.leftArm, 9);
        joints[2] = joint(stack, model.rightArm, 0);
        joints[3] = joint(stack, model.leftArm, 0);
        joints[4] = joint(stack, model.rightLeg, 6);
        joints[5] = joint(stack, model.leftLeg, 6);
        posed = true;
    }

    private static Vec3 joint(PoseStack stack, ModelPart part, float y) {
        stack.pushPose();
        part.translateAndRotate(stack);
        Vector3f point = stack.last().pose().transformPosition(0, y / 16, 0, new Vector3f());
        stack.popPose();
        return new Vec3(point);
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) posed = false;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var camera = event.getCamera();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double age = ZenithSky.mirrorAge(partial);
        if (age < 40 || mc.player == null || camera.getEntity() != mc.player) return;
        boolean third = camera.isDetached();
        if (third && !posed) return;
        if (!third) {
            Vec3 hand = new Vec3(camera.getLookVector()).scale(.46).subtract(new Vec3(camera.getUpVector()).scale(.26));
            Vec3 side = new Vec3(camera.getLeftVector()).scale(.34);
            joints[0] = hand.subtract(side);
            joints[1] = hand.add(side);
        }
        var buffers = mc.renderBuffers().bufferSource();
        var out = buffers.getBuffer(PrismBeamRenderType.SUNLIGHT);
        Matrix4f pose = event.getPoseStack().last().pose();
        float angle = ZenithSky.mirrorAngle(partial);
        Vec3 moon = new Vec3(Math.sin(angle), -Math.cos(angle), 0);
        for (int i = 0; i < (third ? joints.length : 2); ++i) {
            double growth = CourtShow.ease(0, 54, age - 40 - (i / 2) * 78);
            if (growth > 0) thread(out, pose, joints[i], moon, age, growth, i, third);
        }
        buffers.endBatch(PrismBeamRenderType.SUNLIGHT);
    }

    private static void thread(VertexConsumer out, Matrix4f pose, Vec3 start, Vec3 moon, double age,
                               double growth, int index, boolean third) {
        Vec3 side = start.cross(moon).normalize();
        double strain = MirrorClock.strain(age);
        double slack = (1 - strain) * (.055 + .016 * Math.sin(age * .09 + 2 * index));
        Vec3 point = start;
        Vec3 edge = side.scale(third ? .008 : .0011);
        int alpha = (int)((third ? 152 : 86) * growth * (.55 + .45 * strain));
        for (int k = 1; k <= 12; ++k) {
            double t = k / 12.0;
            double length = 36 * t * t * growth;
            Vec3 next = start.add(moon.scale(length)).add(0, -slack * Math.min(length, 2) * (1 - t), 0);
            Vec3 width = side.scale(Math.max(third ? .006 : .001, .0014 * next.length()));
            int end = (int)(alpha * (1 - CourtShow.ease(.28, 1, t)));
            vertex(out, pose, point.subtract(edge), alpha);
            vertex(out, pose, point.add(edge), alpha);
            vertex(out, pose, next.add(width), end);
            vertex(out, pose, next.subtract(width), end);
            point = next;
            edge = width;
            alpha = end;
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Vec3 p, int alpha) {
        out.addVertex(pose, (float)p.x, (float)p.y, (float)p.z).setColor(alpha << 24 | 0xBCDFFF);
    }
}
