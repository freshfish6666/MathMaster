package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.client.DigitalMusicPlaylist.Track;
import com.freshfish.mathmaster.dimension.DigitalMusicArea;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

final class FairyValleyMusicCheck {
    public static void main(String[] args) {
        var streams = new ArrayList<Voice>();
        var mix = new DigitalMusicMix(track -> {
            var voice = new Voice(track);
            streams.add(voice);
            return voice;
        });
        require(Track.forPhase(0) == null && Track.forPhase(1) == Track.FAIRYTALE
                && Track.forPhase(2) == Track.REVERSE, "server phases select the approved songs");

        advance(mix, Track.FAIRYTALE, 12);
        var fairytale = streams.getFirst();
        require(fairytale.track == Track.FAIRYTALE && fairytale.gain == 0 && mix.ambientGain() == 1,
                "entering waits for the fairy-tale stream before turning down ordinary music");
        fairytale.ready = true;
        advance(mix, Track.FAIRYTALE, 30);
        require(close(fairytale.gain, Math.sqrt(.5)) && close(mix.ambientGain(), Math.sqrt(.5)),
                "at 1.5 seconds the incoming and ordinary music have equal power");
        advance(mix, Track.FAIRYTALE, 30);
        require(close(fairytale.gain, 1) && close(mix.ambientGain(), 0), "only the bound music remains after three seconds");
        advance(mix, Track.FAIRYTALE, 5600);
        require(streams.size() == 1, "same phase keeps the original stream across a full loop");

        advance(mix, Track.REVERSE, 20);
        var reverse = streams.getLast();
        require(reverse.track == Track.REVERSE && reverse.gain == 0 && fairytale.gain == 1,
                "flipping waits for the reverse-side stream without cutting the outgoing song");
        reverse.ready = true;
        advance(mix, Track.REVERSE, 30);
        require(close(reverse.gain, Math.sqrt(.5)) && close(fairytale.gain, Math.sqrt(.5)),
                "changing face crossfades between the two native streams");
        advance(mix, Track.FAIRYTALE, 30);
        require(streams.size() == 2 && !fairytale.canceled && reverse.canceled && fairytale.gain == 1,
                "flipping back in mid-fade reuses the original song");

        advance(mix, null, 12);
        require(close(fairytale.gain, Math.sqrt(.5)), "leaving begins a short fade-out");
        advance(mix, Track.FAIRYTALE, 30);
        require(streams.size() == 2 && !fairytale.canceled && fairytale.gain == 1,
                "returning during the fade keeps the same stream");
        advance(mix, null, 24);
        require(fairytale.canceled && !mix.running(), "leaving fully releases the song after 1.2 seconds");

        verifyRetry(mix, streams);
        verifyPlaylist();
        verifyOrdinaryMix(mix, streams);
        verifyCityHunt(mix, streams);
        System.out.println("PASS: digital music weighted pools, track completion, eight-second region stability, shared cave track, Fairy Valley and city hunt fades/loops.");
    }

    private static void verifyPlaylist() {
        var list = new DigitalMusicPlaylist(bound -> 0);
        require(list.tick(DigitalMusicArea.WASTELAND, 0, false) == Track.BARREN_PLAIN, "wasteland picks its supplied song");
        for (int i = 0; i < 159; i++) {
            require(list.tick(DigitalMusicArea.FRACTAL_CITY, 0, false) == Track.BARREN_PLAIN, "retain old song below eight seconds");
        }
        require(list.tick(DigitalMusicArea.WASTELAND, 0, false) == Track.BARREN_PLAIN, "returning cancels the pending switch");
        for (int i = 0; i < 160; i++) list.tick(DigitalMusicArea.FRACTAL_CITY, 0, false);
        require(list.requested() == Track.INVERTED_CITY, "eight stable seconds commit the city pool");
        require(list.tick(DigitalMusicArea.FAIRY_VALLEY, 1, false) == Track.FAIRYTALE
                && list.tick(DigitalMusicArea.FAIRY_VALLEY, 2, false) == Track.REVERSE, "valley entry and flips bypass the wait");
        for (int i = 0; i < 159; i++) require(list.tick(DigitalMusicArea.SEA, 0, false) == null,
                "leave the valley on fade-out while the destination stabilizes");
        require(list.tick(DigitalMusicArea.SEA, 0, false) == Track.PRESSURE, "sea offers its first supplied song");
        for (int i = 0; i < 160; i++) list.tick(DigitalMusicArea.CAVES, 0, false);
        require(list.requested() == Track.PRESSURE, "the same cue carries across sea and caves");
        for (int i = 0; i < 160; i++) list.tick(DigitalMusicArea.RETURNING_COURT, 0, false);
        require(list.requested() == Track.PASTORAL_TO_SCAFFOLD, "the court has an independent pool");

        var choices = new DigitalMusicPlaylist(new Random(91812)::nextInt);
        int mod = 0;
        int vanillaAfterMod = 0;
        Track previous = null;
        for (int i = 0; i < 10_000; i++) {
            var next = choices.tick(DigitalMusicArea.WASTELAND, 0, i > 0);
            if (next == Track.BARREN_PLAIN) mod++;
            else if (previous == Track.BARREN_PLAIN) vanillaAfterMod++;
            previous = next;
        }
        require(mod > 5700 && mod < 6300 && vanillaAfterMod > 2700,
                "the single-song pool averages 60% Mod with repeat suppression");
        var second = new DigitalMusicPlaylist(bound -> bound == 2 ? 1 : 0);
        require(second.tick(DigitalMusicArea.SEA, 0, false) == Track.PRAYER, "sea also offers The Unending Prayer");
        var vanilla = new DigitalMusicPlaylist(bound -> bound - 1);
        require(vanilla.tick(DigitalMusicArea.CAVES, 0, false).vanilla(), "cave pool also draws original music");
        require(vanilla.tick(DigitalMusicArea.CAVES, 1, false).vanilla(), "mine music wins over a surface phase packet at depth");
    }

