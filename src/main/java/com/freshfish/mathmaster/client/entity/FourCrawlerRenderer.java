package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourCrawlerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class FourCrawlerRenderer extends MobRenderer<FourCrawlerEntity, FourCrawlerModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/four_clone_2.png");

    public FourCrawlerRenderer(EntityRendererProvider.Context context) {
        super(context, new FourCrawlerModel(context.bakeLayer(FourCrawlerModel.LAYER)), .4F);
    }

    @Override
    public ResourceLocation getTextureLocation(FourCrawlerEntity entity) {
        return TEXTURE;
    }
}
