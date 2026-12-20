package com.freshfish.mathmaster.client;

/** Pixel-drawn iron, drooping wings and a suspended ember core; no texture dependency. */
public final class AlgebraCondemnedBarStyle {
    private AlgebraCondemnedBarStyle() {}
    @FunctionalInterface public interface Canvas { void fill(int x1, int y1, int x2, int y2, int color); }

    public static void draw(Canvas canvas, int x, int y, int width, float progress, int phase) {
        int rim = phase >= 3 ? 0xFF9B6152 : phase == 2 ? 0xFF865159 : 0xFF777077;
        int glow = phase >= 3 ? 0xFFFF9A49 : phase == 2 ? 0xFFFF4050 : 0xFFDF6752;
        int deep = phase >= 3 ? 0xFFA52B19 : phase == 2 ? 0xFF831C32 : 0xFF693039;
        canvas.fill(x - 2, y, x + width + 2, y + 15, 0xE0100C12);
        canvas.fill(x, y + 1, x + width, y + 14, 0xFF373038);
        canvas.fill(x + 1, y + 2, x + width - 1, y + 13, 0xFF180E15);
        canvas.fill(x + 2, y + 1, x + width - 2, y + 2, rim);
        canvas.fill(x + 2, y + 13, x + width - 2, y + 14, rim);
        canvas.fill(x, y + 3, x + 1, y + 12, rim);
        canvas.fill(x + width - 1, y + 3, x + width, y + 12, rim);
        int fill = Math.round(Math.max(0, Math.min(1, progress)) * (width - 8));
        if (fill > 0) {
            canvas.fill(x + 4, y + 4, x + 4 + fill, y + 11, deep);
            canvas.fill(x + 4, y + 4, x + 4 + fill, y + 6, glow);
            canvas.fill(x + 4, y + 6, x + 4 + fill, y + 9, phase >= 3 ? 0xFFDA4D25 : 0xFFAD3943);
            canvas.fill(x + 3 + fill, y + 4, x + 4 + fill, y + 11, 0xFFFFD8A8);
        }
        // The two phase thresholds are visible without changing the actual health fraction.
        for (int i = 1; i <= 2; i++) {
            int mark = x + 4 + (width - 8) * i / 3;
            canvas.fill(mark, y + 3, mark + 1, y + 6, 0xC7C4A59F);
            canvas.fill(mark, y + 9, mark + 1, y + 12, 0xC7C4A59F);
        }
        for (int side : new int[]{-1, 1}) {
            int end = side < 0 ? x : x + width;
            for (int i = 0; i < 6; i++) {
                int px = end + side * (3 + i * 2);
                canvas.fill(px, y + 4 + i, px + 2, y + 7 + i, rim);
                if (i % 2 == 0) canvas.fill(px, y + 7 + i, px + 1, y + 11 + i, deep);
            }
        }
        int cx = x + width / 2;
        canvas.fill(x + 8, y + 18, cx - 10, y + 19, 0x88745B62);
        canvas.fill(cx + 11, y + 18, x + width - 8, y + 19, 0x88745B62);
        // Short iron chains hold a diamond-shaped core, echoing the suspended body.
        canvas.fill(cx - 5, y + 14, cx - 4, y + 20, rim);
        canvas.fill(cx + 4, y + 14, cx + 5, y + 20, rim);
        for (int row = 0; row < 9; row++) {
            int half = 4 - Math.abs(row - 4);
            canvas.fill(cx - half - 1, y + 18 + row, cx + half + 2, y + 19 + row, rim);
            canvas.fill(cx - half, y + 18 + row, cx + half + 1, y + 19 + row, deep);
        }
        canvas.fill(cx - 1, y + 20, cx + 2, y + 25, glow);
        canvas.fill(cx, y + 21, cx + 1, y + 24, 0xFFFFDEA0);
    }
}
