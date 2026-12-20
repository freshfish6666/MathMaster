package com.freshfish.mathmaster.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FittingMannequin;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class FittingMannequinRenderer extends MobRenderer<FittingMannequin, FittingMannequinModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
            "textures/entity/fitting_mannequin.png");
    private static final ResourceLocation APRON = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
            "textures/entity/fitting_mannequin_work_apron.png");
    private static final ResourceLocation KNIT = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
            "textures/entity/fitting_mannequin_striped_knit.png");

    public FittingMannequinRenderer(EntityRendererProvider.Context context) {
        super(context, new FittingMannequinModel(context.bakeLayer(FittingMannequinModel.LAYER)), .35F);
    }

    @Override
    protected void scale(FittingMannequin entity, PoseStack poses, float partialTick) {
        float compression = entity.blinkCompression(partialTick);
        float width = Math.max(.065F, 1 - compression * compression * 1.05F);
        float height = Mth.lerp(compression, 1F, 1.17F);
        poses.scale(width, height, width);
    }

    @Override
    public ResourceLocation getTextureLocation(FittingMannequin entity) {
        return switch (entity.variant()) {
            case WORK_APRON -> APRON;
            case STRIPED_KNIT -> KNIT;
            default -> TEXTURE;
        };
    }
}
