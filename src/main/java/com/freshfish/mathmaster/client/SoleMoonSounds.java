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

/** One local set of short, non-looping cues per sky event. Only its own voices are stopped. */
final class SoleMoonSounds {
    private final List<SoundInstance> voices = new ArrayList<>();
    private int last = -1;
    private int next;

    void tick(ClientLevel level, int age) {
        if (level != Minecraft.getInstance().level) {
            stop();
            return;
        }
        if (age <= last) return;
        int finalBite = SoleMotion.bite(SoleMotion.COUNT - 1);
        if (last < finalBite && age >= finalBite) stop();
        cue(age, 4, ModSounds.SOLE_RISE, 1);
        // Four ticks of suction precede each contact. The intervals shorten as the moons spiral in.
        while (next < SoleMotion.COUNT - 1 && age >= SoleMotion.bite(next) - 4) {
            float pitch = next == SoleMotion.COUNT - 2 ? 1.20F : 1.20F - next * .022F + (next * 2 % 5) * .04F;
            cue(age, SoleMotion.bite(next) - 4, ModSounds.SOLE_SWALLOW, pitch);
            next++;
        }
        if (age < finalBite) cue(age, finalBite - 6, ModSounds.SOLE_HUSH, 1);
        cue(age, 486, ModSounds.SOLE_FISSURE, 1);
        cue(age, 530, ModSounds.SOLE_TEETH, 1);
        cue(age, 558, ModSounds.SOLE_GAZE, 1);
        cue(age, 670, ModSounds.SOLE_SNAP, 1);
        last = age;
    }

    private void cue(int age, int at, Holder<SoundEvent> sound, float pitch) {
        // Permit small clock corrections without replaying missed scenes on entry.
        if (last >= at || age < at || age > at + 2) return;
        var manager = Minecraft.getInstance().getSoundManager();
        voices.removeIf(voice -> !manager.isActive(voice));
        var voice = new SimpleSoundInstance(sound.value().getLocation(), SoundSource.WEATHER, .72F, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        voices.add(voice);
        manager.play(voice);
    }

    void stop() {
        var manager = Minecraft.getInstance().getSoundManager();
        voices.forEach(manager::stop);
        voices.clear();
    }
}
