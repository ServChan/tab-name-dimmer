package org.lts.tablens;

public final class TabAppearance {
    public enum Preset { DEFAULT, GLASS, OCEAN, PLUM, CONTRAST, CLEAR }

    public static final class Layer {
        public int color;
        public int alpha;

        public Layer(int color, int alpha) {
            this.color = color & 0xFFFFFF;
            this.alpha = Math.clamp(alpha, 0, 255);
        }

        private Layer copy() {
            return new Layer(color, alpha);
        }

        private boolean same(Layer other) {
            return color == other.color && alpha == other.alpha;
        }

        public int argb(int opacity) {
            return (alpha * opacity + 50) / 100 << 24 | color;
        }
    }

    public int opacity = 100;
    public Layer background = new Layer(0x101319, 215);
    public Layer heading = new Layer(0x222831, 242);
    public Layer odd = new Layer(0xFFFFFF, 22);
    public Layer even = new Layer(0xFFFFFF, 7);
    public Layer border = new Layer(0x99ADC4, 0);
    public boolean shadow;

    public static TabAppearance preset(Preset preset) {
        TabAppearance result = new TabAppearance();
        switch (preset) {
            case DEFAULT -> {}
            case GLASS -> {
                result.background = new Layer(0x0F1623, 104);
                result.heading = new Layer(0x152031, 138);
                result.border = new Layer(0xDDEEFF, 64);
                result.shadow = true;
            }
            case OCEAN -> {
                result.background = new Layer(0x071C2E, 228);
                result.heading = new Layer(0x0C485E, 246);
                result.odd = new Layer(0x69E7EE, 34);
                result.even = new Layer(0x3180B0, 16);
                result.border = new Layer(0x64D4DB, 140);
            }
            case PLUM -> {
                result.background = new Layer(0x191227, 222);
                result.heading = new Layer(0x493264, 242);
                result.odd = new Layer(0xC594FF, 35);
                result.even = new Layer(0x8B6CCE, 9);
                result.border = new Layer(0xD6B0FF, 132);
            }
            case CONTRAST -> {
                result.background = new Layer(0x040608, 255);
                result.heading = new Layer(0x313947, 255);
                result.odd = new Layer(0xFFFFFF, 39);
                result.even = new Layer(0xFFFFFF, 0);
                result.border = new Layer(0xFFFFFF, 155);
                result.shadow = true;
            }
            case CLEAR -> {
                result.opacity = 0;
                result.shadow = true;
            }
        }
        return result;
    }

    private static final Preset[] PRESETS = Preset.values();
    private static final TabAppearance[] STYLES = java.util.Arrays.stream(PRESETS)
            .map(TabAppearance::preset).toArray(TabAppearance[]::new);

    public int presetIndex() {
        for (int i = 0; i < STYLES.length; i++) {
            TabAppearance other = STYLES[i];
            if (opacity == other.opacity && shadow == other.shadow && background.same(other.background)
                    && heading.same(other.heading) && odd.same(other.odd) && even.same(other.even)
                    && border.same(other.border)) return i;
        }
        return -1;
    }

    private static float brightness(int color) {
        return ((color >> 16 & 255) * 0.299f + (color >> 8 & 255) * 0.587f + (color & 255) * 0.114f);
    }

    boolean darkTitle() {
        float top = (heading.argb(opacity) >>> 24) / 255f;
        float base = (background.argb(opacity) >>> 24) / 255f;
        return brightness(heading.color) * top + brightness(background.color) * base * (1 - top) > 140;
    }

    public TabAppearance copy() {
        var result = new TabAppearance();
        result.opacity = Math.clamp(opacity, 0, 100);
        result.shadow = shadow;
        if (background != null) result.background = background.copy();
        if (heading != null) result.heading = heading.copy();
        if (odd != null) result.odd = odd.copy();
        if (even != null) result.even = even.copy();
        if (border != null) result.border = border.copy();
        return result;
    }
}
