package com.freshfish.mathmaster.client.dialogue;

import com.freshfish.mathmaster.dialogue.DialogueScript;
import java.util.List;
import java.util.Objects;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** Visual presentation of a dialogue whose choices and lifetime are owned by its caller. */
public final class DialogueScreen extends Screen {
    private static final int MARGIN = 10;
    private static final int STAGE_TOP = 32;
    private static final int LINE_HEIGHT = 11;
    private static final int PAPER = 0xFFF7EBE0;
    private static final int INK = 0xFF352734;
    private static final int EDGE = 0xFFAB817E;
    private static final int SECONDARY_INK = 0xFF644C60;

    @FunctionalInterface
    public interface Select {
        void submit(DialogueScreen screen, String node, int choice);
    }

    private final DialogueScript script;
    private final Select select;
    private final Runnable close;
    private final DialogueStage stage = new DialogueStage();
    private DialogueScript.Node current;
    private List<FormattedCharSequence> lines = List.of();
    private int page;
    private int elapsed;
    private boolean waiting;
    private int left;
    private int span;
    private int bottom;
    private int panelTop;
    private int linesPerPage;
    private Button preferredFocus;

    public DialogueScreen(DialogueScript script, String initialNode, Select select, Runnable close) {
        super(Component.translatable(script.title()));
        this.script = script;
        this.select = select;
        this.close = close;
        current = requireNode(initialNode);
    }

    /** Apply the caller's accepted node after a choice. */
    public void showNode(String id) {
        current = requireNode(id);
        waiting = false;
        page = 0;
        elapsed = 0;
        reflow();
    }

    private DialogueScript.Node requireNode(String id) {
        return Objects.requireNonNull(script.nodes().get(id), "Unknown dialogue node " + id);
    }

    @Override protected void init() {
        span = Math.min(620, Math.max(1, width - 2 * MARGIN));
        left = (width - span) / 2;
        bottom = height - MARGIN;
        linesPerPage = height >= 220 ? 4 : 3;
        panelTop = bottom - (51 + linesPerPage * LINE_HEIGHT);
        reflow();
    }

    private void reflow() {
        lines = font.split(Component.translatable(current.text()), Math.max(1, span - 24));
        page = Math.min(page, pages() - 1);
        rebuildButtons();
    }

    private int pages() {
        return Math.max(1, (lines.size() + linesPerPage - 1) / linesPerPage);
    }

    private int right() { return left + span; }
    private int stageHeight() { return panelTop - STAGE_TOP - 8; }
    private boolean choosing() { return !current.choices().isEmpty() && page == pages() - 1; }

    private void rebuildButtons() {
        clearWidgets();
        var closeButton = new DialogueButton(right() - 74, MARGIN, 74, 17,
                Component.translatable("gui.mathmaster.dialogue.close"), button -> onClose());
        addRenderableWidget(closeButton);
        Button initial = null;
        if (choosing()) {
            int w = span / 2 - 6;
            int count = current.choices().size();
            int h = Mth.clamp((stageHeight() - (count - 1) * 3) / count, 12, 22);
            int top = STAGE_TOP + Math.max(0, (stageHeight() - count * (h + 3) + 3) / 2);
            for (int i = 0; i < count; i++) {
                int option = i;
                Button button = new DialogueButton(right() - w, top + i * (h + 3), w, h,
                        Component.translatable(current.choices().get(i).text()), ignored -> submit(option));
                button.active = !waiting;
                addRenderableWidget(button);
                if (initial == null) initial = button;
            }
        } else {
            boolean ending = page == pages() - 1 && current.next().isEmpty();
            initial = new DialogueButton(right() - 98, bottom - 23, 90, 17, Component.translatable(ending
                    ? "gui.mathmaster.dialogue.finish" : "gui.mathmaster.dialogue.continue"), button -> advance());
            initial.active = !waiting;
            addRenderableWidget(initial);
        }
        preferredFocus = waiting ? closeButton : initial;
        setInitialFocus(preferredFocus);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        boolean handled = super.mouseClicked(x, y, button);
        if (handled && minecraft.screen == this && !children().contains(getFocused())) {
            // The vanilla click handler may focus a button that the click just replaced.
            setInitialFocus(preferredFocus);
        }
        return handled;
    }

    private void advance() {
        if (waiting) return;
        if (page + 1 < pages()) {
            page++;
            rebuildButtons();
        } else {
            submit(DialogueScript.CONTINUE);
        }
    }

    private void submit(int choice) {
        if (waiting || current.target(choice).isEmpty()) return;
        waiting = true;
        rebuildButtons();
        select.submit(this, current.id(), choice);
    }

    @Override public void tick() {
        if (current.duration() > 0 && elapsed < current.duration()) {
            if (++elapsed == current.duration() && pages() == 1) advance();
        }
    }

