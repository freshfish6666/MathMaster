package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FairyTankShell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class FairyTankShellRenderer extends EntityRenderer<FairyTankShell> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int SIDES = 8;
    private static final float[] X = new float[SIDES], Y = new float[SIDES];
    private static final Band[] PROFILE = {
            new Band(-.30F, .115F, 0xFF74504C),
            new Band(-.268F, .158F, 0xFF9A674B),
            new Band(-.225F, .158F, 0xFF453D4B),
            new Band(-.158F, .158F, 0xFFBF9461),
            new Band(-.144F, .176F, 0xFFE5B779),
            new Band(-.107F, .176F, 0xFFAA7B55),
            new Band(-.093F, .158F, 0xFF514955),
            new Band(.075F, .158F, 0xFF736A78),
            new Band(.185F, .114F, 0xFF696270),
            new Band(.271F, .040F, 0xFFC58C60),
            new Band(.30F, 0, 0)
    };

    static {
        for (int i = 0; i < SIDES; i++) {
            double angle = (i + .5) * Math.TAU / SIDES;
            X[i] = (float) Math.cos(angle);
            Y[i] = (float) Math.sin(angle);
        }
    }

    public FairyTankShellRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override public ResourceLocation getTextureLocation(FairyTankShell shell) { return WHITE; }

    @Override public void render(FairyTankShell shell, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var velocity = shell.getDeltaMovement();
        pose.pushPose();
        pose.translate(0, FairyTankShell.SIZE / 2.0, 0);
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(velocity.x, velocity.z)));
        pose.mulPose(Axis.XP.rotation((float) Math.atan2(-velocity.y, velocity.horizontalDistance())));
        pose.mulPose(Axis.ZP.rotationDegrees((shell.tickCount + partialTick) * 14F));
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        for (int band = 0; band < PROFILE.length - 1; band++) {
            Band rear = PROFILE[band], front = PROFILE[band + 1];
            float slope = (rear.radius - front.radius) / (front.z - rear.z);
            for (int i = 0; i < SIDES; i++) {
                int next = (i + 1) % SIDES;
                float nx = X[i] + X[next], ny = Y[i] + Y[next];
                float nz = slope * (float) Math.hypot(nx, ny);
                float scale = (float) (1 / Math.sqrt(nx * nx + ny * ny + nz * nz));
                quad(out, pose.last(), rear, front, i, next, light, nx * scale, ny * scale, nz * scale);
            }
        }
        Band base = PROFILE[0];
        for (int i = 0; i < SIDES; i++) {
            int next = (i + 1) % SIDES;
            vertex(out, pose.last(), X[next] * base.radius, Y[next] * base.radius, base.z, base.color, light, 0, 0, -1);
            vertex(out, pose.last(), X[i] * base.radius, Y[i] * base.radius, base.z, base.color, light, 0, 0, -1);
            vertex(out, pose.last(), 0, 0, base.z, base.color, light, 0, 0, -1);
            vertex(out, pose.last(), 0, 0, base.z, base.color, light, 0, 0, -1);
        }
        pose.popPose();
        super.render(shell, yaw, partialTick, pose, buffers, light);
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, Band rear, Band front, int i, int next,
                             int light, float nx, float ny, float nz) {
        vertex(out, pose, X[i] * rear.radius, Y[i] * rear.radius, rear.z, rear.color, light, nx, ny, nz);
        vertex(out, pose, X[next] * rear.radius, Y[next] * rear.radius, rear.z, rear.color, light, nx, ny, nz);
        vertex(out, pose, X[next] * front.radius, Y[next] * front.radius, front.z, rear.color, light, nx, ny, nz);
        vertex(out, pose, X[i] * front.radius, Y[i] * front.radius, front.z, rear.color, light, nx, ny, nz);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int color, int light,
                               float nx, float ny, float nz) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, nx, ny, nz);
    }

    private record Band(float z, float radius, int color) {}
}
