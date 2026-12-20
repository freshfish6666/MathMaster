package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.DimensionViewDistance;
import com.freshfish.mathmaster.worldgen.CollatzForestLayout;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.SectionPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class DigitalWastelandFog {
    private DigitalWastelandFog() {}

    @SubscribeEvent
    public static void apply(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || event.getType() != FogType.NONE) return;
        // Keep vanilla distance fog for the observatory shot. Ash can otherwise hide the entire deck.
        if (CourtCinematic.active()) return;

        var camera = event.getCamera();
        var entity = camera.getEntity();
        if (!(entity.level() instanceof ClientLevel level) || !DigitalDimension.LEVEL.equals(level.dimension())) return;
        if (entity instanceof LivingEntity living &&
                (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return;

        var pos = camera.getBlockPosition();
        if (pos.getY() < 76) return;
        var chunk = level.getChunkSource().getChunk(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()), false);
        if (chunk == null) return;
        var biome = level.getBiome(pos);
        boolean city = pos.getY() >= 90 && biome.is(FractalCityLayout.BIOME);
        boolean forest = pos.getY() >= 86 && biome.is(CollatzForestLayout.BIOME);
        if (!city && !forest) {
            if (!biome.is(DigitalDimension.WASTELAND_BIOME)) return;
            int ground = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX() & 15, pos.getZ() & 15);
            if (pos.getY() <= ground) return;
        }

        float far = Math.min(event.getFarPlaneDistance(), DimensionViewDistance.DIGITAL_LIMIT * 16.0F);
        if (!city && !forest) far = WastelandWeatherEffects.fogEnd(level, far, (float) event.getPartialTick());
        float near = Math.min(city ? 50.0F : forest ? 48.0F : 36.0F, far * 0.45F);
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), near));
        event.setFarPlaneDistance(far);
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }
}
