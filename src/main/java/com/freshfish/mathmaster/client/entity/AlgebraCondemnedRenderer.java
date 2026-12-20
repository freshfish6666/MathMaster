package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

public final class AlgebraCondemnedRenderer extends MobRenderer<AlgebraCondemnedEntity, AlgebraCondemnedModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "mathmaster", "textures/entity/algebra_condemned.png");
    private static final ResourceLocation SECOND_PHASE_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "mathmaster", "textures/entity/algebra_condemned_phase2.png");
    private static final ResourceLocation THIRD_PHASE_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "mathmaster", "textures/entity/algebra_condemned_phase3.png");
    private static final RenderType THIRD_PHASE_GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(
            "mathmaster", "textures/entity/algebra_condemned_phase3_glow.png"));

    public AlgebraCondemnedRenderer(EntityRendererProvider.Context context) {
        super(context, new AlgebraCondemnedModel(context.bakeLayer(AlgebraCondemnedModel.LAYER)), .75F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light,
                    AlgebraCondemnedEntity entity, float swing, float amount, float partial,
                    float age, float yaw, float pitch) {
                if (!entity.isThirdPhase() || entity.isInvisible()) return;
                // A complete pass after the body: do not retain consumers across buffer switches.
                getParentModel().renderPhaseGlow(pose, buffers.getBuffer(THIRD_PHASE_GLOW), -1);
            }
        });
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light,
                    AlgebraCondemnedEntity entity, float swing, float amount, float partial,
                    float age, float yaw, float pitch) {
                if (!entity.isChargingSentenceServed() || entity.isInvisible()) return;
                int alpha=(int)(160*entity.sentenceProgress(partial));
                // Existing full model/pose, one complete additive pass after the normal layers.
                getParentModel().renderToBuffer(pose,buffers.getBuffer(RenderType.eyes(getTextureLocation(entity))),
                        net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,(alpha<<24)|0xFF6018);
            }
        });
    }

    @Override public ResourceLocation getTextureLocation(AlgebraCondemnedEntity entity) {
        // Use the synced, saved phase latch so healing and late tracking retain the body fissures.
        return entity.isThirdPhase() ? THIRD_PHASE_TEXTURE : entity.isSecondPhase() ? SECOND_PHASE_TEXTURE : TEXTURE;
    }
}
