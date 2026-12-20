package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.item.StudyNoteItem;
import com.freshfish.mathmaster.axiom.AxiomCaseContents;
import com.freshfish.mathmaster.menu.AxiomCaseMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class AxiomCaseScreen extends AbstractContainerScreen<AxiomCaseMenu> {
    public AxiomCaseScreen(AxiomCaseMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = AxiomCaseMenu.IMAGE_HEIGHT;
        this.inventoryLabelY = 128;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xA0101010);
        this.renderBg(graphics, partialTick, mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1.21.1 container render calls this before widgets/items. The shade/panels are
        // explicitly drawn above so no default background or later blur can redraw them.
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int right = this.leftPos + this.imageWidth;
        int bottom = this.topPos + this.imageHeight;
        graphics.fill(this.leftPos, this.topPos, right, bottom, 0xFF4B3828);
        graphics.fill(this.leftPos + 3, this.topPos + 3, right - 3, this.topPos + 58, 0xFF30251C);
        graphics.fill(this.leftPos + 3, this.topPos + 58, right - 3, this.topPos + 98, 0xFF242B29);
        graphics.fill(this.leftPos + 3, this.topPos + 98, right - 3, this.topPos + 123, 0xFF211B18);
        graphics.fill(this.leftPos + 3, this.topPos + 123, right - 3, bottom - 3, 0xFFC6C0B2);
        graphics.fill(this.leftPos + 8, this.topPos + 58, right - 8, this.topPos + 59, 0xFF71674D);
        graphics.fill(this.leftPos, this.topPos, right, this.topPos + 2, 0xFFD3B568);
        graphics.fill(this.leftPos, bottom - 2, right, bottom, 0xFF6A4D2D);

        for (int index = 0; index < this.menu.slots.size(); index++) {
            var slot = this.menu.slots.get(index);
            int slotColor = 0xFF8B8579;
            if (index < this.menu.getCapacity()) {
                int emptyColor = index < this.menu.getSectionCapacity() ? 0xFF766044 : 0xFF4D6860;
                slotColor = StudyNoteItem.getAxiom(slot.getItem())
                        .map(axiom -> darken(axiom.category().color())).orElse(emptyColor);
            }
            drawSlot(graphics, this.leftPos + slot.x, this.topPos + slot.y, slotColor);
        }
    }

    private static void drawSlot(GuiGraphics graphics, int x, int y, int innerColor) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF514A40);
        graphics.fill(x, y, x + 17, y + 17, 0xFFE9DFC9);
        graphics.fill(x + 1, y + 1, x + 17, y + 17, innerColor);
    }

    private static int darken(int color) {
        int red = ((color >> 16) & 255) * 2 / 3;
        int green = ((color >> 8) & 255) * 2 / 3;
        int blue = (color & 255) * 2 / 3;
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        centered(graphics, this.title, 8, 0xFFF0DFA9);
        centered(graphics, Component.translatable("screen.mathmaster.axiom_case.active_slots",
                this.menu.getStoredCount(true), this.menu.getSectionCapacity()), 23, 0xFFE4C783);
        centered(graphics, Component.translatable("screen.mathmaster.axiom_case.passive_slots",
                this.menu.getStoredCount(false), this.menu.getSectionCapacity()), 61, 0xFFBDD7C7);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
                0xFF403A32, false);
        Component hint = null;
        int hintColor = 0xFFFF9999;
        var conflict = this.menu.carriedConflictCategory();
        if (conflict != null) {
            hint = Component.translatable("screen.mathmaster.axiom_case.active_conflict",
                    Component.translatable(conflict.translationKey()).withStyle(conflict.formatting()));
        } else if (this.hoveredSlot != null && this.hoveredSlot.index < this.menu.getCapacity()
                && !this.menu.getCarried().isEmpty()) {
            boolean active = this.hoveredSlot.index < this.menu.getSectionCapacity();
            var carried = StudyNoteItem.getAxiom(this.menu.getCarried());
            if (carried.isEmpty() || !AxiomCaseContents.accepts(carried.get(), active)) {
                hint = Component.translatable(active ? "screen.mathmaster.axiom_case.only_active"
                        : "screen.mathmaster.axiom_case.only_passive");
            }
        }
        if (hint == null) return;
        var lines = this.font.split(hint, 156);
        for (int line = 0; line < Math.min(2, lines.size()); line++) {
            var text = lines.get(line);
            graphics.drawString(this.font, text, (this.imageWidth - this.font.width(text)) / 2,
                    102 + line * 10, hintColor, false);
        }
    }

    private void centered(GuiGraphics graphics, Component text, int y, int color) {
        graphics.drawString(this.font, text, (this.imageWidth - this.font.width(text)) / 2, y, color, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
