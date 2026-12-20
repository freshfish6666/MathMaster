package com.freshfish.mathmaster.client;

/** Crossfades the two live streams once the incoming loop can be heard. */
final class FourMusicSequence {
    interface Audio {
        boolean started();
        boolean playing();
        void volume(float volume);
        void cancel();
    }

    interface Player { Audio play(int phase); }

    private static final double FADE = 1.25, START_TIMEOUT = 3, RETRY_DELAY = 2;
    private final Player player;
    private Voice current;
    private Voice incoming;
    private int requested;
    private double fade, wait, retry;
    private float gain;

    private record Voice(int phase, Audio audio) {}

    FourMusicSequence(Player player) { this.player = player; }

    void tick(int phase, float duck, double elapsed) {
        double dt = Double.isFinite(elapsed) ? Math.clamp(elapsed, 0, .25) : 0;
        retry = Math.max(0, retry - dt);
        if (phase != requested) {
            requested = phase;
            retry = 0;
            if (incoming != null && phase != 0 && incoming.phase() != phase) cancelIncoming();
        }
        if (current != null && !current.audio().playing()) {
            current.audio().cancel();
            current = null;
        }
        if (incoming != null) {
            wait += dt;
            boolean started = incoming.audio().started();
            if ((started && !incoming.audio().playing()) || (!started && wait >= START_TIMEOUT)) {
                cancelIncoming();
                retry = RETRY_DELAY;
            }
        }
        if (phase != 0 && (current == null || current.phase() != phase) && incoming == null && retry == 0) {
            incoming = new Voice(phase, player.play(phase));
            wait = fade = 0;
        }

        float target = phase == 0 ? 0 : .74F * duck;
        float step = (float) (dt * (phase == 0 ? .82 : 1.1));
        gain = Math.clamp(target, Math.max(0, gain - step), gain + step);
        if (phase == 0 && gain == 0) {
            reset();
            return;
        }

        if (incoming != null && incoming.audio().started()) {
            fade = Math.min(1, fade + dt / FADE);
            if (fade >= 1) {
                if (current != null) current.audio().cancel();
                current = incoming;
                incoming = null;
                fade = 0;
            }
        }
        if (current != null) current.audio().volume(gain * (float) Math.cos(fade * Math.PI / 2));
        if (incoming != null) incoming.audio().volume(gain * (float) Math.sin(fade * Math.PI / 2));
    }

    private void cancelIncoming() {
        incoming.audio().cancel();
        incoming = null;
        fade = wait = 0;
    }

    boolean running() { return current != null || incoming != null; }

    void reset() {
        if (current != null) current.audio().cancel();
        if (incoming != null) cancelIncoming();
        current = null;
        requested = 0;
        gain = 0;
        fade = wait = retry = 0;
    }
}
