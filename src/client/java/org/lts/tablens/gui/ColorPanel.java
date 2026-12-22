package org.lts.tablens.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lts.tablens.TabLensClient;
import org.lts.tablens.TabLensConfig;

import java.awt.Color;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

final class ColorPanel extends LensPanel {
    private final int original;
    private final boolean originalEnabled;
    private final Consumer<Boolean> toggle;
    private final IntConsumer apply;
    private final float[] hsv = new float[3];
    private int rgb;
    private EditBox field;
    private PanelButton done;
    private PanelButton dropper;
    private boolean updating;
    private boolean picking;
    private boolean reading;
    private boolean error;
    private int bottom;

    ColorPanel(LensPanel parent, TabLensConfig config, int color, boolean enabled,
               Consumer<Boolean> toggle, IntConsumer apply) {
        super(tr("palette"), parent, config);
        original = color;
        originalEnabled = enabled;
        this.toggle = toggle;
        this.apply = apply;
        fromRgb(color);
    }

    static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    private void fromRgb(int value) {
        rgb = value & 0xFFFFFF;
        Color.RGBtoHSB(rgb >> 16, rgb >> 8 & 255, rgb & 255, hsv);
    }

    @Override
    protected void init() {
        super.init();
        int size = Math.min(inner * 2 / 3, height - 146);
        addRenderableWidget(new Spectrum(27, size, false));
        addRenderableWidget(new Spectrum(34 + size, 14, true));
        bottom = 56 + size;
        field = addRenderableWidget(new EditBox(font, left + 47, bottom, inner - 48, 18, tr("rgb")));
        field.setMaxLength(7);
        field.setValue(hex(rgb));
        field.setResponder(value -> {
            if (updating) return;
            boolean valid = value.matches("#?[0-9A-Fa-f]{6}");
            field.setTextColor(valid ? 0xFFFFFFFF : 0xFFFF8888);
            done.active = valid;
            if (valid) {
                fromRgb(Integer.parseInt(value.replace("#", ""), 16));
                preview(false);
            }
        });
        dropper = action(tr(picking ? "stop_pick" : "dropper"), left, bottom + 25, inner, () -> {
            error = false;
            picking = !picking;
            dropper.setMessage(tr(picking ? "stop_pick" : "dropper"));
        });
        done = footer(old("button.cancel"), this::onClose, tr("apply"), () -> {
            if (reading || !done.active) return;
            preview(true);
            super.onClose();
        });
    }

    private void preview(boolean syncField) {
        error = false;
        picking = false;
        dropper.setMessage(tr("dropper"));
        if (syncField) {
            updating = true;
            field.setValue(hex(rgb));
            field.setTextColor(-1);
            done.active = true;
            updating = false;
        }
        toggle.accept(true);
        apply.accept(rgb);
        board.invalidate();
    }

    @Override
    protected boolean showPages() {
        return !picking && !error && done.active && super.showPages();
    }

    @Override
    protected boolean sampling() {
        return picking;
    }

    @Override
    protected void drawPanel(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        titleLine(g, tr("palette").getString(), hex(rgb), 0xFFBBC7D6);
        g.fill(left, bottom, left + 20, bottom + 18, 0xFF000000 | original);
        g.fill(left + 20, bottom, left + 40, bottom + 18, 0xFF000000 | rgb);
        g.outline(left, bottom, 40, 18, 0xFFA0AAB8);
        if (bottom + 65 < height - 32) hint(g, tr("palette_hint"), bottom + 54);
        if (picking || error || !done.active) {
            Component status = tr(error ? "pick_error" : picking ? "eyedrop" : "rgb");
            var lines = font.split(status, split - 16);
            int y = height - 12 - lines.size() * 10;
            g.fill(3, y - 4, split - 3, height - 6, 0xF0171D26);
            for (var line : lines) {
                g.centeredText(font, line, split / 2, y, -1);
                y += 10;
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (reading) return true;
        if (picking && event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.x() < split) {
            double u = event.x() / width;
            double v = event.y() / height;
            reading = true;
            try {
                Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
                    int color;
                    try (image) {
                        int x = Math.clamp((int) (u * image.getWidth()), 0, image.getWidth() - 1);
                        int y = Math.clamp((int) (v * image.getHeight()), 0, image.getHeight() - 1);
                        color = image.getPixel(x, y);
                    }
                    minecraft.execute(() -> {
                        reading = false;
                        if (minecraft.gui.screen() != this || !picking) return;
                        fromRgb(color);
                        preview(true);
                    });
                });
            } catch (RuntimeException exception) {
                TabLensClient.LOGGER.warn("Could not sample a color", exception);
                reading = picking = false;
                dropper.setMessage(tr("dropper"));
                error = true;
            }
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getFocused() instanceof Spectrum spectrum && spectrum.keyPressed(event)) return true;
        if (picking && event.key() == InputConstants.KEY_ESCAPE) {
            picking = false;
            dropper.setMessage(tr("dropper"));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        picking = false;
        toggle.accept(originalEnabled);
        apply.accept(original);
        board.invalidate();
        super.onClose();
    }

    private final class Spectrum extends AbstractWidget {
        private final boolean hue;

        Spectrum(int y, int h, boolean hue) {
            super(left, y, inner, h, tr(hue ? "hue" : "saturation"));
            this.hue = hue;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
            int x = getX();
            int y = getY();
            for (int i = 0; i < width; i++) {
                float t = (float) i / (width - 1);
                int color = Color.HSBtoRGB(hue ? t : hsv[0], hue ? 1 : t, 1);
                if (hue) g.fill(x + i, y, x + i + 1, y + height, color);
                else g.fillGradient(x + i, y, x + i + 1, y + height, color, 0xFF000000);
            }
            if (isFocused()) g.outline(x - 2, y - 2, width + 4, height + 4, -1);
            int px = x + Math.round((width - 1) * hsv[hue ? 0 : 1]);
            int py = hue ? y : y + Math.round((height - 1) * (1 - hsv[2])) - 3;
            int h = hue ? height : 7;
            g.outline(px - 3, py, 7, h, 0xFF000000);
            g.outline(px - 2, py + 1, 5, h - 2, -1);
        }

        private void change(double x, double y) {
            hsv[hue ? 0 : 1] = Math.clamp((float) (x - getX()) / (width - 1), 0f, 1f);
            if (!hue) hsv[2] = 1 - Math.clamp((float) (y - getY()) / (height - 1), 0f, 1f);
            rgb = Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]) & 0xFFFFFF;
            preview(true);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean twice) {
            change(event.x(), event.y());
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy) {
            change(event.x(), event.y());
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
        if (getFocused() instanceof Spectrum spectrum && spectrum.keyPressed(event)) return true;
            int dx = event.key() == InputConstants.KEY_LEFT ? -1 : event.key() == InputConstants.KEY_RIGHT ? 1 : 0;
            int dy = event.key() == InputConstants.KEY_UP ? -1 : event.key() == InputConstants.KEY_DOWN ? 1 : 0;
            if (dx == 0 && (dy == 0 || hue)) return false;
            change(getX() + (width - 1) * hsv[hue ? 0 : 1] + dx, getY() + (height - 1) * (1 - hsv[2]) + dy);
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
