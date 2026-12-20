package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.menu.ZenosDreamExitMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ZenosDreamExitScreen extends AbstractContainerScreen<ZenosDreamExitMenu> {
    private static final String KEY = "menu.mathmaster.zenos_dream_exit.";
    private static final Component PROMPT = Component.translatable(KEY + "prompt");
    private static final int INK = 0xFFF1E7F8;
    private static final int PAPER = 0xFF2C2438;

    public ZenosDreamExitScreen(ZenosDreamExitMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        imageWidth = Math.min(280, width - 20);
        imageHeight = 103;
        super.init();
        int buttonWidth = (imageWidth - 30) / 2;
        addRenderableWidget(new MenuChoiceButton(leftPos + 10, topPos + 72, buttonWidth, KEY + "exchange",
                button -> choose(ZenosDreamExitMenu.EXCHANGE)));
        addRenderableWidget(new MenuChoiceButton(leftPos + 20 + buttonWidth, topPos + 72, buttonWidth, KEY + "leave",
                button -> choose(ZenosDreamExitMenu.LEAVE)));
    }

    private void choose(int action) {
        if (minecraft != null && minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }

    @Override public void onClose() { choose(ZenosDreamExitMenu.LEAVE); }

    // The container render path calls renderBackground before its widgets. Keep the panel and text sharp.
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {}
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x80000000);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF78638C);
        graphics.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + imageHeight - 1, PAPER);
        drawLine(graphics, title, topPos + 12, INK);
        drawLine(graphics, PROMPT, topPos + 33, INK);
        var result = menu.result();
        if (result != ZenosDreamExitMenu.Result.DONE)
            drawLine(graphics, Component.translatable(KEY + result.key()), topPos + 52, 0xFFFFC0A8);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawLine(GuiGraphics graphics, Component text, int y, int color) {
        for (var line : font.split(text, imageWidth - 20)) {
            graphics.drawString(font, line, width / 2 - font.width(line) / 2, y, color, false);
            y += font.lineHeight;
        }
    }
}
