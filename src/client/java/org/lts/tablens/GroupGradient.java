package org.lts.tablens;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class GroupGradient {
    private GroupGradient() {}

    public static int mix(int first, int last, int index, int span) {
        if (span <= 0 || index <= 0) return first;
        if (index >= span) return last;
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (first >>> shift) & 255;
            int b = (last >>> shift) & 255;
            result |= (a * (span - index) + b * index + span / 2) / span << shift;
        }
        return result;
    }

    public static MutableComponent paint(String text, TabLensConfig.PlayerGroup group) {
        if (!group.gradient || !group.colorizeNames || group.color == group.gradientEnd) {
            return Component.literal(text).withColor(group.color);
        }
        int span = text.codePointCount(0, text.length()) - 1;
        var result = Component.empty();
        int index = 0;
        for (int offset = 0; offset < text.length(); index++) {
            int next = offset + Character.charCount(text.codePointAt(offset));
            int color = mix(group.color, group.gradientEnd, index, span);
            result.append(Component.literal(text.substring(offset, next)).withColor(color));
            offset = next;
        }
        return result;
    }
}
