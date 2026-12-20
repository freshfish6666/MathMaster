package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.WellKeeperEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

public final class WellKeeperRenderer extends LivingEntityRenderer<WellKeeperEntity, PlayerModel<WellKeeperEntity>> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/well_keeper.png");

    public WellKeeperRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true), .3F);
    }

    @Override
    protected void scale(WellKeeperEntity keeper, PoseStack poseStack, float partialTick) {
        poseStack.scale(.9375F, .9375F, .9375F);
    }

    // Hold the vanilla idle pose still, including the sleeves. Gaze uses separate yaw/pitch inputs.
    @Override protected float getBob(WellKeeperEntity keeper, float partialTick) { return 0; }
    @Override protected boolean shouldShowName(WellKeeperEntity keeper) { return false; }
    @Override public ResourceLocation getTextureLocation(WellKeeperEntity keeper) { return SKIN; }
}
