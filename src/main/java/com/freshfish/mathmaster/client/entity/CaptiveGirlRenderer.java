package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.PathfinderMob;

/** Vanilla Alex body, reference hair locks and standard 64x64 skin UVs. */
public final class CaptiveGirlRenderer<T extends PathfinderMob> extends MobRenderer<T, PlayerModel<T>> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/captive_girl.png");

    public CaptiveGirlRenderer(EntityRendererProvider.Context context) {
        super(context, new CaptiveGirlModel<>(context.bakeLayer(CaptiveGirlModel.LAYER)), .3F);
    }

    @Override
    protected void scale(T entity, PoseStack poseStack, float partialTick) {
        // Match PlayerRenderer's scale as well as its slim-arm mesh.
        poseStack.scale(.9375F, .9375F, .9375F);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return SKIN;
    }
}
