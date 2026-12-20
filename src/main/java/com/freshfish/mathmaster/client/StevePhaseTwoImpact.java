package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModSounds;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class StevePhaseTwoImpact {
    private static final int WHITE_HOLD_MS = 100;
    private static final int WHITE_FADE_MS = 350;
    private static final int MUSIC_DUCK_MS = 520;

    private static ClientLevel level;
    private static long startedAt;

    private StevePhaseTwoImpact() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "steve_phase_two_flash"),
                StevePhaseTwoImpact::render);
    }

    public static void start() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || (mc.level == level && age() < WHITE_HOLD_MS)) {
            return;
        }
        level = mc.level;
        startedAt = Util.getMillis();
        mc.getSoundManager().play(new SimpleSoundInstance(ModSounds.STEVE_PHASE_TWO_IMPACT.get().getLocation(),
                SoundSource.HOSTILE, .90F, 1F, RandomSource.create(), false, 0,
                SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    static float musicGain() {
        float recovery = Mth.clamp((age() - 85) / (float) (MUSIC_DUCK_MS - 85), 0, 1);
        return .30F + .70F * recovery * recovery * (3 - 2 * recovery);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        level = null;
    }

    private static long age() {
        var mc = Minecraft.getInstance();
        if (level != mc.level) {
            level = null;
        }
        return level != null && mc.player != null && mc.player.isAlive()
                ? Util.getMillis() - startedAt : MUSIC_DUCK_MS;
    }

    private static void render(GuiGraphics graphics, DeltaTracker time) {
        float fade = Mth.clamp((age() - WHITE_HOLD_MS) / (float) WHITE_FADE_MS, 0, 1);
        if (fade < 1) {
            float opacity = (1 - fade) * (1 - fade);
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), ((int) (255 * opacity) << 24) | 0xFFFFFF);
        }
    }
}
