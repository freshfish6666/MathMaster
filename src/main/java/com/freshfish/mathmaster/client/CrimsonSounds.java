package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.init.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Short, non-looping local sounds. The offline preview also reads this score. */
final class CrimsonSounds {
    private record Cue(int tick, Holder<SoundEvent> sound, float pitch) {}
    private static final float GAIN = .72F;
    private static final Cue[] CUES = {
        new Cue(10, ModSounds.CRIMSON_DESCENT, 1F),
        new Cue(140, ModSounds.CRIMSON_TIDE, .955F),
        new Cue(226, ModSounds.CRIMSON_TIDE, 1F),
        new Cue(306, ModSounds.CRIMSON_TIDE, 1.07F),
        new Cue(320, ModSounds.CRIMSON_BOIL, 1F),
        new Cue(395, ModSounds.CRIMSON_LIFT, 1F),
        new Cue(504, ModSounds.CRIMSON_EYES, 1F),
        // A brief silence before the gaze. No queued sounds can spill into the gap on late entry.
        new Cue(650, ModSounds.CRIMSON_STARE, 1F),
        new Cue(740, ModSounds.CRIMSON_HUSH, 1F),
        new Cue(796, ModSounds.CRIMSON_ECHO, 1F)
    };

    private final List<SoundInstance> voices = new ArrayList<>();
    private int next;
    private boolean joined;

    void tick(ClientLevel level, int age) {
        if (level != Minecraft.getInstance().level) {
            stop();
            return;
        }
        // Advance past missed cues on entry. Tolerate at most two ticks of subsequent clock drift.
        while (next < CUES.length && CUES[next].tick() <= age) {
            var cue = CUES[next++];
            if (age - cue.tick() > (joined ? 2 : 0)) continue;
            var manager = Minecraft.getInstance().getSoundManager();
            voices.removeIf(voice -> !manager.isActive(voice));
            var voice = new SimpleSoundInstance(cue.sound().value().getLocation(), SoundSource.WEATHER,
                    GAIN, cue.pitch(), SoundInstance.createUnseededRandom(), false, 0,
                    SoundInstance.Attenuation.NONE, 0, 0, 0, true);
            voices.add(voice);
            manager.play(voice);
        }
        joined = true;
    }

    void stop() {
        var manager = Minecraft.getInstance().getSoundManager();
        voices.forEach(manager::stop);
        voices.clear();
        next = CUES.length;
    }
}
