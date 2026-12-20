package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.client.DigitalMusicPlaylist.Track;
import java.util.EnumMap;
import java.util.function.Function;

/** Keeps one live stream per active track so a reversed fade can continue the same recording. */
final class DigitalMusicMix {
    interface Audio {
        boolean started();
        boolean playing();
        void volume(float gain);
        void cancel();
    }

    private static final double CROSSFADE = 3, BOSS_ENTRY_FADE = .55, EXIT_FADE = 1.2;
    private static final double START_TIMEOUT = 3, RETRY_DELAY = 2;
    private final EnumMap<Track, Slot> streams = new EnumMap<>(Track.class);
    private final Function<Track, Audio> player;
    private Track requested;
    private double wait, retry;

    DigitalMusicMix(Function<Track, Audio> player) {
        this.player = player;
    }

    boolean retireFinished(Track track) {
        Slot slot = streams.get(track);
        if (track == null || track.loops() || slot == null || !slot.started() || slot.audio.playing()) return false;
        slot.clear();
        streams.remove(track);
        return true;
    }

    void tick(Track track, double elapsed) {
        double dt = Double.isFinite(elapsed) ? Math.clamp(elapsed, 0, .25) : 0;
        Slot wanted = track == null ? null : streams.computeIfAbsent(track, ignored -> new Slot());
        if (requested != track) {
            requested = track;
            wait = retry = 0;
        }
        retry = Math.max(0, retry - dt);
        if (wanted != null) {
            if (wanted.audio != null) {
                boolean started = wanted.started();
                if (!started) wait += dt;
                if ((started && !wanted.audio.playing()) || (!started && wait >= START_TIMEOUT)) {
                    wanted.clear();
                    retry = RETRY_DELAY;
                }
            }
            if (wanted.audio == null && retry == 0) {
                wanted.audio = player.apply(track);
                wait = 0;
            }
        }

        boolean crossfade = wanted != null && wanted.started();
        double fade = track != null && track.boss() ? BOSS_ENTRY_FADE : CROSSFADE;
        var slots = streams.values().iterator();
        while (slots.hasNext()) {
            var slot = slots.next();
            tickSlot(slot, wanted, crossfade, dt, fade);
            if (slot.audio == null && slot != wanted) slots.remove();
        }
    }

    private void tickSlot(Slot slot, Slot wanted, boolean crossfade, double dt, double fade) {
        if (slot.audio == null) return;
        if (slot == wanted) {
            if (crossfade) slot.level = Math.min(1, slot.level + dt / fade);
        } else if (!slot.started() || !slot.audio.playing()) {
            slot.clear();
            return;
        } else if (crossfade || wanted == null || retry > 0) {
            slot.level = Math.max(0, slot.level - dt / (crossfade ? fade : EXIT_FADE));
            if (slot.level <= 1e-6) {
                slot.clear();
                return;
            }
        }
        slot.audio.volume((float) slot.gain());
    }

    float ambientGain() {
        double power = 0;
        for (var slot : streams.values()) {
            double gain = slot.gain();
            power += gain * gain;
        }
        return (float) Math.sqrt(Math.max(0, 1 - power));
    }

    boolean running() {
        for (var slot : streams.values()) if (slot.audio != null) return true;
        return false;
    }

    void reset() {
        streams.values().forEach(Slot::clear);
        streams.clear();
        requested = null;
        wait = retry = 0;
    }

    private static final class Slot {
        private Audio audio;
        private double level;

        private boolean started() {
            return audio != null && audio.started();
        }

        private double gain() {
            return Math.sin(level * Math.PI / 2);
        }

        private void clear() {
            if (audio != null) audio.cancel();
            audio = null;
            level = 0;
        }
    }
}
