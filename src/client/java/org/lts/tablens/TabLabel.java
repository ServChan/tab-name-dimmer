package org.lts.tablens;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record TabLabel(Component prefix, Component name, Component suffix, int rank, String tag) {
    private static final Pattern ROLE = Pattern.compile(
            "(?iu)(?<![\\p{L}\\d_])\\[?(?:(админ(?:истратор)?|admin(?:istrator)?)|"
                    + "(старший\\s+модер(?:атор)?|ст\\.?\\s*модер(?:атор)?|senior\\s+mod(?:erator)?)|"
                    + "(модер(?:атор)?|mod(?:erator)?))\\]?(?![\\p{L}\\d_])");
    private static final String[] SHORT = {"[А]", "[СМ]", "[М]"};

    private static boolean icon(int c) {
        return Character.getType(c) == Character.PRIVATE_USE || c >= 0xA000 && c <= 0xA4CF
                || Character.getType(c) == Character.OTHER_SYMBOL || c == 0xFE0F
                || c >= 0x200B && c <= 0x200F || c == 0xFEFF || c == 0x2060;
    }

    static String withoutIcons(String value) {
        StringBuilder text = new StringBuilder();
        value.codePoints().filter(c -> !icon(c)).forEach(text::appendCodePoint);
        return text.toString().strip();
    }

    public static String textHeader(String header) {
        return String.join("  ", header.lines().map(TabLabel::withoutIcons).filter(s -> !s.isBlank()).toList());
    }

    private record Run(int start, int end, Style style) {}

    private static Component slice(List<Run> runs, String text, int start, int end, boolean tags, boolean icons) {
        MutableComponent result = Component.empty();
        if (start >= end || !tags && !icons) return result;
        for (Run run : runs) {
            int left = Math.max(run.start, start);
            int right = Math.min(run.end, end);
            if (left >= right) continue;
            StringBuilder visible = new StringBuilder();
            text.substring(left, right).codePoints().filter(c -> icon(c) ? icons : tags)
                    .forEach(visible::appendCodePoint);
            if (!visible.isEmpty()) result.append(Component.literal(visible.toString()).setStyle(run.style));
        }
        return result;
    }

    public static TabLabel create(Component display, String account, TabOptions options,
                                  TabLensConfig.PlayerGroup group, Integer focusColor) {
        StringBuilder plain = new StringBuilder();
        List<Run> runs = new ArrayList<>();
        display.visit((style, part) -> {
            int left = plain.length();
            plain.append(part.replace('\n', ' ').replace('\r', ' '));
            runs.add(new Run(left, plain.length(), style));
            return java.util.Optional.empty();
        }, Style.EMPTY);
        String text = plain.toString();
        int start = text.lastIndexOf(account);
        if (start < 0) {
            for (int i = text.length() - account.length(); i >= 0; i--) {
                if (text.regionMatches(true, i, account, 0, account.length())) {
                    start = i;
                    break;
                }
            }
        }
        int end = start + account.length();
        if (start < 0) {
            start = 0;
            end = text.length();
        }
        String before = text.substring(0, start);
        Matcher role = ROLE.matcher(before);
        int rank = role.find() ? (role.group(1) != null ? 0 : role.group(2) != null ? 1 : 2) : 3;
        String tag = withoutIcons(rank == 3 ? before : before.substring(0, role.start()) + before.substring(role.end()));
        String customTag = group == null ? "" : group.tabTag;
        String customIcon = group == null ? "" : group.tabIcon;
        boolean tags = options.tags && customTag.isEmpty();
        boolean icons = options.icons && customIcon.isEmpty();
        MutableComponent prefix = Component.empty();
        if (rank < 3 && options.rank != TabOptions.Rank.HIDE) {
            String badge = options.rank == TabOptions.Rank.FULL ? role.group() : SHORT[rank];
            prefix.append(Component.literal(badge + " ").withColor(rank == 0 ? 0xFFAB78 : 0xFFDB78));
        }
        if (!customIcon.isBlank() && !customIcon.equals("-")) {
            prefix.append(Component.literal(customIcon + " ").withColor(group.color));
        }
        if (!customTag.isBlank() && !customTag.equals("-")) {
            prefix.append(GroupGradient.paint(customTag, group)).append(" ");
        }
        if (rank == 3) {
            prefix.append(slice(runs, text, 0, start, tags, icons));
        } else {
            prefix.append(slice(runs, text, 0, role.start(), tags, icons));
            int after = role.end();
            while (after < start && Character.isWhitespace(text.charAt(after))) after++;
            prefix.append(slice(runs, text, after, start, tags, icons));
        }
        String visible = prefix.getString();
        if (!visible.isBlank() && !visible.endsWith(" ")) prefix.append(" ");
        if (visible.isBlank()) prefix = Component.empty();

        Integer color = focusColor;
        if (color == null && !options.serverColors) color = options.color;
        Component name;
        if (group != null && group.colorizeNames || color != null) {
            String nickname = text.substring(start, end);
            if (!icons) nickname = withoutIcons(nickname);
            if (nickname.isBlank()) nickname = account;
            name = group != null && group.colorizeNames
                    ? GroupGradient.paint(nickname, group) : Component.literal(nickname).withColor(color);
        } else {
            name = slice(runs, text, start, end, true, icons);
            if (name.getString().isBlank()) name = Component.literal(account);
        }
        Component suffix = slice(runs, text, end, text.length(), tags, icons);
        return new TabLabel(prefix, name, suffix, rank, tag);
    }
}
