package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.freshfish.mathmaster.entity.FourGunnerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FourGunnerRenderer extends MobRenderer<FourGunnerEntity, FourGunnerModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/four_clone_3.png");

    public FourGunnerRenderer(EntityRendererProvider.Context context) {
        super(context, new FourGunnerModel(context.bakeLayer(FourGunnerModel.LAYER)), .39F);
    }

    @Override
    public ResourceLocation getTextureLocation(FourGunnerEntity entity) {
        return TEXTURE;
    }

    @Override
    public boolean shouldRender(FourGunnerEntity entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) return true;
        if (!entity.isAlive() || entity.isInvisible() || !entity.shouldRender(x, y, z)) return false;
        var path = entity.cannonPath();
        for (int i = 1; i < path.size(); i++) {
            if (frustum.isVisible(new AABB(path.get(i - 1), path.get(i)).inflate(FourGunnerEntity.BEAM_RADIUS)))
                return true;
        }
        return false;
    }

    @Override
    public void render(FourGunnerEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partialTick, pose, buffers, light);
        var phase = entity.cannonPhase();
        if (!entity.isAlive() || entity.isInvisible() || phase == FourGunnerEntity.Phase.IDLE) return;
        float age = entity.cannonAge(partialTick);
        var path = entity.cannonPath();
        var origin = entity.getPosition(partialTick);
        var matrix = pose.last().pose();
        if (phase == FourGunnerEntity.Phase.CHARGE && age >= 6) {
            var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
            Vec3 muzzle = entity.cannonMuzzle(partialTick).subtract(origin);
            FourRailgunRenderer.crystal(out, matrix, muzzle, .05 + .008 * age, 0xC0FF9A52);
            return;
        }
        if (path.size() < 2) return;
        boolean warning = phase == FourGunnerEntity.Phase.WARNING;
        float strength = warning ? Mth.clamp(.55F + age / 28, 0, 1) : 1 - age / FourGunnerEntity.FLASH_TICKS;
        if (strength <= 0) return;
        var out = buffers.getBuffer(PrismBeamRenderType.BEAM);
        double radius = warning ? .032 : FourGunnerEntity.BEAM_RADIUS;
        int glow = color(0xFF6A36, warning ? 152 : 105, strength);
        int core = color(0xFFE0AA, 245, strength);
        for (int i = 1; i < path.size(); i++) {
            Vec3 from = path.get(i - 1).subtract(origin);
            Vec3 to = path.get(i).subtract(origin);
            FourRailgunRenderer.tube(out, matrix, from, to, radius, glow, glow);
            FourRailgunRenderer.tube(out, matrix, from, to, radius * .36, core, core);
        }
        if (path.size() == 3) {
            FourRailgunRenderer.crystal(out, matrix, path.get(1).subtract(origin),
                    (warning ? .11 : .24) * strength, core);
        }
    }

    private static int color(int rgb, int alpha, float strength) {
        return ((int) (alpha * strength) << 24) | rgb;
    }
}
