package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.imprint.EquipmentImprint;
import com.freshfish.mathmaster.imprint.ImprintAffix;
import com.freshfish.mathmaster.imprint.ImprintDistribution;
import com.freshfish.mathmaster.menu.DistributionImprinterMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class DistributionImprinterScreen extends AbstractContainerScreen<DistributionImprinterMenu> {
    private static final String KEY = "imprint.mathmaster.ui.";
    private static final ImprintDistribution[] MODES = ImprintDistribution.values();
    private static final int INK = 0xffedf4f6;
    private static final int MUTED = 0xffa7b9c5;
    private static final int TEAL = 0xff74e1cb;
    private static final int AMBER = 0xffffca75;
    private static final int BORDER = 0xff3b5360;
    private static final int CHART_X = 156;
    private static final int CHART_WIDTH = 140;
    private static final int CHART_TOP = 66;
    private static final int CHART_BOTTOM = 103;

    private final BenchButton[] tabs = new BenchButton[MODES.length];
    private BenchButton apply;
    private BenchButton remove;
    private Forecast forecast;
    private ImprintDistribution.Preview preview;

    public DistributionImprinterScreen(DistributionImprinterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 308;
        imageHeight = 236;
    }

    @Override
    protected void init() {
        super.init();
        for (ImprintDistribution mode : MODES) {
            int index = mode.ordinal();
            BenchButton tab = new BenchButton(leftPos + 9 + index * 73, topPos + 27, 71, 17,
                    tr(mode.key()), button -> click(index));
            tab.setTooltip(Tooltip.create(tr("tab_hint", mode.minimumIq(), coreRequirement(mode))));
            tabs[index] = addRenderableWidget(tab);
        }
        apply = addRenderableWidget(new BenchButton(leftPos + 9, topPos + 128, 137, 16,
                tr("draw_affixes"), button -> click(menu.confirming() ? DistributionImprinterMenu.CONFIRM_REMOVAL : DistributionImprinterMenu.DRAW)));
        remove = addRenderableWidget(new BenchButton(leftPos + 152, topPos + 128, 147, 16,
                tr("remove"), button -> click(menu.confirming() ? DistributionImprinterMenu.CANCEL_REMOVAL : DistributionImprinterMenu.ARM_REMOVAL)));
    }

    private void click(int action) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.buttonId(action));
        }
    }

    // The vanilla container renderer calls renderBackground before the widgets. The scrim and panel
    // are already drawn here, so suppress the default blur to keep the text, slots and buttons sharp.
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {}
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        EquipmentImprint imprint = menu.imprint();
        for (BenchButton tab : tabs) tab.active = !menu.confirming();
        for (ImprintDistribution mode : MODES) tabs[mode.ordinal()].selected = mode == menu.distribution();
        apply.active = menu.confirming() || menu.canDraw();
        apply.destructive = menu.confirming();
        apply.setMessage(tr(menu.confirming() ? "confirm" : imprint == null ? "draw_affixes" : "draw_multiplier"));
        remove.active = imprint != null;
        remove.setMessage(tr(menu.confirming() ? "cancel" : imprint != null && imprint.active() ? "remove_multiplier" : "remove"));

        graphics.fill(0, 0, width, height, 0xad080e16);
        frame(graphics, leftPos, topPos, imageWidth, imageHeight, 0xff182630, BORDER);
        fit(graphics, title, 10, 11, 200, INK);
        Component iq = tr("base_iq", menu.baseIq());
        fit(graphics, iq, imageWidth - 11 - font.width(iq), 11, 92, TEAL);
        panel(graphics, 9, 49, 137, 79);
        panel(graphics, 152, 49, 147, 75);
        for (Slot slot : menu.slots) {
            frame(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18, 0xff111b23, BORDER);
        }
        drawEquipment(graphics, imprint);
        drawForecast(graphics, imprint);
        fit(graphics, playerInventoryTitle, DistributionImprinterMenu.INVENTORY_X, 146, 162, MUTED);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (hoveredSlot != null && hoveredSlot.hasItem()) renderTooltip(graphics, mouseX, mouseY);
        else drawDashboardTooltip(graphics, imprint, mouseX, mouseY);
    }

    private void drawEquipment(GuiGraphics graphics, EquipmentImprint imprint) {
        centered(graphics, tr("equipment"), 50, 71, 65, MUTED);
        centered(graphics, tr("cores"), 110, 71, 65, MUTED);
        if (imprint == null) {
            if (!menu.equipment().isEmpty()) fit(graphics, tr("blank"), 14, 92, 123, MUTED);
            return;
        }
        List<ImprintAffix> affixes = imprint.affixes();
        for (int index = 0; index < affixes.size(); index++) {
            ImprintAffix affix = affixes.get(index);
            int y = 80 + index * 8;
            Component value = imprint.active() ? affix.valueLabel(imprint.multiplier()) : Component.empty();
            int valueWidth = Math.min(51, font.width(value));
            fit(graphics, affix.label(), 14, y, 121 - valueWidth, INK);
            fit(graphics, value, 140 - valueWidth, y, valueWidth, affix.isAttribute() ? TEAL : AMBER);
        }
    }

    private void drawForecast(GuiGraphics graphics, EquipmentImprint imprint) {
        ImprintDistribution mode = menu.distribution();
        int poolSize = ImprintAffix.pool(menu.equipment()).size();
        Forecast next = new Forecast(mode, menu.baseIq(), menu.cores(), imprint == null ? poolSize : 0);
        boolean canPreview = poolSize > 0 && !menu.confirming() && (imprint == null || !imprint.active())
                && mode.available(next.iq(), next.cores());
        if (!canPreview) {
            forecast = null;
            preview = null;
        } else if (!next.equals(forecast)) {
            forecast = next;
            preview = mode.preview(next.iq(), next.cores(), next.poolSize());
        }

        Component heading = tr(imprint == null ? "step_one" : imprint.active() ? "activated" : "step_two");
        fit(graphics, heading, CHART_X, 53, CHART_WIDTH, TEAL);
        if (menu.confirming()) {
            fit(graphics, tr(imprint != null && imprint.active() ? "confirm_multiplier" : "confirm_affixes"), CHART_X, 72, CHART_WIDTH, AMBER);
            fit(graphics, tr(imprint != null && imprint.active() ? "keep_affixes" : "keep_equipment"), CHART_X, 87, CHART_WIDTH, INK);
        } else if (preview != null) {
            drawBars(graphics);
        } else if (imprint != null && imprint.active()) {
            fit(graphics, tr("applied_multiplier", imprint.multiplier()), CHART_X, 71, CHART_WIDTH, AMBER);
            fit(graphics, tr("shared"), CHART_X, 87, CHART_WIDTH, INK);
        } else if (menu.receipt() != DistributionImprinterMenu.Receipt.NONE) {
            fit(graphics, receipt(imprint), CHART_X, 72, CHART_WIDTH, INK);
            fit(graphics, tr(imprint == null ? "hint_first" : "hint_second"), CHART_X, 88, CHART_WIDTH, MUTED);
        } else {
            Component status = poolSize == 0 ? tr("insert_equipment") : menu.baseIq() < mode.minimumIq()
                    ? tr("need_iq", mode.minimumIq()) : tr("need_cores", coreRequirement(mode));
            fit(graphics, status, CHART_X, 72, CHART_WIDTH, INK);
        }
    }

    private Component receipt(EquipmentImprint imprint) {
        return switch (menu.receipt()) {
            case AFFIX_DRAW -> tr("affix_result", menu.result(), imprint == null ? 0 : imprint.affixes().size());
            case MULTIPLIER_DRAW -> tr("multiplier_zero");
            case MULTIPLIER_REMOVED -> tr("multiplier_removed");
            case AFFIXES_REMOVED -> tr("affixes_removed");
            case NONE -> Component.empty();
        };
    }

    private void drawBars(GuiGraphics graphics) {
        double[] masses = preview.masses();
        double peak = 0;
        for (double mass : masses) peak = Math.max(peak, mass);
        int y = topPos + CHART_BOTTOM;
        graphics.fill(leftPos + CHART_X, y, leftPos + CHART_X + CHART_WIDTH, y + 1, BORDER);
        for (int index = 0; index < masses.length; index++) {
            int x1 = CHART_X + index * CHART_WIDTH / masses.length;
            int x2 = CHART_X + (index + 1) * CHART_WIDTH / masses.length;
            int bar = masses[index] > 0 ? Math.max(1, (int) Math.round(masses[index] / peak * (CHART_BOTTOM - CHART_TOP))) : 0;
            boolean tail = preview.groupedTail() && index == masses.length - 1;
            int color = index == 0 ? 0xffaa7882 : tail ? AMBER : TEAL;
            if (bar > 0) graphics.fill(leftPos + x1 + 2, y - bar, leftPos + x2 - 2, y, color);
            if (masses.length <= 7 || index % 2 == 0 || index == masses.length - 1) {
                Component label = Component.literal(tail ? index + "+" : Integer.toString(index));
                if (tail) fit(graphics, label, CHART_X + CHART_WIDTH - font.width(label), 105, CHART_WIDTH, color);
                else centered(graphics, label, (x1 + x2) / 2, 105, x2 - x1 + 1, MUTED);
            }
        }
        fit(graphics, tr("moments", fixed(preview.mean()), fixed(preview.variance())), CHART_X, 115, 91, INK);
        Component failure = tr("zero", percent(masses[0]));
        fit(graphics, failure, CHART_X + CHART_WIDTH - font.width(failure), 115, 48, AMBER);
    }

    private void drawDashboardTooltip(GuiGraphics graphics, EquipmentImprint imprint, int mouseX, int mouseY) {
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        if (preview != null && x >= CHART_X && x < CHART_X + CHART_WIDTH && y >= CHART_TOP && y <= 113) {
            int index = Math.min(preview.masses().length - 1, ((x - CHART_X + 1) * preview.masses().length - 1) / CHART_WIDTH);
            Component range = preview.groupedTail() && index == preview.masses().length - 1
                    ? tr("tail", index) : Component.literal(Integer.toString(index));
            graphics.renderTooltip(font, tr(forecast.poolSize() > 0 ? "affix_probability" : "multiplier_probability",
                    range, percent(preview.masses()[index])), mouseX, mouseY);
        } else if (imprint != null && x >= 14 && x < 141 && y >= 80 && y < 80 + 8 * imprint.affixes().size()) {
            ImprintAffix affix = imprint.affixes().get((y - 80) / 8);
            Component detail = imprint.active() && !affix.isAttribute()
                    ? Component.translatable("imprint.mathmaster.tooltip." + affix.getSerializedName(), affix.valueLabel(imprint.multiplier()))
                    : tr(imprint.active() ? "affix_active" : "affix_dormant", affix.label(), affix.valueLabel(imprint.multiplier()));
            graphics.renderTooltip(font, List.of(detail), Optional.empty(), mouseX, mouseY);
        }
    }

    private void panel(GuiGraphics graphics, int x, int y, int w, int h) {
        frame(graphics, leftPos + x, topPos + y, w, h, 0xff14212b, 0xff2b424f);
    }

    private void centered(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        fit(graphics, text, x - Math.min(maxWidth, font.width(text)) / 2, y, maxWidth, color);
    }

    private void fit(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        if (maxWidth <= 0) return;
        if (font.width(text) <= maxWidth) {
            graphics.drawString(font, text, leftPos + x, topPos + y, color, false);
        } else {
            graphics.drawString(font, font.plainSubstrByWidth(text.getString(), maxWidth - font.width("…")) + "…",
                    leftPos + x, topPos + y, color, false);
        }
    }

    private static void frame(GuiGraphics graphics, int x, int y, int w, int h, int color, int edge) {
        graphics.fill(x, y, x + w, y + h, edge);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
    }

    private static Component tr(String key, Object... arguments) {
        return Component.translatable(KEY + key, arguments);
    }

    private static Component coreRequirement(ImprintDistribution mode) {
        return mode.minimumCores() == mode.maximumCores() ? Component.literal(Integer.toString(mode.minimumCores()))
                : tr("range", mode.minimumCores(), mode.maximumCores());
    }

    private static String fixed(double value) { return String.format(Locale.ROOT, "%.2f", value); }

    private static String percent(double p) {
        if (p > 0 && p < 0.0001) return "<0.01%";
        if (p < 1 && p > 0.9999) return ">99.99%";
        return fixed(100 * p) + "%";
    }

    private record Forecast(ImprintDistribution distribution, int iq, int cores, int poolSize) {}

    private static final class BenchButton extends Button {
        private boolean selected;
        private boolean destructive;

        private BenchButton(int x, int y, int w, int h, Component label, OnPress press) {
            super(x, y, w, h, label, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int background = !active ? 0xff24343f : destructive ? 0xff633f3e
                    : selected ? 0xff276455 : isHoveredOrFocused() ? 0xff385965 : 0xff29414f;
            int edge = destructive ? AMBER : isFocused() || selected ? TEAL : BORDER;
            frame(graphics, getX(), getY(), getWidth(), getHeight(), background, edge);
            renderString(graphics, net.minecraft.client.Minecraft.getInstance().font, active ? INK : MUTED);
        }

        @Override
        public void renderString(GuiGraphics graphics, Font font, int color) {
            int x = getX();
            int y = getY();
            int labelWidth = font.width(getMessage());
            int baseline = y + (getHeight() - font.lineHeight) / 2 + 1;
            int excess = labelWidth - (getWidth() - 8);
            if (excess <= 0) {
                graphics.drawString(font, getMessage(), x + (getWidth() - labelWidth) / 2, baseline, color, false);
            } else {
                double seconds = Util.getMillis() / 1000.0;
                double period = Math.max(excess * 0.5, 3);
                double progress = Math.sin(Math.PI / 2 * Math.cos(2 * Math.PI * seconds / period)) / 2 + 0.5;
                graphics.enableScissor(x + 4, y, x + getWidth() - 4, y + getHeight());
                graphics.drawString(font, getMessage(), x + 4 - (int) (progress * excess), baseline, color, false);
                graphics.disableScissor();
            }
        }
    }
}
