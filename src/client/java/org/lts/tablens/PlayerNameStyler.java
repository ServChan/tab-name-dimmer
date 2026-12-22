package org.lts.tablens;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class PlayerNameStyler {
    private PlayerNameStyler() {
    }

    public static Component style(Component original, String playerName) {
        if (original == null || !TabLensClient.isActivationActive()) {
            return original;
        }
        TabLensConfig config = TabLensConfig.current();
        TabLensConfig.Match match = config.findMatch(playerName, ServerScopeTracker.currentScope());
        Integer color = resolveColor(config, match);
        if (color == null) {
            return original;
        }
        MutableComponent styled = Component.empty();
        for (Component segment : original.toFlatList()) {
            styled.append(segment.copy().withStyle(style -> style.withColor(color)));
        }
        return styled;
    }

    static Integer resolveColor(TabLensConfig config, TabLensConfig.Match match) {
        if (match == null) {
            return Integer.valueOf(config.dimColor);
        }
        if (!match.group().colorizeNames) {
            return null;
        }
        return Integer.valueOf(match.group().color);
    }
}
