package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.SteveSlashWave;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class SteveSlashWaveRenderer extends EntityRenderer<SteveSlashWave> {
    private static final ResourceLocation SWEEP = ResourceLocation.withDefaultNamespace("textures/particle/sweep_0.png");
    private static final int SEGMENTS = 26;

    public SteveSlashWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SteveSlashWave wave, float yaw, float partialTick, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        VertexConsumer glow = buffers.getBuffer(PrismBeamRenderType.BEAM);
        Matrix4f pose = stack.last().pose();
        Vec3 back = wave.forward().scale(-1);
        Vec3 normal = wave.bladeNormal();
        boolean red = wave.phaseTwo();
        int lightEdge = red ? 0xFFF0D9 : 0xE8FAFF;
        int color = red ? 0xFF453F : 0x52BFFF;
        int wake = red ? 0xC32151 : 0x427CE8;
        double size = red ? 1.27 : 1;
        float fade = Mth.clamp((SteveSlashWave.FLIGHT_TICKS + 2 - wave.tickCount - partialTick) / 3F, .30F, 1F);

        Vec3 from = wave.edgeOffset(-1);
        double widthFrom = 0;
        for (int i = 1; i <= SEGMENTS; i++) {
            double across = 2.0 * i / SEGMENTS - 1;
            double widthTo = Math.sqrt(Math.max(0, 1 - across * across));
            Vec3 to = wave.edgeOffset(across);
            band(glow, pose, from, to, back.add(normal.scale(-.32)), .60 * widthFrom * size, .60 * widthTo * size,
                    wake, (int) (150 * fade), 0);
            band(glow, pose, from, to, normal, .22 * widthFrom * size, .22 * widthTo * size,
                    color, (int) (204 * fade), 0);
            band(glow, pose, from, to, normal.scale(-1), .17 * widthFrom * size, .17 * widthTo * size,
                    color, (int) (197 * fade), 0);
            band(glow, pose, from, to, normal, .035 * widthFrom * size, .035 * widthTo * size,
                    lightEdge, (int) (238 * fade), (int) (142 * fade));
            from = to;
            widthFrom = widthTo;
        }
        super.render(wave, yaw, partialTick, stack, buffers, light);
    }

    private static void band(VertexConsumer glow, Matrix4f pose, Vec3 from, Vec3 to, Vec3 direction,
                             double widthFrom, double widthTo, int color, int coreAlpha, int edgeAlpha) {
        vertex(glow, pose, from, color, coreAlpha);
        vertex(glow, pose, to, color, coreAlpha);
        vertex(glow, pose, to.add(direction.scale(widthTo)), color, edgeAlpha);
        vertex(glow, pose, from.add(direction.scale(widthFrom)), color, edgeAlpha);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, Vec3 point, int color, int alpha) {
        buffer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z).setColor(color | alpha << 24);
    }

    @Override
    public ResourceLocation getTextureLocation(SteveSlashWave wave) {
        return SWEEP;
    }
}
