package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairySpiderTank;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

public final class FairySpiderTankRenderer extends EntityRenderer<FairySpiderTank> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
            "models/entity/fairy_spider_tank.mesh");
    private static final float SCALE = .00065F;
    private static final int GROUPS = 15, FRAME_COUNT = 49;
    private static final int[] FAIRY = {0xFFC89BBE, 0xFF77718A, 0xFF504958, 0xFFECD2A9};
    private static final int[] DARK = {0xFF4C6257, 0xFF543747, 0xFF2D2932, 0xFF9A5059};
    private final Part[] parts;
    private final JointPose[][] walk = new JointPose[FRAME_COUNT][GROUPS];

    public FairySpiderTankRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .65F;
        try (var in = new DataInputStream(new BufferedInputStream(context.getResourceManager().open(MODEL)))) {
            if (in.readInt() != 0x46535431) throw new IOException("Invalid spider tank mesh header");
            parts = new Part[in.readUnsignedShort()];
            if (in.readUnsignedShort() != FRAME_COUNT) throw new IOException("Invalid spider tank walk sample count");
            for (int i = 0; i < parts.length; i++) {
                int group = in.readUnsignedByte(), paint = in.readUnsignedByte(), triangles = in.readUnsignedShort();
                if (group >= GROUPS || paint >= FAIRY.length) throw new IOException("Invalid spider tank part");
                var vertices = new float[triangles * 18];
                for (int offset = 0; offset < vertices.length; offset += 6) {
                    for (int axis = 0; axis < 3; axis++) vertices[offset + axis] = in.readShort() * SCALE;
                    for (int axis = 3; axis < 6; axis++) vertices[offset + axis] = in.readByte() / 127F;
                }
                parts[i] = new Part(group, paint, vertices);
            }
            for (var frame : walk) {
                for (int i = 0; i < GROUPS; i++) {
                    if (i == 1 || i == 2) continue;
                    frame[i] = new JointPose(in.readFloat(), in.readFloat(), in.readFloat(),
                            new Quaternionf(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat()));
                }
            }
            if (in.read() != -1) throw new IOException("Trailing spider tank mesh data");
        } catch (IOException error) {
            throw new IllegalStateException("Could not load " + MODEL, error);
        }
    }

    @Override public ResourceLocation getTextureLocation(FairySpiderTank tank) { return WHITE; }

    @Override public void render(FairySpiderTank tank, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float bodyYaw = Mth.rotLerp(partialTick, tank.yBodyRotO, tank.yBodyRot);
        float stride = (tank.walkAnimation.position(partialTick) * 3F) % (FRAME_COUNT - 1);
        if (stride < 0) stride += FRAME_COUNT - 1;
        float weight = Mth.clamp(tank.walkAnimation.speed(partialTick) * 3F, 0, 1);
        if (tank.pouncing()) {
            stride = 8F;
            weight = .75F;
        }
        var sink = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        int[] paints = tank.darkLook() ? DARK : FAIRY;
        int overlay = OverlayTexture.pack(0, OverlayTexture.v(tank.hurtTime > 0 || tank.deathTime > 0));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        applyWalk(pose, 0, stride, weight);
        drawGroup(0, pose.last(), sink, paints, light, overlay);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.wrapDegrees(tank.visualTurretYaw(partialTick) - bodyYaw)));
        drawGroup(1, pose.last(), sink, paints, light, overlay);
        drawGroup(2, pose.last(), sink, paints, light, overlay);
        pose.popPose();
        for (int group = 3; group < GROUPS; group++) {
            pose.pushPose();
            applyWalk(pose, group, stride, weight);
            drawGroup(group, pose.last(), sink, paints, light, overlay);
            pose.popPose();
        }
        pose.popPose();
        super.render(tank, yaw, partialTick, pose, buffers, light);
    }

    private void applyWalk(PoseStack pose, int group, float stride, float weight) {
        if (weight <= 0) return;
        int current = Mth.floor(stride);
        float delta = stride - current;
        JointPose a = walk[current][group], b = walk[current + 1][group];
        pose.translate(Mth.lerp(delta, a.x, b.x) * weight, Mth.lerp(delta, a.y, b.y) * weight,
                Mth.lerp(delta, a.z, b.z) * weight);
        var poseRotation = new Quaternionf(a.rotation).slerp(b.rotation, delta);
        pose.mulPose(new Quaternionf().slerp(poseRotation, weight));
    }

    private void drawGroup(int group, PoseStack.Pose pose, VertexConsumer out, int[] paints, int light, int overlay) {
        for (var part : parts) {
            if (part.group != group) continue;
            float[] vertices = part.vertices;
            for (int i = 0; i < vertices.length; i += 18) {
                vertex(pose, out, vertices, i, paints[part.paint], light, overlay);
                vertex(pose, out, vertices, i + 6, paints[part.paint], light, overlay);
                vertex(pose, out, vertices, i + 12, paints[part.paint], light, overlay);
                vertex(pose, out, vertices, i + 12, paints[part.paint], light, overlay);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float[] v, int i, int color, int light, int overlay) {
        out.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(color).setUv(.5F, .5F)
                .setOverlay(overlay).setLight(light).setNormal(pose, v[i + 3], v[i + 4], v[i + 5]);
    }

    private record Part(int group, int paint, float[] vertices) {}
    private record JointPose(float x, float y, float z, Quaternionf rotation) {}
}
