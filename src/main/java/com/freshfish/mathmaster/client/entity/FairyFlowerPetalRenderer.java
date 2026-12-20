package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FairyFlowerPetal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class FairyFlowerPetalRenderer extends EntityRenderer<FairyFlowerPetal> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public FairyFlowerPetalRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override public ResourceLocation getTextureLocation(FairyFlowerPetal petal) { return WHITE; }

    @Override public void render(FairyFlowerPetal petal, float yaw, float partialTick, PoseStack poses,
                                 MultiBufferSource buffers, int light) {
        var velocity = petal.getDeltaMovement();
        poses.pushPose();
        poses.mulPose(Axis.YP.rotation((float) Math.atan2(velocity.x, velocity.z)));
        poses.mulPose(Axis.XP.rotation((float) Math.atan2(-velocity.y, velocity.horizontalDistance())));
        var pose = poses.last();
        var blade = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        vertex(blade, pose, .08F, .005F, .32F, 0xFFFFDF9A);
        vertex(blade, pose, -.17F, .005F, -.06F, 0xFFE1A264);
        vertex(blade, pose, -.06F, .005F, -.41F, 0xFF9B443E);
        vertex(blade, pose, .015F, .005F, -.13F, 0xFFC97947);
        vertex(blade, pose, .08F, .01F, .32F, 0xFFFFD17C);
        vertex(blade, pose, .015F, .01F, -.13F, 0xFFC97947);
        vertex(blade, pose, -.06F, .01F, -.41F, 0xFF9B443E);
        vertex(blade, pose, .17F, .01F, -.15F, 0xFFDD8B54);
        var glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        vertex(glow, pose, -.04F, 0, -.10F, 0x70FFB56A);
        vertex(glow, pose, .09F, 0, -.12F, 0x65FFC778);
        vertex(glow, pose, .05F, 0, -.86F, 0x00FF8050);
        vertex(glow, pose, -.01F, 0, -.86F, 0x00FF8050);
        poses.popPose();
        super.render(petal, yaw, partialTick, poses, buffers, light);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0).setNormal(pose, 0, 1, 0);
    }
}
