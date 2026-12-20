package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyCanardJet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

public final class FairyCanardJetRenderer extends EntityRenderer<FairyCanardJet> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
            "models/entity/fairy_canard_jet.mesh");
    private static final int[] PAINT = {0xFFB1C6C3, 0xFF608F90, 0xFF57728E, 0xFF353D4A, 0xFF677681, 0xFFF9B473};
    private static final int FRAME_COUNT = 73;
    private static final float MILLIMETRES = .00072F;
    private final Part[] model;
    private final Pose[][] motion = new Pose[FRAME_COUNT][3];

    public FairyCanardJetRenderer(EntityRendererProvider.Context context) {
        super(context);
        try (var in = new DataInputStream(new BufferedInputStream(context.getResourceManager().open(MODEL)))) {
            if (in.readInt() != 0x46434A31) throw new IOException("Invalid canard jet mesh");
            model = new Part[in.readUnsignedShort()];
            if (in.readUnsignedShort() != FRAME_COUNT) throw new IOException("Invalid canard jet animation length");
            for (int i = 0; i < model.length; i++) {
                int group = in.readUnsignedByte(), material = in.readUnsignedByte(), tris = in.readUnsignedShort();
                if (group >= 3 || material >= PAINT.length) throw new IOException("Invalid jet part");
                var vertices = new float[tris * 18];
                for (int vertex = 0; vertex < vertices.length; vertex += 6) {
                    for (int axis = 0; axis < 3; axis++) vertices[vertex + axis] = in.readShort() * MILLIMETRES;
                    for (int axis = 3; axis < 6; axis++) vertices[vertex + axis] = in.readByte() / 127F;
                }
                model[i] = new Part(group, material, vertices);
            }
            for (var frame : motion) {
                for (int i = 0; i < frame.length; i++) {
                    frame[i] = new Pose(in.readFloat(), in.readFloat(), in.readFloat(),
                            new Quaternionf(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat()));
                }
            }
            if (in.read() != -1) throw new IOException("Trailing canard jet data");
        } catch (IOException error) {
            throw new IllegalStateException("Could not load " + MODEL, error);
        }
    }

    @Override public ResourceLocation getTextureLocation(FairyCanardJet jet) { return WHITE; }

    @Override public void render(FairyCanardJet jet, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float age = jet.tickCount + partialTick;
        float phase = (age * 1.2F) % (FRAME_COUNT - 1);
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * .085F) * 6F));
        animate(pose, 0, phase);
        draw(pose.last(), out, 0, light);
        for (int canard = 1; canard < 3; canard++) {
            pose.pushPose();
            animate(pose, canard, phase);
            draw(pose.last(), out, canard, light);
            pose.popPose();
        }
        pose.popPose();
        super.render(jet, yaw, partialTick, pose, buffers, light);
    }

    private void animate(PoseStack pose, int group, float phase) {
        int index = Mth.floor(phase);
        Pose a = motion[index][group], b = motion[index + 1][group];
        float t = phase - index;
        pose.translate(Mth.lerp(t, a.x, b.x), Mth.lerp(t, a.y, b.y), Mth.lerp(t, a.z, b.z));
        pose.mulPose(new Quaternionf(a.rotation).slerp(b.rotation, t));
    }

    private void draw(PoseStack.Pose pose, VertexConsumer out, int group, int light) {
        for (var part : model) {
            if (part.group != group) continue;
            final int packedLight = part.material == 5 ? LightTexture.FULL_BRIGHT : light;
            var data = part.vertices;
            for (int tri = 0; tri < data.length; tri += 18) {
                for (int corner = 0; corner < 4; corner++) {
                    int v = tri + Math.min(corner, 2) * 6;
                    out.addVertex(pose, data[v], data[v + 1], data[v + 2]).setColor(PAINT[part.material]).setUv(.5F, .5F)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight)
                            .setNormal(pose, data[v + 3], data[v + 4], data[v + 5]);
                }
            }
        }
    }

    private record Pose(float x, float y, float z, Quaternionf rotation) {}
    private record Part(int group, int material, float[] vertices) {}
}
