package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.DigitalPollutionMeterPayload;
import com.freshfish.mathmaster.pollution.DigitalPollutionData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class DigitalPollutionMeterHud {
    private static final int WIDTH = 76;
    private static final int HEIGHT = 44;
    private static final int EXPANSION_TICKS = 18;
    private static final String NOISE_GLYPHS = "0189";
    private static final int[][] DIGIT_SEGMENTS = {
            {1, 1, 1, 1, 1, 1, 0},
            {0, 1, 1, 0, 0, 0, 0},
            {1, 1, 0, 1, 1, 0, 1},
            {1, 1, 1, 1, 0, 0, 1},
            {0, 1, 1, 0, 0, 1, 1},
            {1, 0, 1, 1, 0, 1, 1},
            {1, 0, 1, 1, 1, 1, 1},
            {1, 1, 1, 0, 0, 0, 0},
            {1, 1, 1, 1, 1, 1, 1},
            {1, 1, 1, 1, 0, 1, 1}
    };

    private static boolean equipped;
    private static boolean extendedRangeActive;
    private static int pollution;
    private static int capacity = DigitalPollutionData.MAX_VALUE;
    private static int expansionTicks;
    private static long visualTicks;

    private DigitalPollutionMeterHud() {
    }

    public static void accept(DigitalPollutionMeterPayload payload) {
        int nextPollution = Math.clamp(payload.pollution(), 0, capacity);
        boolean nextExtendedRange = hasExtendedRange(nextPollution, capacity);
        if (!payload.equipped() || !nextExtendedRange) {
            expansionTicks = 0;
        } else if (equipped && !extendedRangeActive) {
            expansionTicks = EXPANSION_TICKS;
        }
        equipped = payload.equipped();
        extendedRangeActive = nextExtendedRange;
        pollution = nextPollution;
    }

    public static void setCapacity(int value) {
        capacity = value == DigitalPollutionData.EMPOWERED_MAX_VALUE
                ? value : DigitalPollutionData.MAX_VALUE;
    }

    static int capacity() {
        return capacity;
    }

    public static int currentPollution() {
        return pollution;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        equipped = false;
        extendedRangeActive = false;
        pollution = 0;
        capacity = DigitalPollutionData.MAX_VALUE;
        expansionTicks = 0;
        visualTicks = 0L;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (equipped) visualTicks++;
        if (expansionTicks > 0) expansionTicks--;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!equipped || minecraft.player == null || !minecraft.player.isAlive() || minecraft.screen != null) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        int x = graphics.guiWidth() - WIDTH - 8;
        int y = graphics.guiHeight() - HEIGHT - 48;
        int color = readingColor(pollution, capacity);

        drawCasing(graphics, x, y, color);
        drawCapacityTrack(graphics, x, y, color);
        drawNoise(graphics, minecraft, x, y, color);
        if (expansionTicks > 0) drawExpansionWave(graphics, x, y);
        if (isCritical(pollution, capacity)) drawCriticalBorder(graphics, x, y);
        drawPollutionValue(graphics, x + 22, y + 12, pollution, color);
    }

    private static void drawCasing(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x + 3, y + 2, x + WIDTH - 5, y + HEIGHT - 2, 0xC90B0712);
        graphics.fill(x + 1, y + 6, x + WIDTH - 2, y + HEIGHT - 6, 0xC90B0712);
        graphics.fill(x + 6, y + 5, x + WIDTH - 8, y + HEIGHT - 5, 0xE5161024);
        graphics.fill(x + 10, y + 9, x + WIDTH - 12, y + HEIGHT - 8, 0xD906040B);

        int dim = (color & 0x00FEFEFE) >> 1;
        int dimColor = 0xFF000000 | dim;
        graphics.fill(x + 5, y + 3, x + 25, y + 4, dimColor);
        graphics.fill(x + 31, y + 3, x + WIDTH - 8, y + 4, color);
        graphics.fill(x + 3, y + 7, x + 4, y + 20, color);
        graphics.fill(x + 3, y + 25, x + 4, y + HEIGHT - 8, dimColor);
        graphics.fill(x + 8, y + HEIGHT - 4, x + 34, y + HEIGHT - 3, color);
        graphics.fill(x + 40, y + HEIGHT - 4, x + WIDTH - 6, y + HEIGHT - 3, dimColor);
        graphics.fill(x + WIDTH - 4, y + 9, x + WIDTH - 3, y + 27, dimColor);
        graphics.fill(x + WIDTH - 4, y + 31, x + WIDTH - 3, y + HEIGHT - 9, color);

        int scanPeriod = 64 - pollution * 48 / DigitalPollutionData.EMPOWERED_MAX_VALUE;
        int scanX = x + 9 + (int) (visualTicks % scanPeriod) * (WIDTH - 20) / scanPeriod;
        graphics.fill(scanX, y + 9, scanX + 1, y + 32, 0x25000000 | (color & 0x00FFFFFF));
        graphics.fill(x + 8, y + 7, x + 13, y + 8, 0xFF38D8D1);
        graphics.fill(x + 11, y + 7, x + 12, y + 11, 0xFF38D8D1);
    }

    private static void drawCapacityTrack(GuiGraphics graphics, int x, int y, int color) {
        int left = x + 11;
        int right = x + WIDTH - 11;
        int top = y + 34;
        int filled = left + (right - left) * pollution / capacity;
        graphics.fill(left, top, right, top + 2, 0xFF302639);
        boolean extended = capacity > DigitalPollutionData.MAX_VALUE;
        int mark = left + (right - left) * DigitalPollutionData.MAX_VALUE / capacity;
        boolean expanded = hasExtendedRange(pollution, capacity);
        if (extended) {
            graphics.fill(mark, top, right, top + 2, expanded ? 0xFF70449A : 0xFF332242);
        }
        if (filled > left) {
            graphics.fill(left, top, filled, top + 2, color);
        }
        if (extended) {
            graphics.fill(mark, top - 1, mark + 1, top + 3, expanded ? 0xFFF6C9FF : 0xFF887094);
        }
    }

    private static void drawPollutionValue(GuiGraphics graphics, int x, int y, int value, int color) {
        int display = Math.max(0, Math.min(999, value));
        drawDigit(graphics, x, y, display / 100, color);
        drawDigit(graphics, x + 12, y, display / 10 % 10, color);
        drawDigit(graphics, x + 24, y, display % 10, color);
    }

    private static void drawDigit(GuiGraphics graphics, int x, int y, int digit, int color) {
        int[] segments = DIGIT_SEGMENTS[digit];
        int shadow = 0x502A172A;
        drawSegment(graphics, x + 2, y, 6, 2, segments[0] == 1 ? color : shadow);
        drawSegment(graphics, x + 8, y + 2, 2, 6, segments[1] == 1 ? color : shadow);
        drawSegment(graphics, x + 8, y + 10, 2, 6, segments[2] == 1 ? color : shadow);
        drawSegment(graphics, x + 2, y + 16, 6, 2, segments[3] == 1 ? color : shadow);
        drawSegment(graphics, x, y + 10, 2, 6, segments[4] == 1 ? color : shadow);
        drawSegment(graphics, x, y + 2, 2, 6, segments[5] == 1 ? color : shadow);
        drawSegment(graphics, x + 2, y + 8, 6, 2, segments[6] == 1 ? color : shadow);
    }

    private static void drawSegment(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + height, color);
    }

    private static void drawNoise(
            GuiGraphics graphics,
            Minecraft minecraft,
            int x,
            int y,
            int color
    ) {
        int count = pollution < DigitalPollutionData.MAX_VALUE
                ? pollution / 28 : 4 + (pollution - DigitalPollutionData.MAX_VALUE) / 10;
        long frame = visualTicks / Math.max(2, 8 - pollution / 22);
        for (int i = 0; i < count; i++) {
            long seed = frame * 31L + i * 47L + pollution * 13L;
            int side = i % 2 == 0 ? 8 : WIDTH - 19;
            int gx = x + side + Math.floorMod(seed * 17L, 6);
            int gy = y + 10 + Math.floorMod(seed * 7L, 15);
            char glyph = NOISE_GLYPHS.charAt(Math.floorMod(seed, NOISE_GLYPHS.length()));
            graphics.drawString(minecraft.font, Character.toString(glyph), gx, gy, (color & 0x00FFFFFF) | 0x55000000, false);
        }
    }

    private static void drawExpansionWave(GuiGraphics graphics, int x, int y) {
        int elapsed = EXPANSION_TICKS - expansionTicks;
        int waveX = x + 11 + elapsed * (WIDTH - 25) / (EXPANSION_TICKS - 1);
        int alpha = 35 + 115 * expansionTicks / EXPANSION_TICKS;
        graphics.fill(Math.max(x + 10, waveX - 5), y + 9, waveX, y + 36,
                (alpha / 2 << 24) | 0xB748FF);
        graphics.fill(waveX, y + 9, waveX + 2, y + 36, (alpha << 24) | 0xE49AFF);
    }

    private static void drawCriticalBorder(GuiGraphics graphics, int x, int y) {
        int alpha = 80 + (int) (110.0D * (0.5D + 0.5D * Math.cos(visualTicks * Math.PI / 11.0D)));
        int pulse = (alpha << 24) | 0xFF1828;
        graphics.fill(x + 1, y + 1, x + WIDTH - 1, y + 3, pulse);
        graphics.fill(x + 1, y + HEIGHT - 3, x + WIDTH - 1, y + HEIGHT - 1, pulse);
        graphics.fill(x + 1, y + 1, x + 3, y + HEIGHT - 1, pulse);
        graphics.fill(x + WIDTH - 3, y + 1, x + WIDTH - 1, y + HEIGHT - 1, pulse);
    }

    static boolean isCritical(int value, int limit) {
        return limit - value <= DigitalPollutionData.CRITICAL_REMAINING;
    }

    private static boolean hasExtendedRange(int value, int limit) {
        return limit > DigitalPollutionData.MAX_VALUE && value >= DigitalPollutionData.MAX_VALUE;
    }

    static int readingColor(int value, int limit) {
        if (isCritical(value, limit)) return 0xFFFF4F58;
        if (hasExtendedRange(value, limit)) {
            float progress = (float) (value - DigitalPollutionData.MAX_VALUE)
                    / (limit - DigitalPollutionData.MAX_VALUE - DigitalPollutionData.CRITICAL_REMAINING);
            return FastColor.ARGB32.lerp(progress, 0xFFC88CFF, 0xFFF25A8F);
        }
        float progress = (float) value / (DigitalPollutionData.MAX_VALUE - 1);
        return progress < 0.5F
                ? FastColor.ARGB32.lerp(progress * 2.0F, 0xFF58DF91, 0xFFF4D44D)
                : FastColor.ARGB32.lerp(progress * 2.0F - 1.0F, 0xFFF4D44D, 0xFFFF8328);
    }
}
