package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.block.WellSocketBlock;
import com.freshfish.mathmaster.block.entity.WellSocketBlockEntity;
import com.freshfish.mathmaster.dimension.WellProjection;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

public final class WellProjectionRenderer implements BlockEntityRenderer<WellSocketBlockEntity> {
    private final ItemRenderer items;
    private final EnumMap<WellProjection, ItemStack> stacks = new EnumMap<>(WellProjection.class);

    public WellProjectionRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
        for (var projection : WellProjection.values()) {
            if (projection != WellProjection.EMPTY) stacks.put(projection, new ItemStack(projection.item()));
        }
    }

    @Override
    public AABB getRenderBoundingBox(WellSocketBlockEntity socket) {
        return new AABB(socket.getBlockPos()).expandTowards(0, 1.5, 0).inflate(0.25, 0, 0.25);
    }

    @Override
    public void render(WellSocketBlockEntity socket, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        var stack = stacks.get(socket.getBlockState().getValue(WellSocketBlock.PROJECTION));
        var level = socket.getLevel();
        if (stack == null || level == null) return;
        float angle = (level.getGameTime() % 200 + partialTick) * (Mth.TWO_PI / 200F);
        pose.pushPose();
        pose.translate(0.5, 1.75 + 0.07 * Mth.sin(2 * angle), 0.5);
        pose.mulPose(Axis.YP.rotation(angle));
        // Use the base model directly so the viewer's pollution and sky never alter a projection.
        items.render(stack, ItemDisplayContext.NONE, false, pose, buffers, LightTexture.FULL_BRIGHT,
                overlay, items.getItemModelShaper().getItemModel(stack));
        pose.popPose();
    }
}
