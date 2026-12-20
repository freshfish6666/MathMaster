package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.AlgebraCondemnedOrbitFireballs;
import com.freshfish.mathmaster.entity.AlgebraOrbitFireballEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Existing original voxel mesh at half radius, with an interpolated owner-centered orbit. */
public final class AlgebraOrbitFireballRenderer extends EntityRenderer<AlgebraOrbitFireballEntity> {
    public AlgebraOrbitFireballRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override protected int getBlockLightLevel(AlgebraOrbitFireballEntity entity, BlockPos pos) { return 15; }
    @Override public ResourceLocation getTextureLocation(AlgebraOrbitFireballEntity entity) {
        return ResourceLocation.fromNamespaceAndPath("mathmaster", "textures/entity/algebra_condemned.png");
    }
    @Override public void render(AlgebraOrbitFireballEntity entity, float yaw, float partial,
            PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        var boss = entity.orbitBoss();
        if (!entity.isFlying() && boss != null && entity.orbitStart() != Long.MIN_VALUE) {
            Vec3 feet = new Vec3(Mth.lerp(partial, boss.xOld, boss.getX()), Mth.lerp(partial, boss.yOld, boss.getY()), Mth.lerp(partial, boss.zOld, boss.getZ()));
            Vec3 center = AlgebraCondemnedOrbitFireballs.orbitCenter(feet, entity.level().getGameTime() - entity.orbitStart() + partial, entity.orbitSlot());
            pose.translate(center.x - Mth.lerp(partial, entity.xOld, entity.getX()),
                    center.y - AlgebraOrbitFireballEntity.SIZE / 2 - Mth.lerp(partial, entity.yOld, entity.getY()),
                    center.z - Mth.lerp(partial, entity.zOld, entity.getZ()));
        }
        float radius = AlgebraOrbitFireballEntity.SIZE / 2;
        pose.translate(0, radius, 0); pose.scale(radius, radius, radius);
        // Finish solid and glow completely in sequence, preserving the shared-buffer crash fix.
        AlgebraFireballMesh.render(pose, buffers, entity.tickCount + partial);
        pose.popPose(); super.render(entity, yaw, partial, pose, buffers, light);
    }
}
