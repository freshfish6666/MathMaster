package com.freshfish.mathmaster.client;

/** Gilt, glass and cut gems drawn in GUI pixels. */
public final class FourBarStyle {
    private FourBarStyle() {}

    @FunctionalInterface public interface Canvas { void fill(int x1, int y1, int x2, int y2, int color); }

    public static void draw(Canvas canvas, int x, int y, int width, float progress, float phase, float reveal) {
        int end = x + width, center = x + width / 2;
        int gold = blend(0xFFBB8C82, 0xFFD7BB86, phase);
        int silver = blend(0xFFFED5BD, 0xFFFFEBCB, phase);
        int shadow = blend(0xFF34202D, 0xFF24213B, phase);
        int dark = blend(0xFF261222, 0xFF161327, phase);
        int deep = blend(0xFF713048, 0xFF43316E, phase);
        int mid = blend(0xFFC76183, 0xFF8A77CF, phase);
        int light = blend(0xFFFFBAC9, 0xFFDBD4FC, phase);
        canvas.fill(x - 1, y + 2, end + 1, y + 14, 0xDB120D19);
        canvas.fill(x + 2, y, end - 2, y + 14, shadow);
        canvas.fill(x + 4, y + 2, end - 4, y + 12, dark);
        canvas.fill(x + 6, y + 1, end - 6, y + 2, gold);
        canvas.fill(x + 6, y + 12, end - 6, y + 13, gold);
        canvas.fill(x + 11, y, end - 11, y + 1, blend(gold, shadow, .62F));
        canvas.fill(x + 11, y + 13, end - 11, y + 14, blend(gold, shadow, .62F));

        int filled = Math.round(Math.clamp(progress, 0F, 1F) * (width - 12));
        if (filled > 0) {
            int left = x + 6, right = left + filled;
            for (int row = 0; row < 7; row++) {
                float tone = row < 3 ? row / 2F : (row - 2) / 4F;
                canvas.fill(left, y + 4 + row, right, y + 5 + row,
                        row < 3 ? blend(light, mid, tone) : blend(mid, deep, tone));
            }
            canvas.fill(right - 1, y + 4, right, y + 11, light);
        }
        int threshold = blend(silver, shadow, phase * .65F);
        canvas.fill(center - 1, y + 1, center + 2, y + 3, threshold);
        canvas.fill(center, y + 3, center + 1, y + 4, threshold);
        canvas.fill(center, y + 11, center + 1, y + 12, threshold);
        canvas.fill(center - 1, y + 12, center + 2, y + 14, threshold);
        terminal(canvas, x + 1, y, -1, gold, silver, deep, light);
        terminal(canvas, end - 2, y, 1, gold, silver, deep, light);
        canvas.fill(x + 8, y + 17, center - 9, y + 18, blend(gold, dark, .68F));
        canvas.fill(center + 10, y + 17, end - 8, y + 18, blend(gold, dark, .68F));
        canvas.fill(center, y + 14, center + 1, y + 19, silver);
        gem(canvas, center, y + 21, 5, gold, deep, blend(light, 0xFFFFFFFF, .55F * reveal));
    }

    private static void terminal(Canvas canvas, int x, int y, int side, int gold, int silver, int deep, int light) {
        for (int step = 0; step < 8; step++) {
            int px = x + side * step;
            int curve = 2 + (step * step + 8) / 16;
            canvas.fill(px, y + curve, px + 1, y + curve + 2, gold);
            canvas.fill(px, y + 12 - curve, px + 1, y + 14 - curve, gold);
            if (step < 5) canvas.fill(px, y + 6, px + 1, y + 7, silver);
        }
        gem(canvas, x + side * 10, y + 6, 2, gold, deep, light);
    }

    private static void gem(Canvas canvas, int x, int y, int size, int rim, int dark, int light) {
        for (int row = -size; row <= size; row++) {
            int width = size - Math.abs(row);
            canvas.fill(x - width, y + row, x + width + 1, y + row + 1, rim);
            if (width > 0) canvas.fill(x - width + 1, y + row, x + width, y + row + 1,
                    row < 1 ? blend(light, dark, Math.abs(row) / (2F * size)) : blend(dark, light, .24F));
        }
        canvas.fill(x, y - size + 1, x + 1, y + 1, light);
    }

    private static int blend(int low, int high, float t) {
        int red = channel(low >> 16, high >> 16, t);
        int green = channel(low >> 8, high >> 8, t);
        int blue = channel(low, high, t);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private static int channel(int low, int high, float t) {
        return Math.round((low & 255) * (1 - t) + (high & 255) * t);
    }
}
