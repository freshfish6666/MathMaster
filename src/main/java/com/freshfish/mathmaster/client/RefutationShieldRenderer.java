package com.freshfish.mathmaster.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ShieldModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.LightTexture;
import com.freshfish.mathmaster.item.RefutationShieldItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Native shield geometry and transforms, with an original silver/lavender prime-metal atlas. */
public final class RefutationShieldRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "mathmaster", "textures/entity/refutation_shield.png");
    private ShieldModel model;

    public RefutationShieldRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }
    public void invalidate() { model = null; }

    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        if (model == null) model = new ShieldModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.SHIELD));
        pose.pushPose();
        pose.scale(1, -1, -1);
        // Complete the shield before switching render buffers; native glint remains supported.
        var consumer = ItemRenderer.getFoilBufferDirect(buffers, model.renderType(TEXTURE), true, stack.hasFoil());
        model.handle().render(pose, consumer, light, overlay);
        boolean ready = RefutationShieldItem.charge(stack) == RefutationShieldItem.MAX_CHARGE;
        // A code-driven ready tint and full-bright plate preserve the existing atlas/UVs and foil.
        model.plate().render(pose, consumer, ready ? LightTexture.FULL_BRIGHT : light, overlay,
                ready ? 0xFFC5A3FF : -1);
        pose.popPose();
    }
}
