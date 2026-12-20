package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.menu.DigitalPortalMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

public final class DigitalPortalScreen extends AbstractContainerScreen<DigitalPortalMenu> {
    private static final String KEY = "menu.mathmaster.digital_portal.";
    private static final int INK = 0xFFE7E2F6;
    private static final int WARNING = 0xFFFFCE87;
    private final List<Line> lines = new ArrayList<>();
    private int warningTop, warningBottom;

    private record Line(FormattedCharSequence text, int y, int color) {}

    public DigitalPortalScreen(DigitalPortalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void init() {
        imageWidth = Math.min(348, width - 16);
        lines.clear();
        int y = paragraph("world", 37, INK);
        y = paragraph("stay", y + 2, INK);
        warningTop = y + 5;
        warningBottom = paragraph("warning", warningTop + 6, WARNING) + 4;
        y = paragraph("supplies", warningBottom + 9, INK);
        y = paragraph("ready", y + 3, 0xFFD8BEFF);
        imageHeight = y + 42;
        super.init();

        int buttonWidth = (imageWidth - 36) / 2;
        int buttonY = topPos + imageHeight - 33;
        addRenderableWidget(new MenuChoiceButton(leftPos + 14, buttonY, buttonWidth, KEY + "cancel",
                button -> onClose()));
        addRenderableWidget(new MenuChoiceButton(leftPos + imageWidth - 14 - buttonWidth, buttonY,
                buttonWidth, KEY + "enter", button -> {
                    if (minecraft.gameMode == null || minecraft.player == null || minecraft.player.containerMenu != menu) return;
                    button.active = false;
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, DigitalPortalMenu.ENTER);
                }));
    }

    private int paragraph(String key, int y, int color) {
        for (var line : font.split(Component.translatable(KEY + key), imageWidth - 40)) {
            lines.add(new Line(line, y, color));
            y += font.lineHeight + 3;
        }
        return y;
    }

    @Override public Component getNarrationMessage() {
        return title.copy().append(" ").append(Component.translatable(KEY + "stay"))
                .append(" ").append(Component.translatable(KEY + "warning"))
                .append(" ").append(Component.translatable(KEY + "supplies"));
    }

    // The parent renders its background again before widgets. Keep all shading behind our text.
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {}
    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xA0090614);
        int left = leftPos, right = left + imageWidth, bottom = topPos + imageHeight;
        int center = left + imageWidth / 2;
        g.fill(left, topPos, right, bottom, 0xFF8064A5);
        g.fillGradient(left + 1, topPos + 1, right - 1, bottom - 1, 0xFF2E2146, 0xFF171325);
        g.drawString(font, title, center - font.width(title) / 2, topPos + 12, 0xFFF1E2FF, false);
        int divider = topPos + 27;
        g.fill(left + 15, divider, right - 15, divider + 1, 0xFF644D85);
        g.fill(center - 3, divider - 1, center + 4, divider + 2, 0xFFB491EA);
        g.fill(center - 1, divider - 3, center + 2, divider + 4, 0xFFDCBCFF);
        g.fill(left + 14, topPos + warningTop, right - 14, topPos + warningBottom, 0xFF473037);
        for (Line line : lines) {
            g.drawString(font, line.text(), center - font.width(line.text()) / 2, topPos + line.y(), line.color(), false);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }
}
