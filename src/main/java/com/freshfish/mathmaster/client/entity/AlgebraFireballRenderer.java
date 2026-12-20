package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.AlgebraFireballEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Original voxel ember, with a bright core and a rotating broken flame shell. */
public final class AlgebraFireballRenderer extends EntityRenderer<AlgebraFireballEntity> {
    public AlgebraFireballRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override protected int getBlockLightLevel(AlgebraFireballEntity entity, BlockPos pos) { return 15; }
    @Override public ResourceLocation getTextureLocation(AlgebraFireballEntity entity) {
        // POSITION_COLOR geometry does not sample this texture; retain a valid entity resource identity.
        return ResourceLocation.fromNamespaceAndPath("mathmaster", "textures/entity/algebra_condemned.png");
    }

    @Override public void render(AlgebraFireballEntity entity, float yaw, float partial,
            PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, entity.cubeSize() / 2, 0);
        float radius = entity.cubeSize() / 2;
        pose.scale(radius, radius, radius);
        AlgebraFireballMesh.render(pose, buffers, entity.tickCount + partial);
        pose.popPose();
        super.render(entity, yaw, partial, pose, buffers, light);
    }
}
