package org.lts.tablens;

public final class TabOptions implements Cloneable {
    public enum Sort { SERVER, NAME, PING, GROUP, RANK, TAG }
    public enum Rank { SHORT, FULL, HIDE }
    public enum Ping { COLOR, NUMBER, HIDE }
    public enum Header { HIDE, TEXT, FULL }
    public enum Spacing {
        COMPACT(10), NORMAL(12), LARGE(15);
        public final int height;
        Spacing(int height) {
            this.height = height;
        }
    }

    public boolean custom = true;
    public Sort sort = Sort.SERVER;
    public boolean reverse;
    public Rank rank = Rank.SHORT;
    public Ping ping = Ping.COLOR;
    public Header header = Header.HIDE;
    public boolean footer;
    public boolean faces = true;
    public boolean tags = true;
    public boolean icons;
    public boolean serverColors;
    public int color = 0xF1F4F7;
    public Spacing spacing = Spacing.NORMAL;
    public int columns;
    public int scale = 100;
    public TabAppearance appearance = new TabAppearance();

    TabOptions sanitize() {
        if (sort == null) sort = Sort.SERVER;
        if (rank == null) rank = Rank.SHORT;
        if (ping == null) ping = Ping.COLOR;
        if (header == null) header = Header.HIDE;
        if (spacing == null) spacing = Spacing.NORMAL;
        columns = Math.clamp(columns, 0, 12);
        scale = Math.clamp(scale, 75, 150);
        color &= 0xFFFFFF;
        appearance = appearance == null ? new TabAppearance() : appearance.copy();
        return this;
    }

    static String clean(String value, int limit) {
        if (value == null) return "";
        StringBuilder text = new StringBuilder();
        value.codePoints().filter(c -> !Character.isISOControl(c) && c != '§'
                && Character.getType(c) != Character.SURROGATE)
                .limit(limit).forEach(text::appendCodePoint);
        return text.toString().strip();
    }

    TabOptions copy() {
        try {
            TabOptions copy = (TabOptions) super.clone();
            copy.appearance = appearance == null ? new TabAppearance() : appearance.copy();
            return copy;
        } catch (CloneNotSupportedException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
