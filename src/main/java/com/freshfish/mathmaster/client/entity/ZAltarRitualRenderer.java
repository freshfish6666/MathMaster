package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.client.PrismBeamRenderer;
import com.freshfish.mathmaster.entity.ZAltarRitualEntity;
import com.freshfish.mathmaster.ritual.ZAltarRays;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Red beams radiate from the altar, with stable directions and a continuous three-second buildup. */
public final class ZAltarRitualRenderer extends EntityRenderer<ZAltarRitualEntity> {
    public ZAltarRitualRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(ZAltarRitualEntity ritual, float yaw, float partial, PoseStack pose,
            MultiBufferSource buffers, int light) {
        float progress = ritual.progress(partial);
        double length = ZAltarRays.length(progress), width = ZAltarRays.width(progress);
        int color = ZAltarRays.color(progress);
        for (Vec3 direction : ZAltarRays.DIRECTIONS) {
            Vec3 end = direction.scale(length);
            PrismBeamRenderer.ray(pose, buffers, Vec3.ZERO, end, width, color);
            // A narrow brighter red core keeps the center legible without using white light.
            int core = (color & 0xFF000000) | 0xFF4848;
            PrismBeamRenderer.ray(pose, buffers, Vec3.ZERO, end, width * .28, core);
        }
        super.render(ritual, yaw, partial, pose, buffers, light);
    }
    @Override public ResourceLocation getTextureLocation(ZAltarRitualEntity ritual) { return TextureAtlas.LOCATION_BLOCKS; }
}
