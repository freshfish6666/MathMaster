package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.client.entity.FairyFlowerStormVisuals;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.FairyValleyPhases;
import com.freshfish.mathmaster.network.FairyValleyPhasePayload;
import com.freshfish.mathmaster.network.FairyValleyRegionsPayload;
import com.freshfish.mathmaster.network.FairyValleyRecoveryPayload;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FairyValleyEffects extends DimensionSpecialEffects.OverworldEffects {
    private static final float FADE_STEP = 1F / 12;
    private static ClientLevel phaseLevel;
    private static int phase;
    private static int recoveryTicks = -1;
    private static float warm;
    private static float dark;
    private static float previousWarm;
    private static float previousDark;
    private static float cityTint;
    private static float previousCityTint;

    @SubscribeEvent
    public static void register(RegisterDimensionSpecialEffectsEvent event) {
        FairyValleyPhasePayload.setClientHandler(FairyValleyEffects::setPhase);
        FairyValleyRecoveryPayload.setClientHandler(ticks -> {
            if (phaseLevel == Minecraft.getInstance().level && phase == 2) {
                recoveryTicks = ticks > 0 ? Mth.clamp(ticks, 0, FairyValleyPhases.RESTORATION_TICKS) : -1;
            }
        });
        FairyValleyRegionsPayload.setClientHandler(payload -> {
            var level = Minecraft.getInstance().level;
            if (level != null && DigitalDimension.LEVEL.equals(level.dimension())) {
                setPhase(payload.phase());
                FairyValleyModels.receive(level, payload.unveiled());
            }
        });
        event.register(DigitalDimension.ID, new FairyValleyEffects());
    }

    private static void setPhase(int next) {
        var level = Minecraft.getInstance().level;
        if (level == null || !DigitalDimension.LEVEL.equals(level.dimension())) return;
        if (phaseLevel == level && ((phase == 1 && next == 2) || (phase == 2 && next == 1))) {
            FairyValleyTransition.start();
        }
        if (phaseLevel != level || next != phase) recoveryTicks = -1;
        phaseLevel = level;
        phase = next;
    }

    static int musicPhase(ClientLevel level) { return phaseLevel == level ? phase : 0; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || !DigitalDimension.LEVEL.equals(level.dimension())) {
            clear();
            return;
        }
        FairyValleyModels.ensureLevel(level);
        previousWarm = warm;
        previousDark = dark;
        previousCityTint = cityTint;
        if (recoveryTicks > 0 && !minecraft.isPaused()) recoveryTicks--;
        float recovery = recoveryTicks < 0 ? 0 : 1F - recoveryTicks / (float) FairyValleyPhases.RESTORATION_TICKS;
        warm = approach(warm, phase == 1 ? 1F : recovery);
        dark = approach(dark, phase == 2 ? 1F - recovery : 0F);
        var camera = minecraft.getCameraEntity();
        boolean city = camera != null && camera.getY() >= 90
                && level.getBiome(camera.blockPosition()).is(FractalCityLayout.BIOME);
        cityTint = approach(cityTint, city ? 1F : 0F);
        if (phase == 2 && recovery < .9F && minecraft.player != null && !minecraft.isPaused())
            FairyValleyDrip.scatter(level, minecraft.player.blockPosition());
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        var camera = event.getCamera();
        float warm = Mth.lerp((float) event.getPartialTick(), previousWarm, FairyValleyEffects.warm);
        float dark = Mth.lerp((float) event.getPartialTick(), previousDark, FairyValleyEffects.dark);
        float city = Mth.lerp((float) event.getPartialTick(), previousCityTint, cityTint);
        if (camera.getFluidInCamera() != FogType.NONE || (warm == 0 && dark == 0 && city == 0)
                || !camera.getEntity().level().dimension().equals(DigitalDimension.LEVEL)) return;
        event.setRed(event.getRed() * (1 + 0.06F * warm - 0.23F * dark - 0.12F * city));
        event.setGreen(event.getGreen() * (1 - 0.14F * warm - 0.60F * dark - 0.04F * city));
        event.setBlue(Mth.clamp(event.getBlue() * (1 - 0.22F * warm - 0.38F * dark + 0.07F * city), 0F, 1F));
    }

    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTick, float skyDarken, float blockFlicker,
            float skyLight, int blockLight, int sky, Vector3f colors) {
        float warm = Mth.lerp(partialTick, previousWarm, FairyValleyEffects.warm);
        float dark = Mth.lerp(partialTick, previousDark, FairyValleyEffects.dark);
        float city = Mth.lerp(partialTick, previousCityTint, cityTint);
        colors.mul(1 + 0.09F * warm - 0.03F * dark - 0.09F * city, 1 + 0.01F * warm - 0.24F * dark - 0.035F * city,
                1 - 0.10F * warm - 0.08F * dark + 0.08F * city);
        WastelandWeatherEffects.lightmap(level, partialTick, sky, colors);
        // Warm the sunlit part of the lightmap. Block-lit rooms retain their normal palette.
        float gift = ZenithSky.blessing(level, partialTick) * sky / 15F;
        if (gift > 0) colors.mul(1 + .17F * gift, 1 + .065F * gift, 1 - .16F * gift);
        // Night vision normalizes the brightest channel after this hook. Leave torches and interiors warm.
        float moon = ZenithSky.moonlight(level, partialTick) * sky / 15F * (1 - blockLight / 15F);
        if (moon > 0) colors.add(.085F * moon, .115F * moon, .155F * moon);
        float red = ZenithSky.crimsonLight(level, partialTick) * sky / 15F * (1 - blockLight / 15F);
        if (red > 0) colors.mul(1,1-.39F*red,1-.30F*red).add(.185F*red,.012F*red,.016F*red);
        float storm = FairyFlowerStormVisuals.ambient(level, partialTick) * sky / 15F;
        colors.mul(1 + .16F * storm, 1 - .24F * storm, 1 - .12F * storm);
    }

    @Override
    public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture,
                                     double camX, double camY, double camZ) {
        WastelandRainRenderer.render(level, ticks, partialTick, lightTexture, camX, camY, camZ);
        return false;
    }

    private static float approach(float current, float target) {
        return current + Mth.clamp(target - current, -FADE_STEP, FADE_STEP);
    }

    private static void clear() {
        phaseLevel = null;
        phase = 0;
        recoveryTicks = -1;
        warm = 0;
        dark = 0;
        previousWarm = 0;
        previousDark = 0;
        cityTint = 0;
        previousCityTint = 0;
        FairyValleyTransition.reset();
        FairyValleyModels.reset();
    }
}
