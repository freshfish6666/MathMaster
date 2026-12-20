package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.dimension.CourtShow;

/**
 * Traverse face-connected courses of the observatory in unpadded template coordinates.
 * Both the preview and the server walk the same coordinates regardless of NBT palette order.
 */
public final class CourtGrowth {
    // The 18 building slices cover tiles x=3..7, z=0..3. Leave one empty cell on every face.
    private static final int ROW = 5 * 16 + 2;
    private static final int FLOOR = ROW * (4 * 16 + 2);
    private static final int[] DIRECTIONS = {-FLOOR, -ROW, ROW, -1, 1, FLOOR};
    private static final int ARCH = 77;

    private CourtGrowth() {}

    /** Preview API. Each result is the first visible game tick of the corresponding input block. */
    public static int[] schedule(int[] x, int[] y, int[] z) {
        int[] order = order(x, y, z);
        int[] ticks = new int[order.length];
        for (int i = 0; i < order.length; i++) ticks[order[i]] = tick(i, order.length);
        return ticks;
    }

    static int tick(int index, int count) {
        int duration = CourtShow.FINISH_BUILD - CourtShow.BUILD + 1;
        return CourtShow.BUILD + (int)((long)index * duration / count);
    }

    private static int cell(int x, int y, int z) {
        return (y + 1) * FLOOR + (z + 6 + 1) * ROW + (x - 30 + 1);
    }

    /** Input indices in construction order. Saved cursors rely on this order within each slice. */
    static int[] order(int[] x, int[] y, int[] z) {
        if (x.length != y.length || x.length != z.length) throw new IllegalArgumentException("Mismatched court coordinates");
        int[] cells = new int[106 * FLOOR];
        for (int i = 0; i < x.length; i++) {
            if (x[i] < 30 || x[i] > 109 || z[i] < -6 || z[i] > 57 || y[i] < 0 || y[i] >= 104)
                throw new IllegalArgumentException("Outside the observatory slices");
            int pos = cell(x[i], y[i], z[i]);
            if (cells[pos] != 0) throw new IllegalArgumentException("Overlapping observatory blocks");
            cells[pos] = i + 1;
        }
        var wave = new Wave(cells, new int[x.length]);
        // Begin at the two existing stair thresholds. As the steps turn inwards, send a
        // second front up from the original pier heads. The fronts meet in the deck.
        for (int u = 35; u <= 105; u++) wave.seed(cell(u, 57, 19));
        for (int i = 0; i < 24 && wave.head < wave.tail; i++) wave.layer(ARCH);
        for (int u = 54; u <= 85; u++) {
            wave.seed(cell(u, 65, 17));
            wave.seed(cell(u, 65, 21));
        }
        while (wave.head < wave.tail) wave.layer(ARCH);
        // Hold the two arms and the lamps until the platform has grown out to its rim.
        for (int p = (ARCH + 1) * FLOOR; p < (ARCH + 2) * FLOOR; p++) {
            if (cells[p - FLOOR] < 0) wave.seed(p);
        }
        while (wave.head < wave.tail) wave.layer(104);
        // A data pack may add detached decorations. Keep them deterministic, after the frame.
        if (wave.tail < x.length) {
            for (int i = 0; i < cells.length; i++) wave.seed(i);
        }
        for (int i = 0; i < wave.tail; i++) wave.queue[i] = -cells[wave.queue[i]] - 1;
        return wave.queue;
    }

    private static final class Wave {
        private final int[] cells, queue;
        private int head, tail;

        Wave(int[] cells, int[] queue) {
            this.cells = cells;
            this.queue = queue;
        }

        void seed(int pos) {
            if (cells[pos] <= 0) return; // empty or visited
            cells[pos] = -cells[pos];
            queue[tail++] = pos;
        }

        void layer(int ceiling) {
            int limit = tail;
            while (head < limit) {
                int p = queue[head++];
                for (int direction : DIRECTIONS) {
                    int next = p + direction;
                    if (next < (ceiling + 1) * FLOOR) seed(next);
                }
            }
        }
    }
}
