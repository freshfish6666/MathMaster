package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.worldgen.CourtLayout;
import java.util.ArrayList;
import java.util.Collections;
import net.minecraft.world.phys.Vec3;

/** Coordinates use the unpadded P0 blueprint. View tolerance is independent of the client's FOV. */
public final class CourtPuzzle {
    public static final int ROUNDS = 5;
    // These are round bits. Station IDs are independent and persist in the court's draw order.
    public static final int ALL = (1 << ROUNDS) - 1;
    public static final int HOLD_TICKS = 30;
    public static final int SAMPLE = 2;
    private static final double COS_ANGLE = Math.cos(Math.toRadians(16));

    public enum Station {
        DAWN(33, 57, 28, 0xFFB746),
        MOONLIGHT(119, 37, 58, 0x71DEFF),
        SKY(68, 45, 41, 0xFFF0BE),
        PAVILION(112, 57, 30, 0x71DEFF),
        STAIR(58, 9, 135, 0xFFB746);

        private final int x, y, z;
        public final int color;
        Station(int x, int y, int z, int color) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.color = color;
        }

        public int bit() { return 1 << ordinal(); }
        public Vec3 feet(CourtLayout court) { return Vec3.atBottomCenterOf(court.at(x, y, z)); }
        public boolean contains(CourtLayout court, Vec3 feet) {
            Vec3 offset = feet.subtract(feet(court));
            return Math.abs(offset.y) <= 1.25 && offset.horizontalDistanceSqr() <= 2.75 * 2.75;
        }
    }

    private static final Station[] STATIONS = Station.values();

    public static Station station(int id) {
        return id >= 0 && id < STATIONS.length ? STATIONS[id] : null;
    }

    public static int hintDelay(int solved) { return (solved == 0 ? 15 : 30) * 20; }

    public static boolean hintVisible(int solved, long age) { return age >= hintDelay(solved); }

    /** Preserve old solved sites at the front when migrating a pre-draw save. */
    static int[] draw(int legacyMask) {
        int[] order = new int[ROUNDS];
        int completed = 0;
        var candidates = new ArrayList<Station>();
        for (Station station : STATIONS) {
            if ((legacyMask & station.bit()) != 0) order[completed++] = station.ordinal();
            else candidates.add(station);
        }
        Collections.shuffle(candidates);
        for (int i = completed; i < ROUNDS; i++) order[i] = candidates.get(i - completed).ordinal();
        return order;
    }

    /** Old three-round saves already drew their next site. Keep that prefix, including unsolved sites. */
    static int[] restoreOrder(int[] order, int legacyMask) {
        if (order.length != 3 && order.length != ROUNDS) return draw(legacyMask);
        int seen = 0;
        for (int id : order) {
            Station station = station(id);
            if (station == null || (seen & station.bit()) != 0) return draw(legacyMask);
            seen |= station.bit();
        }
        if (order.length == ROUNDS) return order;
        int[] extended = draw(seen);
        System.arraycopy(order, 0, extended, 0, order.length);
        return extended;
    }

    public static Vec3 center(CourtLayout court) { return Vec3.atCenterOf(court.at(70, 45, 82)); }

    public static boolean facing(Vec3 eye, Vec3 look, Vec3 target) {
        return target.subtract(eye).normalize().dot(look.normalize()) >= COS_ANGLE;
    }

    /** A private hold cannot be pooled across players. Six ticks of drift don't erase it. */
    static final class Focus {
        private Station station;
        private int ticks, drift;

        int ticks() { return ticks; }
        void reset() { station = null; ticks = drift = 0; }

        boolean sample(Station next, boolean aligned) {
            if (next != station) {
                reset();
                station = next;
            }
            if (station == null) return false;
            if (aligned) {
                drift = 0;
                ticks = Math.min(HOLD_TICKS, ticks + SAMPLE);
            } else if ((drift += SAMPLE) > 6) {
                ticks = Math.max(0, ticks - SAMPLE * 2);
            }
            return aligned && ticks == HOLD_TICKS;
        }
    }

    private CourtPuzzle() {}
}
