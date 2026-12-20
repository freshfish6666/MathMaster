package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourAerial;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourRailgun;
import com.freshfish.mathmaster.entity.FourSwap;
import com.freshfish.mathmaster.entity.FourPortal;
import com.freshfish.mathmaster.entity.FourPlasma;
import com.freshfish.mathmaster.entity.FourTransformation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

public final class FourRenderer extends MobRenderer<FourEntity, FourModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/four.png");
    private static final ResourceLocation ARMED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/four_armed.png");
    private final FourModel unarmed;
    private final FourModel armed;
    private final FourFxRenderer effects = new FourFxRenderer();
    private final FourTridentRenderer trident = new FourTridentRenderer();

    public FourRenderer(EntityRendererProvider.Context context) {
        super(context, new FourModel(context.getResourceManager(), false), .4F);
        unarmed = model;
        armed = new FourModel(context.getResourceManager(), true);
    }

    public static void preloadTextures() {
        var textures = Minecraft.getInstance().getTextureManager();
        textures.getTexture(TEXTURE);
        textures.getTexture(ARMED_TEXTURE);
        textures.getTexture(FourFxRenderType.ATLAS);
    }

    @Override public void render(FourEntity entity, float entityYaw, float partialTick,
                                 PoseStack pose, MultiBufferSource buffers, int light) {
        FourModel previous = model;
        model = entity.isArmedForm() ? armed : unarmed;
        try {
            var frustum = Minecraft.getInstance().levelRenderer.getFrustum();
            boolean bodyVisible = bodyVisible(entity, frustum);
            if (bodyVisible) super.render(entity, entityYaw, partialTick, pose, buffers, light);
            FourTransformationRenderer.render(entity, partialTick, pose, buffers);
            if (entity.transformationStage() >= FourTransformation.COLUMN) return;
            if (!bodyVisible) model.setupEffectAnchors(entity, partialTick);
            FourRailgunRenderer.render(entity, model, partialTick, pose, buffers, frustum, bodyVisible);
            effects.render(entity, model, partialTick, pose, buffers);
            FourStormRenderer.render(entity, model, partialTick, pose, buffers);
            FourTempestRenderer.render(entity, model, partialTick, pose, buffers, frustum);
            FourVolleyRenderer.render(entity, model, partialTick, pose, buffers, frustum);
            FourDiscRenderer.render(entity, model, partialTick, pose, buffers, frustum);
            FourPortalRenderer.render(entity, model, partialTick, pose, buffers, frustum, bodyVisible);
            FourClawRenderer.render(entity, model, partialTick, pose, buffers);
            trident.render(entity, partialTick, pose, buffers, frustum);
            FourParryRenderer.render(entity, model, partialTick, pose, buffers);
            FourEchoRenderer.render(entity, model, partialTick, pose, buffers);
            FourSlamRenderer.render(entity, model, partialTick, pose, buffers);
            FourPlasmaRenderer.renderCast(entity, partialTick, pose, buffers);
        } finally {
            model = previous;
        }
    }

    @Override public boolean shouldRender(FourEntity entity, Frustum frustum, double x, double y, double z) {
        if (entity.shouldRender(x, y, z) && bodyVisible(entity, frustum)) return true;
        if (entity.isInvisible()) return false;
        if (FourTempestRenderer.visible(entity, frustum, x, y, z)) return true;
        if (FourVolleyRenderer.visible(entity, frustum, x, y, z)) return true;
        if (FourDiscRenderer.visible(entity, frustum, x, y, z)) return true;
        if (FourTridentRenderer.visible(entity, frustum, x, y, z)) return true;
        if (entity.parryStage() != 0 && entity.distanceToSqr(x, y, z) <= FourParryRenderer.RANGE * FourParryRenderer.RANGE
                && frustum.isVisible(entity.getBoundingBox().inflate(5))) return true;
        if (entity.slamStage() != 0 && entity.distanceToSqr(x, y, z) <= FourSlamRenderer.RANGE_SQ
                && frustum.isVisible(entity.getBoundingBox().inflate(8))) return true;
        if (FourTransformationRenderer.active(entity.transformationStage()) && entity.distanceToSqr(x, y, z) <= 72 * 72
                && frustum.isVisible(entity.getBoundingBox().inflate(8, 0, 8)
                        .expandTowards(0, FourTransformationRenderer.HEIGHT, 0))) return true;
        if (entity.clawStage() > 0 && entity.distanceToSqr(x, y, z) <= 36 * 36
                && frustum.isVisible(entity.getBoundingBox().inflate(4))) return true;
        if (entity.plasmaStage() >= FourPlasma.RISE && entity.plasmaStage() <= FourPlasma.SHATTER) {
            var center = entity.position().add(0, FourPlasma.ORB_HEIGHT, 0);
            if (center.distanceToSqr(x, y, z) <= 48 * 48 && frustum.isVisible(new AABB(center, center).inflate(10))) return true;
            if (entity.plasmaStage() == FourPlasma.BURST && entity.plasmaFrame() < 8
                    && entity.distanceToSqr(x, y, z) <= 48 * 48
                    && frustum.isVisible(entity.getBoundingBox().inflate(FourPlasma.BURST_RADIUS + .4, 0,
                            FourPlasma.BURST_RADIUS + .4))) return true;
        }
        if (entity.portalFrame() != 0) {
            int tick = entity.portalFrame() - 1;
            if (entity.isArmedForm() && entity.distanceToSqr(x, y, z) <= 48 * 48
                    && frustum.isVisible(entity.getBoundingBox().inflate(2, .7, 2))) return true;
            int openTicks = FourPortal.timing(entity.isArmedForm()).openTicks();
            for (var gate : entity.portalGates()) {
                int age = tick - gate.openedAt();
                if (age >= 0 && age < openTicks + FourPortal.CLOSE_TICKS
                        && gate.origin().distanceToSqr(x, y, z) <= 48 * 48
                        && frustum.isVisible(new AABB(gate.origin(), gate.origin().add(gate.direction().scale(gate.limit())))
                        .inflate(1.25))) return true;
            }
        }
        if (entity.aerialStage() == FourAerial.STORM) {
            var cloud = entity.position().add(0, FourAerial.CLOUD_HEIGHT, 0);
            if (cloud.distanceToSqr(x, y, z) <= 48 * 48
                    && frustum.isVisible(new AABB(cloud, cloud).inflate(
                            2.65 * FourStormRenderer.SIZE, 1.1 * FourStormRenderer.SIZE, 2.65 * FourStormRenderer.SIZE))) return true;
        }
        float age = entity.summonVisualAge(0);
        if (age >= 0 && age < entity.summonVisualDuration()) {
            for (var site : entity.summonVisualSites()) {
                if (site.distanceToSqr(x, y, z) <= FourFxRenderer.EFFECT_RANGE_SQ
                        && frustum.isVisible(new AABB(site, site.add(0, 1, 0)).inflate(1.5))) return true;
            }
        }
        float exchange = entity.swapVisualAge(0);
        if (exchange >= 0 && exchange < FourSwap.BURST_TICKS) {
            for (var site : entity.swapVisualSites()) {
                if (site.distanceToSqr(x, y, z) <= FourFxRenderer.EFFECT_RANGE_SQ
                        && frustum.isVisible(new AABB(site, site.add(0, 1.5, 0)).inflate(1.6))) return true;
            }
        }
        var path = FourRailgunRenderer.remainingPath(entity.railgunPath(),
                entity.railgunFrame() - 1 - FourRailgun.timing(entity.isArmedForm()).fire());
        for (int i = 1; i < path.size(); i++) {
            if (frustum.isVisible(new AABB(path.get(i - 1), path.get(i)).inflate(FourRailgun.BEAM_RADIUS))) return true;
        }
        return false;
    }

    private static boolean bodyVisible(FourEntity entity, Frustum frustum) {
        // Hair, the weapon and a raised hand can extend beyond the collision box.
        return frustum == null || entity.noCulling
                || frustum.isVisible(entity.getBoundingBoxForCulling().inflate(1.25, .65, 1.25));
    }

    @Override public ResourceLocation getTextureLocation(FourEntity entity) {
        return entity.isArmedForm() ? ARMED_TEXTURE : TEXTURE;
    }
}
