package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FiveEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;

public final class FiveRenderer extends MobRenderer<FiveEntity, FiveModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/entity/five_detail.png");

    public FiveRenderer(EntityRendererProvider.Context context) {
        super(context, new FiveModel(context.bakeLayer(FiveModel.LAYER)), 6.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(FiveEntity entity) {
        return TEXTURE;
    }

    @Override protected void scale(FiveEntity entity, PoseStack pose, float partialTick) {
        applyScale(pose,entity.isDreamAnchor());
    }
    public static void applyScale(PoseStack pose,boolean dreamAnchor) {
        // Called after native X/Y flip. Match the managed actor's north-facing head and rotated back.
        if(dreamAnchor)pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90));
        pose.scale(FiveModel.RENDER_SCALE,FiveModel.RENDER_SCALE,FiveModel.RENDER_SCALE);
    }
}
