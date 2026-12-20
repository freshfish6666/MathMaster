package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FourStormBolt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class FourStormBoltRenderer extends EntityRenderer<FourStormBolt> {
    public FourStormBoltRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(FourStormBolt bolt, float yaw, float partial, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        Vec3 direction = bolt.getDeltaMovement().normalize();
        Vec3 eye = entityRenderDispatcher.camera.getPosition().subtract(bolt.getPosition(partial));
        if (direction.lengthSqr() < .5) return;
        zigzag(buffers.getBuffer(FourStormRenderType.BOLT), pose.last().pose(),
                direction.scale(-1.30), direction.scale(.27), eye, bolt.getId(), .11, .062, 1);
    }

    static void zigzag(VertexConsumer out, Matrix4f pose, Vec3 start, Vec3 end, Vec3 eye,
                       int seed, double offset, double width, float opacity) {
        zigzag(out, pose, start, end, eye, seed, offset, width, opacity, 0xAF8DFF, 0x10081C);
    }

    static void zigzag(VertexConsumer out, Matrix4f pose, Vec3 start, Vec3 end, Vec3 eye,
                       int seed, double offset, double width, float opacity, int edge, int core) {
        Vec3 span = end.subtract(start);
        Vec3 side = span.cross(eye.subtract(start)).normalize();
        if (side.lengthSqr() < .5) side = span.cross(new Vec3(0, 1, .05)).normalize();
        Vec3 previous = start;
        for (int i = 1; i <= 5; i++) {
            double t = i / 5D;
            double zig = (i % 2 == 0 ? 1 : -1) * (.52 + .48 * Math.sin(seed * .64 + i * 2.9));
            Vec3 next = start.add(span.scale(t)).add(side.scale(offset * Math.sin(t * Math.PI) * zig));
            float fade = (float) (.40 + .60 * t) * opacity;
            strip(out, pose, previous, next, side.scale(width), ((int) (242 * fade) << 24) | edge);
            strip(out, pose, previous, next, side.scale(width * .52), ((int) (255 * fade) << 24) | core);
            previous = next;
        }
    }

    private static void strip(VertexConsumer out, Matrix4f pose, Vec3 start, Vec3 end, Vec3 side, int color) {
        vertex(out, pose, start.subtract(side), color);
        vertex(out, pose, end.subtract(side), color);
        vertex(out, pose, end.add(side), color);
        vertex(out, pose, start.add(side), color);
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Vec3 p, int color) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color);
    }

    @Override public ResourceLocation getTextureLocation(FourStormBolt bolt) { return TextureAtlas.LOCATION_BLOCKS; }
}
