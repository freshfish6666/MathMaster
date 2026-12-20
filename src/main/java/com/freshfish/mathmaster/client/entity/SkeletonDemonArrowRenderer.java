package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.SkeletonDemonArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class SkeletonDemonArrowRenderer extends ArrowRenderer<SkeletonDemonArrow> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/projectiles/arrow.png");
    public SkeletonDemonArrowRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(SkeletonDemonArrow arrow) { return TEXTURE; }
}
