package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.dimension.DigitalMusicArea;
import java.util.List;
import java.util.function.IntUnaryOperator;

final class DigitalMusicPlaylist {
    enum Track {
        FAIRYTALE, REVERSE, BARREN_PLAIN, INVERTED_CITY, PASTORAL_TO_SCAFFOLD, PRESSURE, PRAYER, FRACTURED_AXIOM,
        STEVE_PHASE_TWO, CITY_HUNT,
        GAME, DESERT, END, MEADOW, UNDERWATER, DRIPSTONE_CAVES, DEEP_DARK, OLD_GROWTH_TAIGA;

        static Track forPhase(int phase) {
            return switch (phase) {
                case 1 -> FAIRYTALE;
                case 2 -> REVERSE;
                default -> null;
            };
        }

        boolean boss() { return this == STEVE_PHASE_TWO || this == CITY_HUNT; }
        boolean loops() { return this == FAIRYTALE || this == REVERSE || boss(); }
        boolean vanilla() { return ordinal() >= GAME.ordinal(); }
    }

    private static final int STABLE_TICKS = 8 * 20;
    private static final int MOD_WEIGHT = 60;
    private static final Pool WASTELAND = new Pool(List.of(Track.BARREN_PLAIN), List.of(Track.DESERT, Track.GAME));
    private static final Pool CITY = new Pool(List.of(Track.INVERTED_CITY), List.of(Track.END, Track.GAME));
    private static final Pool COURT = new Pool(List.of(Track.PASTORAL_TO_SCAFFOLD), List.of(Track.MEADOW, Track.GAME));
    private static final Pool SEA = new Pool(List.of(Track.PRESSURE, Track.PRAYER), List.of(Track.UNDERWATER, Track.DEEP_DARK));
    private static final Pool CAVES = new Pool(List.of(Track.PRESSURE), List.of(Track.DRIPSTONE_CAVES, Track.DEEP_DARK));
    private static final Pool FOREST = new Pool(List.of(Track.FRACTURED_AXIOM), List.of(Track.OLD_GROWTH_TAIGA, Track.GAME));
    private static final Pool OTHER = new Pool(List.of(), List.of(Track.GAME));

    private final IntUnaryOperator random;
    private DigitalMusicArea activeArea;
    private DigitalMusicArea candidate;
    private Track requested;
    private int stable;
    private boolean exitingValley;

    DigitalMusicPlaylist(IntUnaryOperator random) { this.random = random; }

    Track requested() { return requested; }

    boolean controlsMusic() { return requested != null || exitingValley; }

    Track tick(DigitalMusicArea area, int valleyPhase, boolean finished) {
        Track valley = area == DigitalMusicArea.SEA || area == DigitalMusicArea.CAVES ? null : Track.forPhase(valleyPhase);
        if (valley != null) {
            requested = valley;
            exitingValley = true;
            activeArea = candidate = null;
            stable = 0;
            return requested;
        }
        if (area == DigitalMusicArea.FAIRY_VALLEY) return requested; // Wait for the shared phase packet.
        if (area == null) {
            reset();
            return null;
        }
        if (requested != null && requested.loops()) requested = null;
        if (candidate != area) {
            candidate = area;
            stable = 0;
        }
        stable = Math.min(STABLE_TICKS, stable + 1);

        if (activeArea == null ? !exitingValley || stable >= STABLE_TICKS : activeArea != area && stable >= STABLE_TICKS) {
            activeArea = area;
            exitingValley = false;
            // A sea-to-cave boundary can keep the very same stream playing.
            if (finished || requested == null || !pool(area).mod.contains(requested)) requested = pick(pool(area), null);
            return requested;
        }
        if (activeArea != null && (finished || requested == null)) {
            requested = pick(pool(activeArea), requested);
        }
        return requested;
    }

    private Track pick(Pool pool, Track previous) {
        int modWeight = MOD_WEIGHT;
        // With one Mod song, 52/72 discourages a repeat and still averages 60% across songs.
        if (pool.mod.size() == 1 && previous != null) modWeight = previous.vanilla() ? 72 : 52;
        List<Track> tracks = !pool.mod.isEmpty() && random.applyAsInt(100) < modWeight ? pool.mod : pool.vanilla;
        int index = random.applyAsInt(tracks.size());
        if (tracks.size() > 1 && tracks.get(index) == previous && random.applyAsInt(4) != 0) {
            index = (index + 1 + random.applyAsInt(tracks.size() - 1)) % tracks.size();
        }
        return tracks.get(index);
    }

    private static Pool pool(DigitalMusicArea area) {
        return switch (area) {
            case WASTELAND -> WASTELAND;
            case FRACTAL_CITY -> CITY;
            case RETURNING_COURT -> COURT;
            case SEA -> SEA;
            case CAVES -> CAVES;
            case FOREST -> FOREST;
            default -> OTHER;
        };
    }

    void reset() {
        requested = null;
        activeArea = candidate = null;
        stable = 0;
        exitingValley = false;
    }

    private record Pool(List<Track> mod, List<Track> vanilla) {}
}
