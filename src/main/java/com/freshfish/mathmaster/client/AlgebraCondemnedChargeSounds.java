package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.AlgebraCondemnedAudio.Cue;
import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Finite, moving windups use existing timestamps and fade when the skill is interrupted. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class AlgebraCondemnedChargeSounds {
    private static final Cue[] CHANNELS = {Cue.ROAR, Cue.CHARGE_WINDUP, Cue.FIREBALL_WINDUP, Cue.SENTENCE_WINDUP};
    private record Channel(UUID boss, Cue cue) {}
    private static final HashMap<Channel, Long> starts = new HashMap<>();
    private static final HashMap<Channel, Windup> playing = new HashMap<>();
    private static ClientLevel watched;
    private AlgebraCondemnedChargeSounds() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (watched != mc.level || mc.player == null) {
            playing.values().forEach(sound -> mc.getSoundManager().stop(sound));
            playing.clear(); starts.clear(); watched = mc.level;
        }
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        var seen = new HashSet<Channel>();
        for (var entity : mc.level.entitiesForRendering()) if (entity instanceof AlgebraCondemnedEntity boss) {
            for (Cue cue : CHANNELS) {
                var channel = new Channel(boss.getUUID(), cue);
                seen.add(channel);
                long stamp = boss.audioStart(cue);
                Long previous = starts.put(channel, stamp);
                if (previous != null && previous == stamp) continue;
                Windup old = playing.remove(channel);
                if (old != null) old.fadeOut = true;
                // Never replay a full swell for someone joining a skill already in progress.
                long age = stamp == Long.MIN_VALUE ? Long.MAX_VALUE : mc.level.getGameTime() - stamp;
                if (age < -2 || age > 3 || !boss.isAlive() || boss.isSilent()) continue;
                var sound = new Windup(boss, cue, stamp);
                playing.put(channel, sound);
                mc.getSoundManager().play(sound);
            }
        }
        starts.keySet().removeIf(channel -> !seen.contains(channel));
        playing.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) return false;
            entry.getValue().fadeOut = true;
            return true;
        });
    }

    private static final class Windup extends AbstractTickableSoundInstance {
        private final AlgebraCondemnedEntity boss;
        private final Cue cue;
        private final long stamp;
        private boolean fadeOut;
        private int fadeTicks;
        Windup(AlgebraCondemnedEntity boss, Cue cue, long stamp) {
            super(cue.sound(), SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
            this.boss = boss; this.cue = cue; this.stamp = stamp;
            volume = cue.volume; pitch = 1; looping = false;
            locate();
        }
        private void locate() { var pos = boss.fireballChest(); x = pos.x; y = pos.y; z = pos.z; }
        @Override public boolean canPlaySound() { return !boss.isSilent(); }
        @Override public void tick() {
            locate();
            if (boss.isRemoved() || !boss.isAlive() || boss.isSilent() || boss.audioStart(cue) != stamp
                    || Minecraft.getInstance().level != boss.level() || Minecraft.getInstance().player == null) fadeOut = true;
            if (fadeOut) {
                volume = cue.volume * Math.max(0, 1 - ++fadeTicks / 4F);
                if (fadeTicks >= 4) stop();
            }
        }
    }
}
