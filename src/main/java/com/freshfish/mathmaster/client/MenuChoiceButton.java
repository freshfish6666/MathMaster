package com.freshfish.mathmaster.client;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Vanilla button interaction and scrolling, with a single, shadow-free text pass. */
final class MenuChoiceButton extends Button {
    MenuChoiceButton(int x, int y, int width, String key, OnPress press) {
        super(x, y, width, 20, Component.translatable(key), press, DEFAULT_NARRATION);
    }

    @Override
    public void renderString(GuiGraphics graphics, Font font, int color) {
        var label = getMessage();
        int x = getX(), y = getY();
        int labelWidth = font.width(label);
        int excess = labelWidth - (getWidth() - 8);
        int baseline = y + (getHeight() - font.lineHeight) / 2 + 1;
        if (excess <= 0) {
            graphics.drawString(font, label, x + (getWidth() - labelWidth) / 2, baseline, color, false);
            return;
        }
        double seconds = Util.getMillis() / 1000.0;
        double period = Math.max(excess * .5, 3);
        double progress = Math.sin(Math.PI / 2 * Math.cos(2 * Math.PI * seconds / period)) / 2 + .5;
        graphics.enableScissor(x + 4, y, x + getWidth() - 4, y + getHeight());
        graphics.drawString(font, label, x + 4 - (int) (progress * excess), baseline, color, false);
        graphics.disableScissor();
    }
}
