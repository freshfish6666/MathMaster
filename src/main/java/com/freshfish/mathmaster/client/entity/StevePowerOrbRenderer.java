package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.StevePowerOrb;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class StevePowerOrbRenderer extends EntityRenderer<StevePowerOrb> {
    private static final ResourceLocation CORE =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/entity/steve_power_orb.png");
    private static final ResourceLocation FLOW =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/entity/steve_power_orb_flow.png");
    private static final RenderType CORE_TYPE = RenderType.entityTranslucentEmissive(CORE, false);
    private static final RenderType FLOW_TYPE = RenderType.entityTranslucentEmissive(FLOW, false);
    private static final float RADIUS = StevePowerOrb.DIAMETER / 2;

    public StevePowerOrbRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(StevePowerOrb orb, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float time = orb.tickCount + partialTick;
        pose.pushPose();
        try {
            pose.translate(0, RADIUS + .075F * Mth.sin(time * .095F), 0);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            float pulse = 1 + .035F * Mth.sin(time * .12F);
            FourPowerOrbRenderer.plane(buffers.getBuffer(CORE_TYPE), pose.last(), RADIUS * pulse, 255);
            pose.translate(0, 0, .012F);
            pose.mulPose(Axis.ZP.rotationDegrees((time * 1.6F) % 360));
            FourPowerOrbRenderer.plane(buffers.getBuffer(FLOW_TYPE), pose.last(), RADIUS * pulse,
                    Math.round(171 + 38 * Mth.sin(time * .091F)));
        } finally {
            pose.popPose();
        }
        super.render(orb, yaw, partialTick, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(StevePowerOrb orb) { return CORE; }
}