    @Override public void onClose() { close.run(); }
    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Screen.render calls this after our content in 1.21.1; skip the default blur.
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xD0161119);
        switch (current.presentation()) {
            case TITLE -> renderTitle(graphics, partialTick);
            case LINE, IMAGE -> {
                renderStage(graphics, partialTick);
                renderPanel(graphics);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderTitle(GuiGraphics graphics, float partialTick) {
        float fade = cutsceneFade(partialTick);
        int alpha = Math.max(16, Math.round(fade * 255));
        int top = (height - Math.min(linesPerPage, lines.size() - page * linesPerPage) * LINE_HEIGHT) / 2;
        for (int index = firstLine(); index < endLine(); index++) {
            var line = lines.get(index);
            graphics.drawString(font, line, (width - font.width(line)) / 2,
                    top + (index - firstLine()) * LINE_HEIGHT, (alpha << 24) | 0xF7EBE0, false);
        }
    }

    private void renderStage(GuiGraphics graphics, float partialTick) {
        var actor = script.actors().get(current.actor());
        if (actor == null || stageHeight() < 9) return;
        boolean player = actor instanceof DialogueScript.PlayerActor;
        int maxWidth = current.presentation() == DialogueScript.Presentation.IMAGE ? span : player ? 340 : 260;
        int w = Math.min(maxWidth,
                current.choices().isEmpty() ? span : span / 2 - 6);
        int stageBottom = STAGE_TOP + stageHeight();
        int h = player ? Math.min(stageHeight() + 4, w) : stageHeight();
        int y = stageBottom - h;
        int x = current.choices().isEmpty() ? left + (span - w) / 2 : left;
        graphics.fill(x, y, x + w, stageBottom, EDGE);
        graphics.fill(x + 1, y + 1, x + w - 1, stageBottom - 1, 0xFF302531);
        stage.render(graphics, actor, x + 4, y + 4, w - 8, h - 8, cutsceneFade(partialTick));
    }

    private float cutsceneFade(float partialTick) {
        if (current.duration() == 0) return 1;
        return Mth.clamp((elapsed + partialTick + 2) / 9, 0, 1);
    }

    private void renderPanel(GuiGraphics graphics) {
        graphics.fill(left, panelTop, right(), bottom, PAPER);
        graphics.fill(left, panelTop, right(), panelTop + 2, EDGE);
        if (!current.speaker().isEmpty()) {
            boolean player = current.speaker().equals("$player");
            Component name = player && minecraft.player != null ? minecraft.player.getName()
                    : Component.translatable(current.speaker());
            String label = font.substrByWidth(name, span - 24).getString();
            int x = player ? right() - 12 - font.width(label) : left + 12;
            graphics.drawString(font, label, x, panelTop + 8, SECONDARY_INK, false);
        }
        for (int index = firstLine(); index < endLine(); index++) {
            graphics.drawString(font, lines.get(index), left + 12, panelTop + 23 + (index - firstLine()) * LINE_HEIGHT, INK, false);
        }
        if (pages() > 1) {
            graphics.drawString(font, Component.translatable("gui.mathmaster.dialogue.page", page + 1, pages()),
                    left + 12, bottom - 19, SECONDARY_INK, false);
        }
    }

    private int firstLine() { return page * linesPerPage; }
    private int endLine() { return Math.min(lines.size(), firstLine() + linesPerPage); }

    private static final class DialogueButton extends Button {
        private DialogueButton(int x, int y, int width, int height, Component label, OnPress press) {
            super(x, y, width, height, label, press, DEFAULT_NARRATION);
        }

        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY();
            int border = isHoveredOrFocused() && active ? 0xFF84566F : EDGE;
            int fill = isHoveredOrFocused() && active ? 0xFFE7C8D2 : PAPER;
            graphics.fill(x, y, x + getWidth(), y + getHeight(), border);
            graphics.fill(x + 1, y + 1, x + getWidth() - 1, y + getHeight() - 1, fill);
            renderLabel(graphics, Minecraft.getInstance().font, active ? INK : SECONDARY_INK);
        }

        private void renderLabel(GuiGraphics graphics, Font font, int color) {
            var label = getMessage();
            int labelWidth = font.width(label);
            int y = getY() + (getHeight() - 9) / 2 + 1;
            int margin = 5;
            int excess = labelWidth - (getWidth() - 2 * margin);
            if (excess <= 0) {
                graphics.drawString(font, label, getX() + (getWidth() - labelWidth) / 2, y, color, false);
                return;
            }
            double seconds = Util.getMillis() / 1000.0;
            double period = Math.max(excess * .5, 3);
            double progress = Math.sin(Math.PI / 2 * Math.cos(2 * Math.PI * seconds / period)) / 2 + .5;
            int x = getX() + margin;
            graphics.enableScissor(x, getY(), getX() + getWidth() - margin, getY() + getHeight());
            graphics.drawString(font, label, x - (int) (progress * excess), y, color, false);
            graphics.disableScissor();
        }
    }
}
