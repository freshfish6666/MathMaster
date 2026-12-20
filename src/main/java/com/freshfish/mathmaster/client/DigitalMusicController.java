package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.client.DigitalMusicPlaylist.Track;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.DigitalMusicArea;
import com.freshfish.mathmaster.entity.QAltarRitualEntity;
import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.entity.StevePhaseTransition;
import com.freshfish.mathmaster.init.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class DigitalMusicController {
    private static final DigitalMusicPlaylist PLAYLIST = new DigitalMusicPlaylist(RandomSource.create()::nextInt);
    private static final DigitalMusicMix MIX = new DigitalMusicMix(track -> {
        var voice = new RegionVoice(track);
        Minecraft.getInstance().getSoundManager().play(voice);
        return voice;
    });
    private static ClientLevel watchedLevel;
    private static ClientLevel areaLevel;
    private static DigitalMusicArea area;
    private static AmbientVoice ambient;
    private static ResourceLocation lastVanillaFile;
    private static long lastNanos;
    private static float forestGain = 1;

    private DigitalMusicController() {}

    static DigitalMusicArea currentArea() {
        return areaLevel == Minecraft.getInstance().level ? area : null;
    }

    public static void acceptArea(DigitalMusicArea next) {
        var level = Minecraft.getInstance().level;
        if (level != null && DigitalDimension.LEVEL.equals(level.dimension())) {
            areaLevel = level;
            area = next;
        }
    }

    public static SimpleSoundInstance createAmbientVoice(SoundEvent sound) {
        return new AmbientVoice(sound);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        long now = System.nanoTime();
        double elapsed = lastNanos == 0 ? 0 : (now - lastNanos) / 1_000_000_000.0;
        lastNanos = now;
        if (level != watchedLevel) {
            reset();
            watchedLevel = level;
            if (level != areaLevel) {
                area = null;
                areaLevel = null;
            }
        }
        if (level == null || mc.player == null || !mc.player.isAlive()
                || mc.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0
                || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0
                || AlgebraCondemnedMusicController.ownsMusic() || GeometryHolderMusicController.ownsMusic()
                || FourMusicController.ownsMusic() || NAltarMusicController.ownsMusic()
                || ZenosDreamMusicController.ownsMusic() || CityHuskCinematic.active()) {
            reset();
            return;
        }
        if (mc.isPaused()) return;

        double range = StevePhaseTransition.AUDIENCE_RANGE;
        boolean steve = !level.getEntitiesOfClass(SteveEntity.class, mc.player.getBoundingBox().inflate(range),
                boss -> boss.isAlive() && boss.distanceToSqr(mc.player) <= range * range
                        && (boss.isPhaseTwo() || boss.phaseTransitionAge(0) >= StevePhaseTransition.GEAR_RELEASE)).isEmpty();
        boolean digital = DigitalDimension.LEVEL.equals(level.dimension());
        boolean finished = MIX.retireFinished(PLAYLIST.requested());
        var track = digital ? PLAYLIST.tick(areaLevel == level ? area : null, FairyValleyEffects.musicPhase(level), finished) : null;
        // The encounter has exact city bounds. The ordinary region can lag behind by several seconds.
        if (digital && CityHuntClient.hunting()) track = Track.CITY_HUNT;
        boolean awakening = digital && track == Track.FRACTURED_AXIOM && !level.getEntitiesOfClass(
                QAltarRitualEntity.class, mc.player.getBoundingBox().inflate(32),
                ritual -> ritual.distanceToSqr(mc.player) <= 32 * 32).isEmpty();
        forestGain = net.minecraft.util.Mth.approach(forestGain, awakening ? 0 : 1, (float) elapsed / 1.5F);
        MIX.tick(steve ? Track.STEVE_PHASE_TWO : track, elapsed);
        if (ambient != null) ambient.gain(MIX.ambientGain() * CourtClient.musicGain() * ZenithSky.musicGain());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void selectMusic(SelectMusicEvent event) {
        ambient = event.getPlayingMusic() instanceof AmbientVoice voice ? voice : null;
        if (CityHuskCinematic.active()) {
            event.overrideMusic(null);
            return;
        }
        if ((!MIX.running() && !PLAYLIST.controlsMusic()) || event.getMusic() == null) return;
        if (ambient == null || ambient.gain() <= .005F
                || !Minecraft.getInstance().getSoundManager().isActive(ambient)) {
            event.overrideMusic(null);
            return;
        }
        // Keep the outgoing native track alive until its volume reaches zero.
        Music selected = event.getMusic();
        if (selected.replaceCurrentMusic()) {
            event.setMusic(new Music(selected.getEvent(), selected.getMinDelay(), selected.getMaxDelay(), false));
        }
    }

    @SubscribeEvent
    public static void started(PlayStreamingSourceEvent event) {
        if (event.getSound() instanceof RegionVoice voice) voice.started = true;
    }

    @SubscribeEvent
    public static void startedStatic(PlaySoundSourceEvent event) {
        if (event.getSound() instanceof RegionVoice voice) voice.started = true;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
        watchedLevel = null;
        areaLevel = null;
        area = null;
        ambient = null;
        lastVanillaFile = null;
        lastNanos = 0;
    }

    private static void reset() {
        forestGain = 1;
        MIX.reset();
        PLAYLIST.reset();
        if (ambient != null) ambient.gain(1);
    }

    private static SoundEvent sound(Track track) {
        return switch (track) {
            case FAIRYTALE -> ModSounds.FAIRY_VALLEY_FAIRYTALE.get();
            case REVERSE -> ModSounds.FAIRY_VALLEY_REVERSE.get();
            case BARREN_PLAIN -> ModSounds.DIGITAL_BARREN_PLAIN.get();
            case INVERTED_CITY -> ModSounds.DIGITAL_INVERTED_CITY.get();
            case CITY_HUNT -> ModSounds.DIGITAL_CITY_HUNT.get();
            case PASTORAL_TO_SCAFFOLD -> ModSounds.DIGITAL_PASTORAL_TO_SCAFFOLD.get();
            case PRESSURE -> ModSounds.DIGITAL_PRESSURE.get();
            case PRAYER -> ModSounds.DIGITAL_PRAYER.get();
            case FRACTURED_AXIOM -> ModSounds.DIGITAL_FRACTURED_AXIOM.get();
            case STEVE_PHASE_TWO -> ModSounds.STEVE_PHASE_TWO_MUSIC.get();
            case GAME -> SoundEvents.MUSIC_GAME.value();
            case DESERT -> SoundEvents.MUSIC_BIOME_DESERT.value();
            case END -> SoundEvents.MUSIC_END.value();
            case MEADOW -> SoundEvents.MUSIC_BIOME_MEADOW.value();
            case UNDERWATER -> SoundEvents.MUSIC_UNDER_WATER.value();
            case DRIPSTONE_CAVES -> SoundEvents.MUSIC_BIOME_DRIPSTONE_CAVES.value();
            case DEEP_DARK -> SoundEvents.MUSIC_BIOME_DEEP_DARK.value();
            case OLD_GROWTH_TAIGA -> SoundEvents.MUSIC_BIOME_OLD_GROWTH_TAIGA.value();
        };
    }

    private static final class AmbientVoice extends SimpleSoundInstance implements TickableSoundInstance {
        AmbientVoice(SoundEvent sound) {
            super(sound.getLocation(), SoundSource.MUSIC, 1, 1, RandomSource.create(),
                    false, 0, Attenuation.NONE, 0, 0, 0, true);
        }

        void gain(float gain) { volume = gain; }
        float gain() { return volume; }
        @Override public void tick() {}
        @Override public boolean isStopped() { return false; }
    }

    private static final class RegionVoice extends AbstractTickableSoundInstance implements DigitalMusicMix.Audio {
        private final Track track;
        private volatile boolean started;

        RegionVoice(Track track) {
            super(sound(track), SoundSource.MUSIC, RandomSource.create());
            this.track = track;
            relative = true;
            attenuation = Attenuation.NONE;
            looping = track.loops();
            volume = 0;
        }

        @Override public WeighedSoundEvents resolve(SoundManager manager) {
            var event = super.resolve(manager);
            if (track.vanilla() && event != null && sound != SoundManager.EMPTY_SOUND) {
                for (int attempt = 0; attempt < 3 && sound.getLocation().equals(lastVanillaFile); attempt++) {
                    sound = event.getSound(random);
                }
                lastVanillaFile = sound.getLocation();
            }
            return event;
        }

        @Override public void tick() {}
        @Override public boolean canStartSilent() { return true; }
        @Override public boolean started() { return started; }
        @Override public boolean playing() {
            return !isStopped() && Minecraft.getInstance().getSoundManager().isActive(this);
        }
        @Override public void volume(float gain) {
            float impact = track == Track.STEVE_PHASE_TWO ? StevePhaseTwoImpact.musicGain() : 1F;
            if (track == Track.FRACTURED_AXIOM) gain *= forestGain;
            if (track != Track.STEVE_PHASE_TWO) gain *= CourtClient.musicGain() * ZenithSky.musicGain();
            volume = gain * impact * SteveAbsorptionOverlay.musicGain();
        }
        @Override public void cancel() {
            stop();
            Minecraft.getInstance().getSoundManager().stop(this);
        }
    }
}
