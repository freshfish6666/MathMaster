package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourTransformation;
import com.freshfish.mathmaster.init.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FourMusicController {
    private static final double RANGE_SQ = 32 * 32;
    private static final FourMusicSequence SEQUENCE = new FourMusicSequence(phase -> {
        var sound = new Loop(phase);
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    });
    private static ClientLevel watchedLevel;
    private static FourEntity watchedBoss;
    private static long lastNanos;
    private static int scanDelay;

    private FourMusicController() {}

    public static boolean ownsMusic() { return SEQUENCE.running(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        double seconds = lastNanos == 0 ? 0 : (now - lastNanos) / 1_000_000_000.0;
        lastNanos = now;
        if (mc.level == null || mc.level != watchedLevel || mc.player == null || !mc.player.isAlive()
                || mc.options.getSoundSourceVolume(SoundSource.MUSIC) == 0
                || mc.options.getSoundSourceVolume(SoundSource.MASTER) == 0
                || GeometryHolderMusicController.ownsMusic() || AlgebraCondemnedMusicController.ownsMusic()) {
            SEQUENCE.reset();
            watchedBoss = null;
            watchedLevel = mc.level;
            scanDelay = 0;
            return;
        }
        if (mc.isPaused()) return;
        if (watchedBoss == null || !watchedBoss.isFighting() || watchedBoss.distanceToSqr(mc.player) > RANGE_SQ) {
            watchedBoss = null;
            if (scanDelay-- <= 0) {
                scanDelay = 4;
                double nearest = RANGE_SQ;
                for (var entity : mc.level.entitiesForRendering()) {
                    if (!(entity instanceof FourEntity boss) || !boss.isFighting()) continue;
                    double distance = boss.distanceToSqr(mc.player);
                    if (distance > nearest) continue;
                    watchedBoss = boss;
                    nearest = distance;
                }
            }
        } else scanDelay = 0;
        int phase = watchedBoss == null ? 0 : watchedBoss.isArmedForm() ? 2 : 1;
        boolean wasPlaying = SEQUENCE.running();
        SEQUENCE.tick(phase, watchedBoss == null ? 1F : transitionGain(watchedBoss), seconds);
        if (!wasPlaying && SEQUENCE.running()) mc.getMusicManager().stopPlaying();
    }

    private static float transitionGain(FourEntity boss) {
        int stage = boss.transformationStage();
        if (stage == FourTransformation.COLUMN) {
            float t = Mth.clamp((boss.transformationAge() - (FourTransformation.COLUMN_TICKS - 28)) / 28F, 0F, 1F);
            return Mth.lerp(t, 1F, .40F);
        }
        if (stage == FourTransformation.REVEAL) return .40F;
        return 1F;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void selectMusic(SelectMusicEvent event) {
        if (SEQUENCE.running()) event.overrideMusic(null);
    }

    @SubscribeEvent
    public static void started(PlayStreamingSourceEvent event) {
        if (event.getSound() instanceof Loop sound) sound.started = true;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        SEQUENCE.reset();
        watchedBoss = null;
        watchedLevel = null;
        lastNanos = 0;
        scanDelay = 0;
    }

    private static final class Loop extends AbstractTickableSoundInstance implements FourMusicSequence.Audio {
        private volatile boolean started;

        Loop(int phase) {
            super((phase == 2 ? ModSounds.FOUR_MUSIC_TWO : ModSounds.FOUR_MUSIC_ONE).get(),
                    SoundSource.MUSIC, RandomSource.create());
            relative = true;
            attenuation = Attenuation.NONE;
            looping = true;
            volume = 0F;
        }

        @Override public void tick() {}
        @Override public boolean canStartSilent() { return true; }
        @Override public boolean started() { return started; }
        @Override public boolean playing() {
            return !isStopped() && Minecraft.getInstance().getSoundManager().isActive(this);
        }
        @Override public void volume(float value) { volume = value; }
        @Override public void cancel() {
            stop();
            Minecraft.getInstance().getSoundManager().stop(this);
        }
    }
}
