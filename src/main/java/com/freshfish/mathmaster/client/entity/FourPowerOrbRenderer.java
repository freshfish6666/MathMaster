package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourPowerOrb;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class FourPowerOrbRenderer extends EntityRenderer<FourPowerOrb> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/entity/four_power_orb.png");
    private static final RenderType GLOW = RenderType.entityTranslucentEmissive(TEXTURE, false);
    private static final float RADIUS = FourPowerOrb.DIAMETER / 2;

    public FourPowerOrbRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public void render(FourPowerOrb orb, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffer, int light) {
        pose.pushPose();
        try {
            pose.translate(0, RADIUS, 0);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            int alpha = Math.round(240 + 15 * Mth.sin((orb.tickCount + partialTick) * .16F));
            plane(buffer.getBuffer(GLOW), pose.last(), RADIUS, alpha);
        } finally {
            pose.popPose();
        }
        super.render(orb, yaw, partialTick, pose, buffer, light);
    }

    static void plane(VertexConsumer vertices, PoseStack.Pose matrix, float radius, int alpha) {
        vertex(vertices, matrix, -radius, -radius, 0, 1, alpha);
        vertex(vertices, matrix, radius, -radius, 1, 1, alpha);
        vertex(vertices, matrix, radius, radius, 1, 0, alpha);
        vertex(vertices, matrix, -radius, radius, 0, 0, alpha);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float u, float v, int alpha) {
        consumer.addVertex(pose.pose(), x, y, 0).setColor(255, 255, 255, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
    }

    @Override public ResourceLocation getTextureLocation(FourPowerOrb orb) { return TEXTURE; }
}
