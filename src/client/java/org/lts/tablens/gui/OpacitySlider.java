package org.lts.tablens.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

final class OpacitySlider extends AbstractWidget {
    private final Component label;
    private final IntSupplier read;
    private final IntConsumer write;

    OpacitySlider(int x, int y, int width, Component label, IntSupplier read, IntConsumer write) {
        super(x, y, width, 18, label);
        this.label = label;
        this.read = read;
        this.write = write;
        describe();
    }

    private void describe() {
        setMessage(label.copy().append(" " + read.getAsInt() + "%"));
    }

    private void set(int percent) {
        write.accept(Math.clamp(percent, 0, 100));
        describe();
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean twice) {
        set((int) Math.round(100 * (event.x() - getX() - 3) / (width - 6)));
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        onClick(event, false);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int step = event.hasShiftDown() ? 10 : 1;
        switch (event.key()) {
            case InputConstants.KEY_HOME -> set(0);
            case InputConstants.KEY_END -> set(100);
            case InputConstants.KEY_LEFT -> set(read.getAsInt() - step);
            case InputConstants.KEY_RIGHT -> set(read.getAsInt() + step);
            default -> { return false; }
        }
        return true;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int x = getX();
        int y = getY();
        int percent = read.getAsInt();
        int handle = x + 3 + Math.round((width - 6) * percent / 100f);
        g.fill(x, y, x + width, y + height, 0xFF20262F);
        g.fill(x, y, handle, y + height, 0xFF415468);
        g.outline(x, y, width, height, isFocused() ? -1 : isHovered() ? 0xFFB2BDCA : 0xFF47505D);
        g.fill(x + 2, y + height - 4, handle, y + height - 2, 0xFF94BADC);
        g.fill(handle - 1, y + height - 5, handle + 1, y + height - 1, -1);
        g.centeredText(Minecraft.getInstance().font, percent + "%", x + width / 2, y + 3, -1);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
