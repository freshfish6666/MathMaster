package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.SkeletonDemonEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public final class SkeletonDemonRenderer extends HumanoidMobRenderer<SkeletonDemonEntity, SkeletonDemonModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("mathmaster", "textures/entity/skeleton_demon.png");
    private static final RenderType EYES = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("mathmaster", "textures/entity/skeleton_demon_eyes.png"));

    public SkeletonDemonRenderer(EntityRendererProvider.Context context) {
        // The superclass supplies vanilla ItemInHandLayer and SkeletonModel's hand transform.
        super(context, new SkeletonDemonModel(context.bakeLayer(SkeletonDemonModel.LAYER)), .5F);
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return EYES; }
        });
    }

    @Override public ResourceLocation getTextureLocation(SkeletonDemonEntity entity) { return TEXTURE; }
}
