package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.menu.LuoshuMenu;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.StringJoiner;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

public final class LuoshuScreen extends AbstractContainerScreen<LuoshuMenu> {
    private static final ResourceLocation TABLE = texture("table");
    private static final ResourceLocation FILM = texture("film");
    private static final ResourceLocation PHOTO = texture("old_group_photo");
    // The negative has one upright orientation. All eight Lo Shu solutions develop the same print.
    private static final String NEGATIVE = "816357492";
    private static final int TILE = 48, STEP = TILE + 2, PRINT = TILE * 3;
    private static final int PAPER = 0xfffff1d2, BRASS = 0xfff3cb81, LIT = 0xffa3ffcf;
    private final NegativeButton[] buttons = new NegativeButton[9];
    private int selected = -1;
    private int pending = -1;
    private int pendingNumber;
    private long requestedAt;
    private long developedAt = -1;
    private int emulsion;
    private boolean shutterPlayed;

    public LuoshuScreen(LuoshuMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 192;
        imageHeight = 232;
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/gui/luoshu/" + name + ".png");
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("screen.mathmaster.luoshu." + key, args);
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < buttons.length; i++) {
            int cell = i;
            buttons[i] = addRenderableWidget(new NegativeButton(leftPos + 11 + i % 3 * STEP,
                    topPos + 40 + i / 3 * STEP, cell, button -> select(cell)));
        }
    }

    private void select(int cell) {
        if (cell == LuoshuMenu.CENTER || menu.developed() || menu.needsSpace() || pending >= 0 || minecraft.gameMode == null) return;
        if (selected == cell) {
            selected = -1;
        } else if (selected < 0 || menu.fragment(selected) == 0) {
            selected = menu.fragment(cell) == 0 ? -1 : cell;
        } else {
            // Wait for the server's view before accepting the next pair. No client inventory edits.
            pending = selected;
            pendingNumber = menu.fragment(selected);
            requestedAt = Util.getMillis();
            selected = -1;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, LuoshuMenu.swapId(pending, cell));
        }
    }

    // AbstractContainerScreen calls renderBackground before widgets. Suppress its second backdrop
    // and vanilla labels, so the photograph, text and buttons share one sharp, unscaled surface.
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {}
    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xa20c090c);
        g.blit(TABLE, leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
        // Mask the film perforations behind localized titles.
        g.fill(leftPos + 28, topPos + 7, leftPos + Math.min(184, 34 + font.width(title)), topPos + 18, 0xff613d28);
        label(g, title, 29, 8, 154, PAPER);

        long now = Util.getMillis();
        if (pending >= 0 && (menu.fragment(pending) != pendingNumber || now - requestedAt > 2000)) pending = -1;
        if (selected >= 0 && (menu.fragment(selected) == 0 || menu.developed() || menu.needsSpace())) selected = -1;
        if (menu.developed() && developedAt < 0) developedAt = now;
        long elapsed = developedAt < 0 ? 0 : now - developedAt;
        boolean showPrint = elapsed >= 300;
        emulsion = showPrint ? 0 : (int) (255 * elapsed / 300);
        int present = 0;
        for (NegativeButton button : buttons) {
            button.visible = !showPrint;
            button.sync(menu.fragment(button.cell));
            if (button.number > 0) present |= 1 << button.number;
        }
        if (showPrint) {
            drawPrint(g, elapsed);
        } else {
            drawPuzzle(g, present);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawPuzzle(GuiGraphics g, int present) {
        label(g, tr("target"), 11, 27, 104, BRASS);
        int lit = lamp(g, 0, 4, 138, 31) + lamp(g, 2, 2, 172, 31);
        for (int i = 0; i < 3; i++) {
            lit += lamp(g, i * 3, 1, 172, 64 + STEP * i);
            lit += lamp(g, i, 3, 35 + STEP * i, 199);
        }
        if (menu.needsSpace()) {
            label(g, tr("space"), 25, 215, 158, BRASS);
        } else if (selected >= 0) {
            label(g, tr("selected", menu.fragment(selected)), 25, 215, 158, LIT);
        } else if (Integer.bitCount(present) < 9) {
            StringJoiner missing = new StringJoiner(" ");
            for (int n = 1; n <= 9; n++) if ((present & (1 << n)) == 0) missing.add(Integer.toString(n));
            label(g, tr("missing", missing.toString()), 25, 215, 158, PAPER);
        } else {
            label(g, tr("lit", lit), 25, 215, 58, lit == 8 ? LIT : PAPER);
            if (!menu.developed()) label(g, tr("swap"), 88, 215, 95, BRASS);
        }
    }

    private int lamp(GuiGraphics g, int start, int step, int cx, int cy) {
        int a = menu.fragment(start);
        int b = menu.fragment(start + step);
        int c = menu.fragment(start + 2 * step);
        boolean complete = a > 0 && b > 0 && c > 0;
        int sum = a + b + c;
        boolean lit = complete && sum == 15;
        String value = complete ? Integer.toString(sum) : "-";
        int x = leftPos + cx, y = topPos + cy;
        if (lit) g.fill(x - 8, y - 5, x + 9, y + 6, 0xff203d37);
        g.drawString(font, value, x - font.width(value) / 2, y - 4, lit ? LIT : 0xffdbcbaf, false);
        return lit ? 1 : 0;
    }

    private void drawPrint(GuiGraphics g, long elapsed) {
        int x = leftPos + 24, y = topPos + 47;
        g.fill(leftPos + 7, topPos + 22, leftPos + 185, topPos + 208, 0xff33231a);
        Component name = Component.translatable("item.mathmaster.old_group_photo");
        label(g, name, Math.max(10, (imageWidth - font.width(name)) / 2), 29, 172, LIT);
        label(g, tr("received"), 25, 215, 158, PAPER);
        g.fill(x - 4, y - 4, x + PRINT + 4, y + PRINT + 4, 0xfff7e8c8);
        g.blit(PHOTO, x, y, 0, 0, PRINT, PRINT, PRINT, PRINT);
        // First lift the pale emulsion to reveal the negative, then let its tint give way to colour.
        if (elapsed < 1400) {
            float tint = Mth.clamp((1400 - elapsed) / 600f, 0f, 1f);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.setColor(1, 1, 1, tint);
            g.blit(FILM, x, y, 0, 0, PRINT, PRINT, PRINT, PRINT);
            g.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            if (elapsed < 800) {
                int alpha = (int) (255 * (800 - elapsed) / 500);
                g.fill(x, y, x + PRINT, y + PRINT, alpha << 24 | 0xffedcc);
            }
        }
        if (elapsed >= 1000 && !shutterPlayed) {
            shutterPlayed = true;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.LUOSHU_SHUTTER.get(), 1f));
        }
    }

    private void label(GuiGraphics g, Component text, int x, int y, int available, int color) {
        int excess = font.width(text) - available;
        if (excess <= 0) {
            g.drawString(font, text, leftPos + x, topPos + y, color, false);
            return;
        }
        double period = Math.max(excess * 0.5, 3);
        double progress = Math.sin(Math.PI / 2 * Math.cos(2 * Math.PI * Util.getMillis() / (period * 1000))) / 2 + 0.5;
        g.enableScissor(leftPos + x, topPos + y - 1, leftPos + x + available, topPos + y + font.lineHeight + 1);
        g.drawString(font, text, leftPos + x - (int) (progress * excess), topPos + y, color, false);
        g.disableScissor();
    }

    private final class NegativeButton extends Button {
        private final int cell;
        private int number = -1;

        private NegativeButton(int x, int y, int cell, OnPress press) {
            super(x, y, TILE, TILE, Component.empty(), press, DEFAULT_NARRATION);
            this.cell = cell;
            active = cell != LuoshuMenu.CENTER;
        }

        private void sync(int fragment) {
            active = cell != LuoshuMenu.CENTER && !menu.developed() && !menu.needsSpace()
                    && pending < 0 && (fragment != 0 || selected >= 0);
            if (number == fragment) return;
            number = fragment;
            setMessage(number == 0 ? tr("empty") : Component.translatable("item.mathmaster.photo_fragment_" + number));
        }

        private boolean target() {
            return active && selected >= 0 && selected != cell;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY();
            boolean chosen = selected == cell;
            boolean hover = active && (isHovered() || isFocused() && minecraft.getLastInputType().isKeyboard());
            if (number > 0) {
                int tile = NEGATIVE.indexOf('0' + number);
                g.blit(FILM, x, y, tile % 3 * TILE, tile / 3 * TILE, TILE, TILE, PRINT, PRINT);
                g.renderOutline(x, y, TILE, TILE, 0x90e8c584);
                g.fill(x, y, x + 14, y + 14, chosen ? LIT : 0xee281e19);
                String digit = Integer.toString(number);
                g.drawString(font, digit, x + (14 - font.width(digit)) / 2, y + 3,
                        chosen ? 0xff183529 : PAPER, false);
            }
            if (cell == LuoshuMenu.CENTER) {
                // The centre is locked even while the player is missing its negative.
                g.fill(x + TILE - 14, y, x + TILE, y + 14, 0xee281e19);
                g.renderOutline(x + TILE - 10, y + 2, 6, 6, BRASS);
                g.fill(x + TILE - 11, y + 6, x + TILE - 3, y + 12, BRASS);
                g.fill(x + TILE - 8, y + 8, x + TILE - 6, y + 10, 0xff281e19);
            }
            if (target()) g.renderOutline(x, y, TILE, TILE, BRASS);
            if (chosen || hover) g.renderOutline(x, y, TILE, TILE, chosen ? LIT : PAPER);
            if (chosen) g.renderOutline(x + 1, y + 1, TILE - 2, TILE - 2, LIT);
            if (hover && target()) g.renderOutline(x + 1, y + 1, TILE - 2, TILE - 2, PAPER);
            // Bleach the numbers and each half of the two-pixel seams before the full print appears.
            if (emulsion > 0) g.fill(x - 1, y - 1, x + TILE + 1, y + TILE + 1, emulsion << 24 | 0xffedcc);
        }
    }
}
