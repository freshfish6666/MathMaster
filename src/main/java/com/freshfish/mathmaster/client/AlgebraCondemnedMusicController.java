package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.ritual.AlgebraCondemnedMusicSequence;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

@EventBusSubscriber(modid=MathMaster.MODID,value=Dist.CLIENT)
public final class AlgebraCondemnedMusicController {
    private static final AlgebraCondemnedMusicSequence sequence=new AlgebraCondemnedMusicSequence(track -> {
        var sound=new BossMusic(track);
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }, () -> java.util.concurrent.ThreadLocalRandom.current().nextBoolean() ? 3 : 4);
    private static ClientLevel watchedLevel;
    private static AlgebraCondemnedEntity watchedBoss;
    private static long lastNanos;
    private static int scanDelay;
    private AlgebraCondemnedMusicController() {}
    public static boolean ownsMusic() { return sequence.running(); }

    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        long now=System.nanoTime();
        double dt=lastNanos==0 ? 0 : (now-lastNanos)/1_000_000_000.0;
        lastNanos=now;
        if(mc.level==null || mc.level!=watchedLevel || mc.player==null || !mc.player.isAlive()
                || mc.options.getSoundSourceVolume(SoundSource.MUSIC)==0 || mc.options.getSoundSourceVolume(SoundSource.MASTER)==0) {
            sequence.reset();watchedBoss=null;watchedLevel=mc.level;scanDelay=0;return;
        }
        if(GeometryHolderMusicController.ownsMusic()) { sequence.reset();watchedBoss=null;scanDelay=0;return; }
        if(mc.isPaused()) return;
        boolean inRange=watchedBoss!=null && watchedBoss.distanceToSqr(mc.player)<=48*48;
        boolean defeated=watchedBoss!=null && watchedBoss.clientDeathConfirmed() && inRange;
        if((watchedBoss==null || watchedBoss.isRemoved() || !watchedBoss.isAlive() || !inRange) && scanDelay-- <= 0) {
            scanDelay=4;
            AlgebraCondemnedEntity nearest=null;
            double distance=48*48;
            for(var entity:mc.level.entitiesForRendering()) if(entity instanceof AlgebraCondemnedEntity boss && boss.isAlive() && !boss.isRemoved()) {
                double candidate=boss.distanceToSqr(mc.player);
                if(candidate<=distance) {nearest=boss;distance=candidate;}
            }
            if(nearest!=null) {watchedBoss=nearest;inRange=true;defeated=false;scanDelay=0;}
        }
        boolean active=watchedBoss!=null && !watchedBoss.isRemoved() && watchedBoss.isAlive() && inRange;
        boolean wasPlaying=sequence.running();
        float duck=active && watchedBoss.isRoaring() ? .45F : active && watchedBoss.isChargingSentenceServed() ? .7F : 1F;
        sequence.tick(active ? (watchedBoss.isThirdPhase() ? 3 : watchedBoss.isSecondPhase() ? 2 : 1) : 0,defeated,inRange,dt,duck);
        if(sequence.running()) {
            mc.getMusicManager().stopPlaying();
            if(!wasPlaying) {
                // Stop vanilla music already queued outside MusicManager without stopping our MUSIC stream.
                for(var id:BuiltInRegistries.SOUND_EVENT.keySet())
                    if(id.getNamespace().equals("minecraft") && id.getPath().startsWith("music."))
                        mc.getSoundManager().stop(id,SoundSource.MUSIC);
            }
        }
        if(!sequence.running() && !active) watchedBoss=null;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST, receiveCanceled=true)
    public static void select(SelectMusicEvent event) {
        if(sequence.running()) event.overrideMusic(null);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void vanillaMusic(PlaySoundEvent event) {
        var sound=event.getSound();
        // Includes combat fade-out and the defeat ending because they still own the sequence.
        if(sequence.running() && sound!=null && sound.getSource()==SoundSource.MUSIC
                && sound.getLocation().getNamespace().equals("minecraft")) event.setSound(null);
    }
    @SubscribeEvent public static void started(PlayStreamingSourceEvent event) {
        if(event.getSound() instanceof BossMusic sound) sound.started=true;
    }
    private static final class BossMusic extends AbstractTickableSoundInstance implements AlgebraCondemnedMusicSequence.Audio {
        private volatile boolean started;
        private double elapsed;
        BossMusic(int track) {
            super(switch(track) {case 1 -> ModSounds.ALGEBRA_MUSIC_1.get();case 2 -> ModSounds.ALGEBRA_MUSIC_2.get();
                case 3 -> ModSounds.ALGEBRA_MUSIC_3.get();case 4 -> ModSounds.ALGEBRA_MUSIC_4.get();
                case 5 -> ModSounds.ALGEBRA_ENDING_1.get();case 6 -> ModSounds.ALGEBRA_ENDING_2.get();
                case 7 -> ModSounds.ALGEBRA_ENDING_3.get();case 8 -> ModSounds.ALGEBRA_ENDING_4.get();default -> throw new IllegalArgumentException();},
                SoundSource.MUSIC,RandomSource.create());
            relative=true;attenuation=Attenuation.NONE;volume=0;looping=false;
        }
        @Override public boolean canStartSilent() {return true;}
        @Override public void tick() {}
        @Override public boolean playing() {return !isStopped() && Minecraft.getInstance().getSoundManager().isActive(this);}
        @Override public boolean started() {return started;}
        @Override public double seconds() {return elapsed;}
        @Override public void advance(double seconds) {if(started) elapsed+=seconds;}
        @Override public void volume(float value) {volume=value;}
        @Override public void cancel() {stop();Minecraft.getInstance().getSoundManager().stop(this);}
    }
}
