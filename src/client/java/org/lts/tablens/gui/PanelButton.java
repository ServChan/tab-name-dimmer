package org.lts.tablens.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

final class PanelButton extends Button {
    enum Kind { ACTION, PRIMARY, TAB, VALUE, SWITCH, SWATCH, ROW }

    private final Kind kind;
    private final Supplier<Component> display;
    private final BooleanSupplier selected;
    private final IntSupplier color;

    PanelButton(int x, int y, int w, int h, Component name, Kind kind, Supplier<Component> display,
                BooleanSupplier selected, IntSupplier color, Runnable action) {
        super(x, y, w, h, name, b -> action.run(), DEFAULT_NARRATION);
        this.kind = kind;
        this.display = display;
        this.selected = selected;
        this.color = color;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        var font = Minecraft.getInstance().font;
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean checked = selected != null && selected.getAsBoolean();
        boolean hot = active && isHoveredOrFocused();
        boolean bright = kind == Kind.PRIMARY && active;
        int text = !active ? 0xFF88919C : bright ? 0xFF151920 : 0xFFF0F3F7;
        int edge = isFocused() ? 0xFFFFFFFF : hot ? 0xFFB2BDCA : 0xFF47505D;
        int surface = bright ? (hot ? -1 : 0xFFDFE5ED) : hot ? 0xFF394350 : 0xFF282F39;
        if (kind == Kind.TAB || kind == Kind.ROW) {
            g.fill(x, y, x + w, y + h, hot || checked ? 0xFF323B48 : 0xFF1E242D);
            if (isFocused()) g.outline(x, y, w, h, -1);
            if (checked && kind == Kind.TAB) g.fill(x, y + h - 2, x + w, y + h, -1);
            if (checked && kind == Kind.ROW) g.fill(x, y, x + 2, y + h, 0xFF8EE6B6);
            if (!checked && !hot && kind == Kind.TAB) text = 0xFFB4BFCE;
        } else if (kind == Kind.SWITCH) {
            int cy = y + h / 2;
            g.fill(x, cy - 7, x + w, cy + 7, edge);
            g.fill(x + 1, cy - 6, x + w - 1, cy + 6, checked ? 0xFF315847 : 0xFF20262F);
            int knob = checked ? x + w - 12 : x + 2;
            g.fill(knob, cy - 5, knob + 10, cy + 5, checked ? 0xFFABF1CC : 0xFFB9C1CA);
            if (checked) {
                g.fill(x + 6, cy - 3, x + 7, cy + 3, 0xFFFFFFFF);
            } else {
                g.outline(x + w - 9, cy - 2, 5, 5, 0xFFC1C9D3);
            }
            return;
        } else {
            g.fill(x, y, x + w, y + h, surface);
            g.outline(x, y, w, h, bright && !isFocused() ? surface : edge);
            if (bright && isFocused()) g.outline(x + 1, y + 1, w - 2, h - 2, 0xFF354255);
        }
        int inset = kind == Kind.TAB ? 1 : 4;
        int start = x + inset;
        int end = x + w - inset;
        if (kind == Kind.SWATCH) {
            if (w == 22) start = x + (w - h + 8) / 2;
            g.fill(start, y + 4, start + h - 8, y + h - 4, 0xFF000000 | color.getAsInt());
            g.outline(start - 1, y + 3, h - 6, h - 6, 0xFF7E8997);
            if (w == 22) return;
            start += h - 4;
        }
        if (kind == Kind.VALUE && w > 55) {
            int mid = y + h / 2;
            g.fill(end - 6, mid - 1, end - 1, mid, 0xFFA8B5C5);
            g.fill(end - 5, mid, end - 2, mid + 1, 0xFFA8B5C5);
            g.fill(end - 4, mid + 1, end - 3, mid + 2, 0xFFA8B5C5);
            end -= 9;
        }
        String label = (display == null ? getMessage() : display.get()).getString();
        int room = Math.max(0, end - start);
        if (font.width(label) > room) label = font.plainSubstrByWidth(label, Math.max(0, room - font.width("…"))) + "…";
        int pos = kind == Kind.ROW || kind == Kind.VALUE ? start + 1 : start + (room - font.width(label)) / 2;
        g.text(font, label, pos, y + (h - 8) / 2, text, false);
    }
}
