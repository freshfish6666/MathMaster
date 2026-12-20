package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.PrimeBulletEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Small solid white full-bright round; no texture or readiness-dependent visual. */
public final class PrimeBulletRenderer extends EntityRenderer<PrimeBulletEntity> {
    private static final float[][] VERTICES = {
        {-.055F,-.055F,-.12F},{.055F,-.055F,-.12F},{.055F,.055F,-.12F},{-.055F,.055F,-.12F},
        {-.055F,-.055F,.12F},{.055F,-.055F,.12F},{.055F,.055F,.12F},{-.055F,.055F,.12F}
    };
    private static final int[][] FACES = {{0,3,2,1},{4,5,6,7},{0,4,7,3},{1,2,6,5},{3,7,6,2},{0,1,5,4}};
    public PrimeBulletRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(PrimeBulletEntity bullet, float yaw, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-bullet.getXRot()));
        VertexConsumer consumer = buffers.getBuffer(RenderType.lightning());
        for (int[] face : FACES) for (int index : face) {
            float[] v = VERTICES[index];
            consumer.addVertex(pose.last().pose(), v[0], v[1], v[2]).setColor(255, 255, 255, 255);
        }
        float length=(float)bullet.visualTrailLength();
        // Reuse the core's additive buffer; a short tapered trail rather than a full-range beam.
        if(length>.12F) {
            float[][] trail={{-.025F,0,-.12F},{.025F,0,-.12F},{0,0,-length},
                    {0,-.025F,-.12F},{0,.025F,-.12F}};
            for(int[] quad:new int[][]{{0,1,2,2},{1,0,2,2},{3,4,2,2},{4,3,2,2}})
                for(int index:quad){var v=trail[index];consumer.addVertex(pose.last().pose(),v[0],v[1],v[2]).setColor(200,180,255,index==2?0:135);}
        }
        pose.popPose();
        super.render(bullet, yaw, partialTick, pose, buffers, light);
    }
    @Override public ResourceLocation getTextureLocation(PrimeBulletEntity bullet) { return TextureAtlas.LOCATION_BLOCKS; }
}
