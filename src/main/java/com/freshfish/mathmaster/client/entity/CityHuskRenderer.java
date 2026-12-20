package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.CityHusk;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class CityHuskRenderer extends EntityRenderer<CityHusk> {
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/city_husk.png");
    private final CityHuskMesh mesh;

    public CityHuskRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .65F * CityHusk.MODEL_SCALE;
        mesh = CityHuskZero.loadMesh(context.getResourceManager());
    }

    @Override
    public ResourceLocation getTextureLocation(CityHusk entity) {
        return TEXTURE;
    }

    @Override
    public void render(CityHusk entity, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        int zero = entity.zeroTicks();
        if (zero >= 0 || entity.awaitingZero()) {
            shadowRadius = 0;
            poses.pushPose();
            poses.mulPose(Axis.YP.rotationDegrees(-yaw));
            CityHuskZero.render(poses, buffers, zero < 0 ? 0 : zero + partialTick, light);
            poses.popPose();
            return;
        }
        int waking = entity.wakingTicks();
        shadowRadius = waking >= 0 || entity.isScattered() ? 0 : .65F * CityHusk.MODEL_SCALE;
        if (!entity.isInvisible() && (waking >= 0 || !entity.isScattered())) {
            if (waking >= 0) drawRubble(waking + partialTick, poses, buffers, light);
            poses.pushPose();
            poses.mulPose(Axis.YP.rotationDegrees(-yaw));
            float heightScale = entity.hasPose(Pose.CROUCHING) ? CityHusk.MODEL_DUCK_HEIGHT / CityHusk.MODEL_HEIGHT : 1;
            poses.scale(CityHusk.MODEL_SCALE, CityHusk.MODEL_SCALE * heightScale, CityHusk.MODEL_SCALE);
            mesh.draw(entity, partialTick, poses,
                    buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light,
                    LivingEntityRenderer.getOverlayCoords(entity, 0));
            poses.popPose();
        }
        super.render(entity, yaw, partialTick, poses, buffers, light);
    }

    /** Reconstruct debris from the same clock as the mesh. No particle entities or late-join replay. */
    private static void drawRubble(float age, PoseStack poses, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        var blocks = mc.getBlockRenderer();
        var particles = mc.options.particles().get();
        int count = particles == ParticleStatus.ALL ? 72 : particles == ParticleStatus.DECREASED ? 36 : 18;
        for (int i = 0; i < count; i++) {
            int seed = Mth.murmurHash3Mixer(i + 77);
            float start = i * 68F / count;
            float t = (age - start) / (22 + (seed & 7));
            if (t <= 0 || t >= 1) continue;
            boolean steel = i % 4 == 1;
            float weight = t * t * (3 - 2 * t);
            float angle = (seed >>> 8 & 1023) * Mth.TWO_PI / 1024 + 1.7F * t;
            float radius = Mth.lerp(weight, 1.75F + (seed >>> 18 & 15) * .065F, .12F);
            float height = Mth.lerp(weight, .06F, .45F + start * .051F) + .48F * Mth.sin(t * Mth.PI);
            float size = Math.min(1, Math.min(t * 6, (1 - t) * 4)) * (.14F + (seed >>> 22 & 7) * .024F);
            poses.pushPose();
            poses.translate(radius * Mth.cos(angle), height, radius * Mth.sin(angle));
            poses.mulPose(Axis.YP.rotation(-angle));
            poses.mulPose(Axis.ZP.rotation((1 - t) * (3 + (seed >>> 25 & 3))));
            if (steel) poses.scale(size * .27F, size * 3.8F, size * .27F);
            else poses.scale(size, size * .8F, size * .7F);
            poses.translate(-.5, -.5, -.5);
            var block = steel ? Blocks.IRON_BLOCK : (seed & 8) == 0 ? Blocks.GRAVEL : Blocks.TUFF;
            blocks.renderSingleBlock(block.defaultBlockState(), poses, buffers, light, OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY, null);
            poses.popPose();
        }
    }
}
