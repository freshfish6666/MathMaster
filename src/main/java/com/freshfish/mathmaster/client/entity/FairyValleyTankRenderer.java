package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyValleyTank;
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

public final class FairyValleyTankRenderer extends EntityRenderer<FairyValleyTank> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final ResourceLocation MESH = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "models/entity/fairy_valley_tank.mesh");
    private static final int[] FAIRY_PAINT = {0xFFDBACC5, 0xFF68687D, 0xFFFCE4B7};
    private static final int[] DARK_PAINT = {0xFFFFFFFF, 0xFFFFFFFF, 0xFFE8DBE2};
    private static final RenderType TENTACLES = RenderType.entityCutoutNoCull(WHITE);
    private static final float MILLIMETRES_TO_BLOCKS = .00085F;
    private final Part[] parts;

    public FairyValleyTankRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 1.2F;
        try (var input = new DataInputStream(new BufferedInputStream(context.getResourceManager().open(MESH)))) {
            if (input.readInt() != 0x46544B31) throw new IOException("Invalid FTK1 model");
            parts = new Part[input.readUnsignedShort()];
            for (int i = 0; i < parts.length; i++) {
                int group = input.readUnsignedByte(), paint = input.readUnsignedByte();
                int vertices = input.readUnsignedShort(), indicesCount = input.readUnsignedShort();
                if (group > 2 || paint >= FAIRY_PAINT.length || indicesCount % 3 != 0) {
                    throw new IOException("Invalid FTK1 part");
                }
                var vertexData = new float[vertices * 6];
                for (int vertex = 0; vertex < vertexData.length; vertex += 6) {
                    for (int axis = 0; axis < 3; axis++) vertexData[vertex + axis] = input.readShort() * MILLIMETRES_TO_BLOCKS;
                    for (int axis = 3; axis < 6; axis++) vertexData[vertex + axis] = input.readByte() / 127F;
                }
                var indices = new int[indicesCount];
                for (int index = 0; index < indices.length; index++) {
                    indices[index] = input.readUnsignedShort() * 6;
                    if (indices[index] >= vertexData.length) throw new IOException("Invalid FTK1 index");
                }
                parts[i] = new Part(group, paint, vertexData, indices, FairyTankDarkTexture.project(group, paint, vertexData, indices));
            }
            if (input.read() != -1) throw new IOException("Trailing FTK1 data");
        } catch (IOException failure) {
            throw new IllegalStateException("Could not load " + MESH, failure);
        }
    }

    @Override public ResourceLocation getTextureLocation(FairyValleyTank entity) {
        return entity.darkLook() ? FairyTankDarkTexture.SKIN : WHITE;
    }

    @Override public void render(FairyValleyTank entity, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float bodyYaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        boolean dark = entity.darkLook();
        float pulse = Mth.sin((entity.tickCount + partialTick) * .28F);
        float motion = Math.min(1F, (float) Math.hypot(entity.getX() - entity.xOld, entity.getZ() - entity.zOld) * 27F);
        float squash = dark ? 0 : pulse * (.016F + .039F * motion);
        var surface = RenderType.entityCutoutNoCull(getTextureLocation(entity));
        int overlay = OverlayTexture.pack(0, OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0));
        pose.pushPose();
        if (entity.hatching()) pose.translate(Mth.sin((entity.deathTime + partialTick) * 2.2F) * .048F, 0, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        pose.scale(1F - squash * .3F, 1F + squash, 1F - squash * .3F);
        float age = entity.tickCount + partialTick;
        renderGroup(0, dark, pose.last(), buffers.getBuffer(surface), light, overlay);
        if (dark) FairyTankTentacles.renderHull(pose.last(), buffers.getBuffer(TENTACLES), age, light, overlay);
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.wrapDegrees(entity.visualTurret(partialTick) - bodyYaw)));
        renderGroup(1, dark, pose.last(), buffers.getBuffer(surface), light, overlay);
        if (dark) FairyTankTentacles.renderTurret(pose.last(), buffers.getBuffer(TENTACLES), age, light, overlay);
        pose.translate(0, FairyValleyTank.BORE_Y, FairyValleyTank.BARREL_PIVOT);
        pose.mulPose(Axis.XP.rotationDegrees(entity.visualPitch(partialTick)));
        pose.translate(0, -FairyValleyTank.BORE_Y, -FairyValleyTank.BARREL_PIVOT - entity.visualRecoil(partialTick));
        renderGroup(2, dark, pose.last(), buffers.getBuffer(surface), light, overlay);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    private void renderGroup(int group, boolean dark, PoseStack.Pose pose, VertexConsumer out, int light, int overlay) {
        for (var part : parts) {
            if (part.group != group) continue;
            var indices = part.indices;
            int color = (dark ? DARK_PAINT : FAIRY_PAINT)[part.paint];
            for (int i = 0; i < indices.length; i += 3) {
                vertex(part, i, dark, color, pose, out, light, overlay);
                vertex(part, i + 1, dark, color, pose, out, light, overlay);
                vertex(part, i + 2, dark, color, pose, out, light, overlay);
                // The entity buffer uses quads; the repeated corner leaves one triangle.
                vertex(part, i + 2, dark, color, pose, out, light, overlay);
            }
        }
    }

    private static void vertex(Part part, int corner, boolean dark, int color, PoseStack.Pose pose, VertexConsumer out,
                               int light, int overlay) {
        int i = part.indices[corner];
        float[] v = part.vertices;
        float u = dark ? part.darkUv[corner * 2] : .5F;
        float w = dark ? part.darkUv[corner * 2 + 1] : .5F;
        out.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(color).setUv(u, w)
                .setOverlay(overlay).setLight(light).setNormal(pose, v[i + 3], v[i + 4], v[i + 5]);
    }

    private record Part(int group, int paint, float[] vertices, int[] indices, float[] darkUv) {}
}
