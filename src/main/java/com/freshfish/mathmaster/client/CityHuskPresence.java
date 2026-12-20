package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.entity.CityHusk;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.network.CityHuskCuePayload;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class CityHuskPresence {
    private static final double DURATION = 9;
    private static final int EDGE_SEGMENTS = 48;
    private static final int EDGE_RINGS = 10;
    private static ClientLevel level;
    private static LocalPlayer player;
    private static BlockPos city;
    private static final List<SoundInstance> sounds = new ArrayList<>();
    private static long tremorAt = -1;
    private static float tremorStrength;
    private static int heartbeatDelay;
    private static float pressure, previousPressure;

    private CityHuskPresence() {}

    private static boolean inside(Minecraft mc) {
        return city != null && mc.level == level && mc.player == player && player.isAlive()
                && !player.isCreative() && !player.isSpectator()
                && FractalCityLayout.containsCity(city, player.blockPosition());
    }

    private static boolean updateCity(Minecraft mc) {
        if (inside(mc)) return true;
        if (city != null) {
            sounds.forEach(sound -> mc.getSoundManager().stop(sound));
            sounds.clear();
            heartbeatDelay = 0;
            tremorAt = -1;
            pressure = previousPressure = 0;
            city = null;
        }
        level = mc.level;
        player = mc.player;
        if (level == null || !level.dimension().equals(DigitalDimension.LEVEL) || player == null
                || !player.isAlive() || player.isCreative() || player.isSpectator()) return false;
        var origin = FractalCityLayout.cityOrigin(player.chunkPosition());
        if (!FractalCityLayout.containsCity(origin, player.blockPosition())) return false;
        city = origin;
        return true;
    }

    public static void cue(CityHuskCuePayload cue) {
        if (!updateCity(Minecraft.getInstance())) return;
        BlockPos center = cue.center();
        if (!city.equals(FractalCityLayout.cityOrigin(new ChunkPos(center)))) return;
        switch (cue.stage()) {
            case 3 -> echo(center, SoundEvents.ANVIL_LAND, .32F, .52F);
            case 6 -> {
                tremor(.28F);
                echo(center, ModSounds.CITY_HUSK_GROWL.get(), .56F, .82F);
            }
            case 8 -> play(SimpleSoundInstance.forUI(ModSounds.CITY_HUSK_HEARTBEAT.get(), .78F, .96F));
            case 9 -> {
                echo(center, SoundEvents.DEEPSLATE_BREAK, .78F, .57F);
                echo(center, SoundEvents.CHAIN_BREAK, .52F, .65F);
            }
            case 10 -> {
                tremor(.48F);
                echo(center, ModSounds.CITY_HUSK_ROAR.get(), 1, .96F);
            }
            case 19 -> {
                tremor(.82F);
                echo(center, ModSounds.CITY_HUSK_ROAR.get(), 1.4F, .79F);
            }
        }
    }

    private static void tremor(float strength) {
        tremorAt = level.getGameTime();
        tremorStrength = strength;
    }

    private static void echo(BlockPos center, SoundEvent sound, float volume, float pitch) {
        // Keep the direction of the plaza without cutting off the cue at vanilla's sound radius.
        play(new SimpleSoundInstance(sound.getLocation(), SoundSource.HOSTILE, volume, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE,
                center.getX(), center.getY() + 1.8, center.getZ(), false));
    }

    private static void play(SoundInstance sound) {
        Minecraft.getInstance().getSoundManager().play(sound);
        sounds.add(sound);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (!updateCity(minecraft) || minecraft.isPaused()) return;
        if (CityHuskCinematic.active()) {
            sounds.forEach(sound -> minecraft.getSoundManager().stop(sound));
            sounds.clear();
            heartbeatDelay = 0;
            tremorAt = -1;
            pressure = previousPressure = 0;
            return;
        }
        if (!sounds.isEmpty()) {
            sounds.removeIf(sound -> !minecraft.getSoundManager().isActive(sound));
        }

        double nearest = CityHuskProximity.PRESENCE_RANGE;
        for (var entity : level.entitiesForRendering()) {
            if (entity instanceof CityHusk husk && husk.isAlive() && !husk.isScattered() && husk.wakingTicks() < 0
                    && FractalCityLayout.containsCity(city, husk.blockPosition())) {
                nearest = Math.min(nearest, husk.distanceTo(player));
            }
        }
        float target = CityHuskProximity.pressure(nearest);
        previousPressure = pressure;
        pressure = Mth.lerp(target > pressure ? .28F : .20F, pressure, target);

        if (heartbeatDelay > 0) heartbeatDelay--;
        if (target > 0 && heartbeatDelay == 0) {
            // Play the first double beat as soon as the player enters the range.
            play(SimpleSoundInstance.forUI(ModSounds.CITY_HUSK_HEARTBEAT.get(),
                    CityHuskProximity.heartbeatPitch(target), CityHuskProximity.heartbeatVolume(target)));
            heartbeatDelay = CityHuskProximity.heartbeatInterval(target);
        } else if (target == 0) {
            heartbeatDelay = Math.min(heartbeatDelay, 8);
        }
    }

    @SubscribeEvent
    public static void edges(RenderGuiEvent.Pre event) {
        var minecraft = Minecraft.getInstance();
        if (!inside(minecraft)) return;
        float eased = Mth.lerp(event.getPartialTick().getGameTimeDeltaPartialTick(false), previousPressure, pressure);
        double scale = minecraft.options.screenEffectScale().get();
        if (eased < .008F || scale <= 0) return;
        var gui = event.getGuiGraphics();
        var type = RenderType.guiOverlay();
        var buffer = gui.bufferSource().getBuffer(type);
        var matrix = gui.pose().last().pose();
        float cx = gui.guiWidth() * .5F, cy = gui.guiHeight() * .5F;
        float inner = CityHuskProximity.innerRadius(eased);
        // The outer ring extends past all four corners at every aspect ratio.
        for (int ring = 0; ring < EDGE_RINGS; ring++) {
            float r0 = Mth.lerp((float) ring / EDGE_RINGS, inner, 1.45F);
            float r1 = Mth.lerp((float) (ring + 1) / EDGE_RINGS, inner, 1.45F);
            int color0 = Math.round(CityHuskProximity.edgeOpacity(eased, r0) * (float) scale * 255) << 24;
            int color1 = Math.round(CityHuskProximity.edgeOpacity(eased, r1) * (float) scale * 255) << 24;
            for (int point = 0; point < EDGE_SEGMENTS; point++) {
                float a = Mth.TWO_PI * point / EDGE_SEGMENTS, b = Mth.TWO_PI * (point + 1) / EDGE_SEGMENTS;
                float ax = cx * Mth.cos(a), ay = cy * Mth.sin(a);
                float bx = cx * Mth.cos(b), by = cy * Mth.sin(b);
                // Match GuiGraphics.fill winding. GUI projection flips Y and guiOverlay culls back faces.
                buffer.addVertex(matrix, cx + ax * r0, cy + ay * r0, 0).setColor(color0);
                buffer.addVertex(matrix, cx + bx * r0, cy + by * r0, 0).setColor(color0);
                buffer.addVertex(matrix, cx + bx * r1, cy + by * r1, 0).setColor(color1);
                buffer.addVertex(matrix, cx + ax * r1, cy + ay * r1, 0).setColor(color1);
            }
        }
        gui.bufferSource().endBatch(type);
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var minecraft = Minecraft.getInstance();
        if (!inside(minecraft) || CityHuskCinematic.active() || event.getCamera().getEntity() != player) return;
        double scale = minecraft.options.screenEffectScale().get();
        if (scale <= 0) return;
        double time = minecraft.level.getGameTime() + event.getPartialTick();
        double amplitude = 0, elapsed = 0;
        if (tremorAt >= 0 && time >= tremorAt && time - tremorAt < DURATION) {
            elapsed = time - tremorAt;
            double remaining = 1 - elapsed / DURATION;
            amplitude = tremorStrength * remaining * remaining;
        }
        for (var entity : minecraft.level.getEntitiesOfClass(CityHusk.class,
                minecraft.player.getBoundingBox().inflate(CityHusk.FOOTFALL_RANGE), CityHusk::isAlive)) {
            if (!FractalCityLayout.containsCity(city, entity.blockPosition())) continue;
            double age = time - entity.lastFootfall();
            double distance = entity.distanceTo(minecraft.player);
            if (entity.lastFootfall() < 0 || age < 0 || age >= DURATION || distance >= CityHusk.FOOTFALL_RANGE) continue;
            double remaining = 1 - age / DURATION;
            double impulse = Math.pow(1 - distance / CityHusk.FOOTFALL_RANGE, 1.45) * remaining * remaining;
            if (impulse > amplitude) {
                amplitude = impulse;
                elapsed = age;
            }
        }
        if (amplitude <= 0) return;
        float pulse = (float)(amplitude * scale);
        event.setPitch(event.getPitch() + pulse * (float)Math.sin(elapsed * 1.65) * 6.8F);
        event.setRoll(event.getRoll() + pulse * (float)Math.sin(elapsed * 1.91) * 4.5F);
        event.setYaw(event.getYaw() + pulse * (float)Math.sin(elapsed * 1.18) * 1.5F);
    }
}
