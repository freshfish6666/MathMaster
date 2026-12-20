package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.ZenosDream;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.network.ZenosDreamMusicPayload;
import com.freshfish.mathmaster.ritual.ZenosDreamMusicSequence;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;

@EventBusSubscriber(modid=MathMaster.MODID,value=Dist.CLIENT)
public final class ZenosDreamMusicController {
    private static final ZenosDreamMusicSequence SEQUENCE=sequence(false), PARKOUR=sequence(true);
    private static boolean wanted, wantedParkour;
    private static ClientLevel watchedLevel;
    private static long lastNanos;
    private static boolean keepingTransfer, switching;
    private ZenosDreamMusicController() {}
    public static boolean ownsMusic() { return SEQUENCE.running() || PARKOUR.running(); }
    public static void accept(ZenosDreamMusicPayload payload) { wanted=payload.playing(); }
    public static void acceptParkour(boolean playing) { wantedParkour=playing; }
    public static void exit(com.freshfish.mathmaster.network.ZenosDreamExitMusicPayload payload) {
        if(payload.exiting())PARKOUR.fadeOut(3);else PARKOUR.cancelFade();
    }
    public static boolean keepOnTransfer(net.minecraft.client.resources.sounds.SoundInstance sound) {
        return keepingTransfer&&PARKOUR.releasing()&&sound instanceof Voice voice&&PARKOUR.owns(voice);
    }
    public static void switchingLevel(Runnable action) {
        var mc=Minecraft.getInstance();boolean previous=keepingTransfer;
        boolean oldSwitch=switching;
        switching=PARKOUR.releasing()&&mc.level!=null&&ZenosDream.isDream(mc.level)&&mc.getConnection()!=null;
        try {action.run();}finally{switching=oldSwitch;keepingTransfer=previous;}
    }
    public static void stoppingLevelSounds(Runnable action) {
        boolean previous=keepingTransfer;keepingTransfer=switching&&PARKOUR.releasing();
        try {action.run();}finally{keepingTransfer=previous;}
    }
    private static ZenosDreamMusicSequence sequence(boolean parkour) {
        return new ZenosDreamMusicSequence(()->{
            var voice=new Voice(parkour);Minecraft.getInstance().getSoundManager().play(voice);return voice;
        });
    }
    private static void reset() { SEQUENCE.reset();PARKOUR.reset(); }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();long now=System.nanoTime();
        double dt=lastNanos==0?0:(now-lastNanos)/1_000_000_000.0;lastNanos=now;
        if(mc.level!=watchedLevel) {SEQUENCE.reset();if(!PARKOUR.releasing())PARKOUR.reset();watchedLevel=mc.level;}
        if(PARKOUR.releasing()&&mc.level!=null&&mc.player!=null&&mc.player.isAlive()) {
            if(mc.options.getSoundSourceVolume(SoundSource.MUSIC)==0||mc.options.getSoundSourceVolume(SoundSource.MASTER)==0)reset();
            else if(!mc.isPaused()){SEQUENCE.reset();PARKOUR.tick(false,dt);}
            return;
        }
        if(mc.level==null || mc.player==null || !ZenosDream.isDream(mc.level) || !mc.player.isAlive()) {
            // Keep the last server phase through transient dimension/player loading; logout clears it.
            reset();return;
        }
        if(mc.options.getSoundSourceVolume(SoundSource.MUSIC)==0 || mc.options.getSoundSourceVolume(SoundSource.MASTER)==0) {
            reset();return;
        }
        if(mc.isPaused())return;
        boolean running=SEQUENCE.running()||PARKOUR.running();
        boolean available=!GeometryHolderMusicController.ownsMusic()&&!AlgebraCondemnedMusicController.ownsMusic()
                && !FourMusicController.ownsMusic();
        SEQUENCE.tick(wanted&&!wantedParkour&&available,dt);
        PARKOUR.tick(wantedParkour&&available&&!SEQUENCE.running(),dt);
        if(!running&&(SEQUENCE.running()||PARKOUR.running()))mc.getMusicManager().stopPlaying();
    }
    @SubscribeEvent public static void select(SelectMusicEvent event) { if(SEQUENCE.running()||PARKOUR.running())event.setMusic(null); }
    @SubscribeEvent public static void started(PlayStreamingSourceEvent event) { if(event.getSound() instanceof Voice voice)voice.started=true; }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();wanted=false;wantedParkour=false;watchedLevel=null;lastNanos=0;
    }
    private static final class Voice extends AbstractTickableSoundInstance implements ZenosDreamMusicSequence.Audio {
        private volatile boolean started;
        Voice(boolean parkour) {
            super((parkour?ModSounds.ZENOS_DREAM_PARKOUR:ModSounds.ZENOS_DREAM_ENCOUNTER).get(),SoundSource.MUSIC,RandomSource.create());
            relative=true;attenuation=Attenuation.NONE;volume=0;looping=true;delay=0;
        }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() {}
        @Override public boolean started() { return started; }
        @Override public boolean playing() { return !isStopped()&&Minecraft.getInstance().getSoundManager().isActive(this); }
        @Override public void volume(float value) { volume=value; }
        @Override public void cancel() { stop();Minecraft.getInstance().getSoundManager().stop(this); }
    }
}
