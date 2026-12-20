package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.ZenosDream;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class ZenosDreamEffects extends DimensionSpecialEffects {
    public ZenosDreamEffects() { super(Float.NaN, false, SkyType.NONE, false, true); }
    @SubscribeEvent public static void register(RegisterDimensionSpecialEffectsEvent event) { event.register(ZenosDream.ID, new ZenosDreamEffects()); }
    @Override public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) { return color; }
    @Override public boolean isFoggyAt(int x, int y) { return false; }
    @Override public float[] getSunriseColor(float time, float partialTick) { return null; }
    @Override public void adjustLightmapColors(ClientLevel level, float partialTick, float skyDarken,
            float blockFlicker, float skyLight, int blockLight, int sky, Vector3f colors) {
        // Preserve full block light and vanilla night vision/gamma, applied later by LightTexture.
        ZenosDreamSky.light(colors, ZenosDreamAtmosphereController.strength(), blockLight, level.getSkyFlashTime() > 0);
    }

    @Override public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelView, Camera camera,
            Matrix4f projection, boolean isFoggy, Runnable setupFog) {
        if (camera.getFluidInCamera() != FogType.NONE || visionEffect(camera)) return true;
        setupFog.run();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        float fogDarkness = ZenosDreamBlackFogRenderer.darkness(camera.getPosition(), partialTick);
        float skyBrightness = 1 - .97f * fogDarkness;
        RenderSystem.setShaderColor(skyBrightness, skyBrightness, skyBrightness, 1);
        try {
            var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            ZenosDreamSky.emit(buffer, modelView, ZenosDreamAtmosphereController.strength(),
                    Math.clamp(level.getSkyFlashTime() - partialTick, 0, 1),
                    ZenosDreamBlackFogRenderer.skyInfluence(camera.getPosition()),
                    camera.getPosition().x - ZenosDreamBlackFogRenderer.skyFront());
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        } finally { RenderSystem.setShaderColor(1, 1, 1, 1); RenderSystem.enableCull(); RenderSystem.depthMask(true); }
        return true; // Replaces the entire vanilla sky path, including sun, moon, stars and the low-Y black dome.
    }

    @SubscribeEvent public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (!applies(event.getCamera())) return;
        var level = (ClientLevel) event.getCamera().getEntity().level();
        int color = ZenosDreamSky.color(0, ZenosDreamAtmosphereController.strength(),
                (float) Math.clamp(level.getSkyFlashTime() - event.getPartialTick(), 0, 1));
        event.setRed(((color >> 16) & 255) / 255f);
        event.setGreen(((color >> 8) & 255) / 255f);
        event.setBlue((color & 255) / 255f);
        float darkness = ZenosDreamBlackFogRenderer.darkness(event.getCamera().getPosition(), (float) event.getPartialTick());
        event.setRed(event.getRed() * (1 - darkness) + .025f * darkness);
        event.setGreen(event.getGreen() * (1 - darkness) + .02f * darkness);
        event.setBlue(event.getBlue() * (1 - darkness) + .035f * darkness);
    }
    @SubscribeEvent public static void fogDistance(ViewportEvent.RenderFog event) {
        if (!applies(event.getCamera()) || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
        float far = Math.min(event.getFarPlaneDistance(), 80 - 8 * ZenosDreamAtmosphereController.strength());
        float darkness = ZenosDreamBlackFogRenderer.darkness(event.getCamera().getPosition(), (float) event.getPartialTick());
        far = Math.min(far, far + (3 - far) * darkness);
        event.setNearPlaneDistance(Math.min(12, far * .2f) * (1 - darkness));
        event.setFarPlaneDistance(far);
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }
    private static boolean applies(Camera camera) {
        return ZenosDream.isDream(camera.getEntity().level()) && camera.getFluidInCamera() == FogType.NONE && !visionEffect(camera);
    }
    private static boolean visionEffect(Camera camera) {
        return camera.getEntity() instanceof LivingEntity entity && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS));
    }
}
