package org.lts.tablens.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import org.lts.tablens.TabBoard;
import org.lts.tablens.TabLensClient;
import org.lts.tablens.TabLensConfig;
import org.lts.tablens.TabSource;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

abstract class LensPanel extends Screen {
    protected final Screen parent;
    protected final TabBoard board;
    protected TabLensConfig draft;
    protected int left;
    protected int inner;
    protected int split;
    protected int gap;
    private PanelButton previous;
    private PanelButton next;

    LensPanel(Component title, Screen parent, TabLensConfig config) {
        super(title);
        this.parent = parent;
        this.draft = config;
        board = parent instanceof LensPanel panel ? panel.board : new TabBoard(true);
    }

    static Component tr(String id, Object... args) {
        return Component.translatable("tablens." + id, args);
    }

    static Component old(String id, Object... args) {
        return Component.translatable("tabnamedimmer." + id, args);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        int panel = Math.clamp(width / 3, 164, 252);
        gap = panel < 200 ? 6 : 10;
        split = width - panel;
        left = split + gap;
        inner = panel - gap * 2;
        board.invalidate();
        int mid = split / 2;
        previous = action(Component.literal("<"), mid - 56, height - 26, 22, () -> board.turn(-1));
        next = action(Component.literal(">"), mid + 34, height - 26, 22, () -> board.turn(1));
        previous.setTooltip(Tooltip.create(Component.translatable("key.tabnamedimmer.previous")));
        next.setTooltip(Tooltip.create(Component.translatable("key.tabnamedimmer.next")));
        previous.visible = next.visible = board.hasPages();
    }

    protected PanelButton widget(Component name, int x, int y, int w, int h, PanelButton.Kind kind,
                                 Supplier<Component> text, BooleanSupplier selected, IntSupplier color, Runnable click) {
        return addRenderableWidget(new PanelButton(x, y, w, h, name, kind, text, selected, color, () -> {
            click.run();
            board.invalidate();
        }));
    }

    protected PanelButton action(Component text, int x, int y, int w, Runnable click) {
        return widget(text, x, y, w, 20, PanelButton.Kind.ACTION, null, null, null, click);
    }

    protected PanelButton tab(Component text, int x, int y, int w, boolean selected, Runnable click) {
        return widget(text, x, y, w, 20, PanelButton.Kind.TAB, null, () -> selected, null, click);
    }

    protected PanelButton footer(Component cancel, Runnable back, Component accept, Runnable save) {
        int half = (inner - 4) / 2;
        action(cancel, left, height - 26, half, back);
        return widget(accept, left + half + 4, height - 26, inner - half - 4, 20,
                PanelButton.Kind.PRIMARY, null, null, null, save);
    }

    protected void titleLine(GuiGraphicsExtractor g, String heading, String status, int color) {
        int available = inner - font.width(status) - 6;
        String label = font.width(heading) <= available ? heading :
                font.plainSubstrByWidth(heading, Math.max(0, available - font.width("…"))) + "…";
        g.text(font, label, left, 9, -1, false);
        g.text(font, status, left + inner - font.width(status), 9, color, false);
    }

    protected void hint(GuiGraphicsExtractor g, Component message, int y) {
        var lines = font.split(message, inner - 2);
        if (y + lines.size() * 11 > height - 34) return;
        for (var line : lines) {
            g.text(font, line, left + 1, y, 0xFFAEBACC, false);
            y += 11;
        }
    }

    protected abstract void drawPanel(GuiGraphicsExtractor g, int mouseX, int mouseY);

    protected boolean selectPlayer(String name) {
        return false;
    }

    protected boolean showPages() {
        return board.hasPages();
    }

    protected boolean sampling() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (minecraft.level == null) super.extractBackground(g, mouseX, mouseY, delta);
        else if (!sampling()) g.fill(split, 0, width, height, 0x44000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        var scores = minecraft.level == null ? null : minecraft.level.getScoreboard();
        board.render(g, (TabSource) minecraft.gui.hud.getTabList(), draft, 0, 0, split, height - 28, scores,
                scores == null ? null : scores.getDisplayObjective(DisplaySlot.LIST));
        g.fill(split, 0, width, height, 0xFA15191F);
        g.fill(split, 0, split + 1, height, 0xFF47505D);
        g.fill(left, height - 32, left + inner, height - 31, 0xFF353E4A);
        previous.visible = next.visible = showPages();
        if (showPages()) {
            g.fill(split / 2 - 56, height - 27, split / 2 + 56, height - 5, 0xDE171A20);
            g.centeredText(font, tr("pages"), split / 2, height - 20, -1);
        }
        drawPanel(g, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            String name = board.nameAt(event.x(), event.y());
            if (name != null && selectPlayer(name)) {
                board.invalidate();
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (x < split && vertical != 0 && board.hasPages()) {
            board.turn(vertical < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (board.hasPages() && !(getFocused() instanceof EditBox)) {
            int direction = TabLensClient.pageDirection(event);
            if (event.key() == InputConstants.KEY_PAGEDOWN) direction = 1;
            if (event.key() == InputConstants.KEY_PAGEUP) direction = -1;
            if (direction != 0) {
                board.turn(direction);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
