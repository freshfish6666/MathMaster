package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FairyFlowerSpikes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class FairyFlowerSpikesRenderer extends EntityRenderer<FairyFlowerSpikes> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final RenderType SOLID = RenderType.entityCutoutNoCull(WHITE);
    private static final RenderType GLOW = RenderType.entityTranslucentEmissive(WHITE);
    private static final int SIDES = 8;
    private static final float[] X = new float[SIDES], Z = new float[SIDES];
    private static final int[] BARK = {
            0xFF6B322D, 0xFF4B2529, 0xFF643238, 0xFF7C3D30,
            0xFF51252B, 0xFF502B2D, 0xFF79382B, 0xFF6A332B
    };

    static {
        for (int i = 0; i < SIDES; i++) {
            double angle = i * Math.TAU / SIDES;
            X[i] = (float) Math.cos(angle);
            Z[i] = (float) Math.sin(angle);
        }
    }

    public FairyFlowerSpikesRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override public ResourceLocation getTextureLocation(FairyFlowerSpikes field) { return WHITE; }

    @Override public void render(FairyFlowerSpikes field, float yaw, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light) {
        float age = field.age(partial);
        float height = FairyFlowerSpikes.spikeHeight(age), radius = FairyFlowerSpikes.spikeRadius(age);
        if (height <= 0) return;
        var pose = poses.last();
        boolean warning = age < FairyFlowerSpikes.WINDUP;
        var body = buffers.getBuffer(SOLID);
        for (var site : field.sites()) drawThorn(body, pose, site, height, radius, light, warning);
        if (warning) {
            var glow = buffers.getBuffer(GLOW);
            int alpha = 105 + (int) (78 * age / FairyFlowerSpikes.WINDUP);
            int color = alpha << 24 | 0xFFAA54;
            for (var site : field.sites()) warningRim(glow, pose, site, color);
        }
        super.render(field, yaw, partial, poses, buffers, light);
    }

    private static void drawThorn(VertexConsumer out, PoseStack.Pose pose, Vec3 site,
                                  float height, float radius, int light, boolean warning) {
        for (int i = 0; i < SIDES; i++) {
            int next = (i + 1) % SIDES;
            float nx = (X[i] + X[next]) * .54F, nz = (Z[i] + Z[next]) * .54F;
            int base = BARK[i], bark = i % 3 == 0 ? 0xFFCF8150 : 0xFF8B4937;
            vertex(out, pose, site, radius * X[i], 0, radius * Z[i], base, light, nx, radius / height, nz);
            vertex(out, pose, site, radius * X[next], 0, radius * Z[next], base, light, nx, radius / height, nz);
            vertex(out, pose, site, radius * .58F * X[next], height * .42F, radius * .58F * Z[next], bark,
                    light, nx, radius / height, nz);
            vertex(out, pose, site, radius * .58F * X[i], height * .42F, radius * .58F * Z[i], bark,
                    light, nx, radius / height, nz);
            vertex(out, pose, site, radius * .58F * X[i], height * .42F, radius * .58F * Z[i], bark,
                    light, nx, radius / height, nz);
            vertex(out, pose, site, radius * .58F * X[next], height * .42F, radius * .58F * Z[next], bark,
                    light, nx, radius / height, nz);
            int tip = warning ? 0xFFFFC375 : 0xFFE0A574;
            vertex(out, pose, site, 0, height, 0, tip, light, nx, radius / height, nz);
            vertex(out, pose, site, 0, height, 0, tip, light, nx, radius / height, nz);
        }
    }

    private static void warningRim(VertexConsumer out, PoseStack.Pose pose, Vec3 site, int color) {
        float outer = FairyFlowerSpikes.RADIUS, inner = outer - .065F;
        for (int i = 0; i < SIDES; i++) {
            int next = (i + 1) % SIDES;
            mark(out, pose, site, i, inner, color);
            mark(out, pose, site, next, inner, color);
            mark(out, pose, site, next, outer, color);
            mark(out, pose, site, i, outer, color);
        }
    }

    private static void mark(VertexConsumer out, PoseStack.Pose pose, Vec3 site, int corner, float radius, int color) {
        vertex(out, pose, site, radius * X[corner], .025F, radius * Z[corner], color, LightTexture.FULL_BRIGHT, 0, 1, 0);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, Vec3 site, float x, float y, float z,
                               int color, int light, float nx, float ny, float nz) {
        out.addVertex(pose, (float) site.x + x, (float) site.y + y, (float) site.z + z).setColor(color)
                .setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
