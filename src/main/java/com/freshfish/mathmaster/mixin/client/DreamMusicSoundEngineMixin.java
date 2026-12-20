package com.freshfish.mathmaster.mixin.client;
import com.freshfish.mathmaster.client.ZenosDreamMusicController;
import com.google.common.collect.Multimap;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundEngineExecutor;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SoundEngine.class)
public abstract class DreamMusicSoundEngineMixin {
    @Shadow @Final private Map<SoundInstance,ChannelAccess.ChannelHandle> instanceToChannel;
    @Shadow @Final private Multimap<SoundSource,SoundInstance> instanceBySource;
    @Shadow @Final private List<TickableSoundInstance> tickingSounds;
    @Shadow @Final private Map<SoundInstance,Integer> soundDeleteTime;
    @Shadow @Final private ChannelAccess channelAccess;
    @Shadow @Final private SoundEngineExecutor executor;
    @WrapMethod(method="stopAll")
    private void mathmaster$preserveFinishVoice(Operation<Void> original) {
        SoundInstance keep=null;
        for(var sound:instanceToChannel.keySet())if(ZenosDreamMusicController.keepOnTransfer(sound)){keep=sound;break;}
        if(keep==null){original.call();return;}
        executor.flush(); // Finish audio-thread channel iteration before detaching its identity-set entry.
        var channels=((DreamMusicChannelsAccess)channelAccess).mathmaster$channels();
        var candidate=instanceToChannel.get(keep);
        if(candidate==null||candidate.isStopped()||!channels.contains(candidate)){original.call();return;}
        // Detach exactly this channel while vanilla stops/releases every other channel and queue.
        var handle=instanceToChannel.remove(keep);var expiry=soundDeleteTime.remove(keep);
        boolean ticking=tickingSounds.remove(keep);instanceBySource.remove(keep.getSource(),keep);
        channels.remove(handle);
        try {original.call();}
        finally {
            channels.add(handle);instanceToChannel.put(keep,handle);instanceBySource.put(keep.getSource(),keep);
            if(expiry!=null)soundDeleteTime.put(keep,expiry);
            if(ticking)tickingSounds.add((TickableSoundInstance)keep);
        }
    }
}
