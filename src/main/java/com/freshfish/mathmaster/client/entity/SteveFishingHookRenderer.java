package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.SteveFishingHook;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class SteveFishingHookRenderer extends EntityRenderer<SteveFishingHook> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/fishing_hook.png");
    private static final RenderType BOBBER = RenderType.entityCutout(TEXTURE);

    public SteveFishingHookRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public Vec3 getRenderOffset(SteveFishingHook hook, float partialTick) {
        return hook.lineEnd(partialTick).subtract(hook.getPosition(partialTick));
    }

    @Override
    public void render(SteveFishingHook hook, float yaw, float partialTick, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.scale(.46F, .46F, .46F);
        stack.mulPose(entityRenderDispatcher.cameraOrientation());
        VertexConsumer vertices = buffers.getBuffer(BOBBER);
        PoseStack.Pose pose = stack.last();
        bobberVertex(vertices, pose, -.5F, -.5F, 0, 1, light);
        bobberVertex(vertices, pose, .5F, -.5F, 1, 1, light);
        bobberVertex(vertices, pose, .5F, .5F, 1, 0, light);
        bobberVertex(vertices, pose, -.5F, .5F, 0, 0, light);
        stack.popPose();
        super.render(hook, yaw, partialTick, stack, buffers, light);
    }

    private static void bobberVertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y,
                                     float u, float v, int light) {
        vertices.addVertex(pose, x, y, 0).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 1, 0);
    }

    static void drawLine(Vec3 start, Vec3 end, boolean reeling, PoseStack.Pose pose, MultiBufferSource buffers) {
        Vec3 difference = end.subtract(start);
        if (difference.lengthSqr() < 1.0E-5) {
            return;
        }
        double sag = reeling ? 0 : Math.min(.30, difference.length() * .027);
        VertexConsumer line = buffers.getBuffer(RenderType.lineStrip());
        for (int i = 0; i <= 12; i++) {
            double progress = i / 12.0;
            Vec3 point = start.add(difference.scale(progress)).add(0, -4 * sag * progress * (1 - progress), 0);
            Vec3 tangent = difference.add(0, (8 * progress - 4) * sag, 0).normalize();
            line.addVertex(pose, (float) point.x, (float) point.y, (float) point.z)
                    .setColor(0xFFDCD3AB).setNormal(pose, (float) tangent.x, (float) tangent.y, (float) tangent.z);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(SteveFishingHook entity) {
        return TEXTURE;
    }
}