    private static void verifyOrdinaryMix(DigitalMusicMix mix, List<Voice> streams) {
        advance(mix, Track.PRESSURE, 1);
        var old = streams.getLast();
        old.ready = true;
        advance(mix, Track.PRESSURE, 60);
        advance(mix, Track.INVERTED_CITY, 6);
        var next = streams.getLast();
        require(old.gain == 1 && next.gain == 0, "ordinary crossfade also waits for the new stream");
        next.ready = true;
        advance(mix, Track.INVERTED_CITY, 30);
        require(close(old.gain, Math.sqrt(.5)) && close(next.gain, Math.sqrt(.5)), "ordinary tracks crossfade over three seconds");
        advance(mix, Track.INVERTED_CITY, 30);
        require(old.canceled && next.gain == 1, "the old ordinary stream releases after the handoff");
        next.ended = true;
        require(mix.retireFinished(Track.INVERTED_CITY) && !mix.running(), "a completed one-shot yields to a new selection");
    }

    private static void verifyCityHunt(DigitalMusicMix mix, List<Voice> streams) {
        require(Track.CITY_HUNT.loops() && !Track.CITY_HUNT.vanilla(), "the hunt loops a dedicated Mod stream");
        advance(mix, Track.INVERTED_CITY, 1);
        var city = streams.getLast();
        city.ready = true;
        advance(mix, Track.INVERTED_CITY, 60);
        advance(mix, Track.CITY_HUNT, 4);
        var hunt = streams.getLast();
        require(city.gain == 1 && hunt.gain == 0, "ordinary music remains until the hunt stream starts");
        hunt.ready = true;
        advance(mix, Track.CITY_HUNT, 11);
        require(city.canceled && close(hunt.gain, 1), "the hunt takes over with the 0.55 second boss fade");
        int count = streams.size();
        advance(mix, Track.CITY_HUNT, 5200);
        require(streams.size() == count && !mix.retireFinished(Track.CITY_HUNT), "the same hunt stream spans multiple loops");

        advance(mix, Track.INVERTED_CITY, 1);
        var ordinary = streams.getLast();
        ordinary.ready = true;
        advance(mix, Track.INVERTED_CITY, 30);
        require(close(hunt.gain, Math.sqrt(.5)) && close(ordinary.gain, Math.sqrt(.5)), "leaving the city fades the hunt out");
        advance(mix, Track.CITY_HUNT, 11);
        require(streams.size() == count + 1 && ordinary.canceled && close(hunt.gain, 1), "re-entry reverses the active fade");
        mix.reset();
        require(hunt.canceled && !mix.running(), "cinematic reset immediately silences the hunt");
        advance(mix, Track.INVERTED_CITY, 1);
        var resumed = streams.getLast();
        resumed.ready = true;
        advance(mix, Track.INVERTED_CITY, 60);
        require(resumed.track == Track.INVERTED_CITY && resumed.gain == 1, "ordinary music resumes after the cinematic");
        mix.reset();
    }

    private static void verifyRetry(DigitalMusicMix mix, List<Voice> streams) {
        advance(mix, Track.REVERSE, 62);
        var stalled = streams.getLast();
        require(stalled.canceled && !mix.running(), "a stream that never opens times out");
        int attempts = streams.size();
        advance(mix, Track.REVERSE, 19);
        require(streams.size() == attempts, "a bad stream does not retry every tick");
        advance(mix, Track.REVERSE, 24);
        var recovered = streams.getLast();
        require(streams.size() == attempts + 1 && !recovered.canceled, "the request retries after two seconds");
        recovered.ready = true;
        advance(mix, Track.REVERSE, 60);
        require(recovered.gain == 1, "a recovered sound takes over without another phase change");
        mix.reset();
        require(recovered.canceled && !mix.running() && close(mix.ambientGain(), 1),
                "reset immediately releases all music");
    }

    private static void advance(DigitalMusicMix mix, Track track, int ticks) {
        for (int i = 0; i < ticks; i++) mix.tick(track, .05);
    }

    private static boolean close(float actual, double expected) {
        return Math.abs(actual - expected) < .0001;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Voice implements DigitalMusicMix.Audio {
        private final Track track;
        private boolean ready;
        private boolean canceled;
        private boolean ended;
        private float gain;

        private Voice(Track track) { this.track = track; }
        @Override public boolean started() { return ready; }
        @Override public boolean playing() { return !canceled && !ended; }
        @Override public void volume(float gain) { this.gain = gain; }
        @Override public void cancel() { this.canceled = true; }
    }
}
