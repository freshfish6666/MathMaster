import com.freshfish.mathmaster.ritual.AlgebraCondemnedMusicSequence;
import java.util.ArrayList;

/** Short deterministic playback lifecycle checks; no game or audio device is started. */
public final class AlgebraCondemnedMusicCheck {
    static int checks;
    static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
    static final class Audio implements AlgebraCondemnedMusicSequence.Audio {
        final int track;
        boolean canceled, ready = true;
        double elapsed;
        float gain;
        Audio(int track) { this.track = track; }
        public boolean playing() { return !canceled && elapsed < AlgebraCondemnedMusicSequence.duration(track); }
        public boolean started() { return ready; }
        public double seconds() { return elapsed; }
        public void advance(double seconds) { if (ready) elapsed += seconds; }
        public void volume(float value) { gain = value; }
        public void cancel() { canceled = true; }
    }
    static void run(AlgebraCondemnedMusicSequence sequence, int stage, int ticks, float duck) {
        for (int i = 0; i < ticks; i++) sequence.tick(stage, false, stage > 0, .05, duck);
    }
    public static void main(String[] args) {
        var voices = new ArrayList<Audio>();
        var sequence = new AlgebraCondemnedMusicSequence(track -> {
            var voice = new Audio(track); voices.add(voice); return voice;
        }, () -> 4);
        run(sequence, 1, 50, 1);
        check(voices.getLast().track == 1, "First phase track");
        check(voices.getLast().gain > .6F, "Entry fade completes");
        run(sequence, 2, 50, 1);
        check(voices.getLast().track == 2 && voices.getFirst().canceled, "Phase fade retires old stream");
        run(sequence, 3, 50, 1);
        check(voices.getLast().track == 4, "Third phase can begin with second choice");
        run(sequence, 3, 1900, 1);
        check(voices.getLast().track == 3, "Shorter fourth track alternates before its own end");
        run(sequence, 3, 1950, 1);
        check(voices.getLast().track == 4, "Final phase alternates back");
        run(sequence, 3, 25, .45F);
        check(voices.getLast().gain < .31F, "Roar ducking");
        run(sequence, 3, 30, 1);
        check(voices.getLast().gain > .6F, "Music recovers after roar");
        sequence.tick(0, true, true, .05, 1);
        check(voices.getLast().track == 8, "Defeat uses current song's ending");
        for (int i = 0; i < 160; i++) sequence.tick(0, true, true, .05, 1);
        check(!sequence.running(), "Ending finishes once");
        int count = voices.size();
        sequence.tick(0, true, true, .05, 1);
        check(voices.size() == count, "Confirmed death does not replay ending");
        run(sequence, 3, 50, 1);
        sequence.tick(0, true, true, .05, 1);
        check(voices.getLast().track == 8, "New final-phase defeat begins ending");
        run(sequence, 3, 50, 1);
        check(voices.getLast().track == 4, "Another final-phase Boss interrupts ending with combat music");
        run(sequence, 1, 50, 1);
        count = voices.size();
        run(sequence, 0, 40, 1);
        check(!sequence.running() && voices.size() == count, "Unloading fades without defeat music");
        var failing = new AlgebraCondemnedMusicSequence(track -> { var a = new Audio(track); a.ready = false; return a; }, () -> 3);
        run(failing, 1, 150, 1);
        run(failing, 0, 50, 1);
        check(!failing.running(), "Unavailable streaming resources cannot retain ownership on leaving");
        System.out.println(checks + " music lifecycle checks passed; no client or audio device used");
    }
}
