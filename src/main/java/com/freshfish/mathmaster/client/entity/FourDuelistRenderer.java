package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourDuelistEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class FourDuelistRenderer extends HumanoidMobRenderer<FourDuelistEntity, FourDuelistModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/four_clone_4.png");

    public FourDuelistRenderer(EntityRendererProvider.Context context) {
        super(context, new FourDuelistModel(context.bakeLayer(FourDuelistModel.LAYER)), .34F);
    }

    @Override
    public ResourceLocation getTextureLocation(FourDuelistEntity entity) {
        return TEXTURE;
    }
}
