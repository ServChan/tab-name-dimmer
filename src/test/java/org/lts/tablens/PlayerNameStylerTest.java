package org.lts.tablens;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PlayerNameStylerTest {
    @Test
    void groupWithNameColoringDisabledDoesNotUnboxNull() {
        TabLensConfig config = new TabLensConfig();
        TabLensConfig.PlayerGroup group = new TabLensConfig.PlayerGroup();
        group.colorizeNames = false;

        assertNull(PlayerNameStyler.resolveColor(config, new TabLensConfig.Match(group, 0)));
    }

    @Test
    void resolvesConfiguredColorsForUntrackedAndColoredGroupNames() {
        TabLensConfig config = new TabLensConfig();
        config.dimColor = 0x123456;
        TabLensConfig.PlayerGroup group = new TabLensConfig.PlayerGroup();
        group.color = 0xABCDEF;
        group.colorizeNames = true;

        assertEquals(0x123456, PlayerNameStyler.resolveColor(config, null));
        assertEquals(0xABCDEF,
                PlayerNameStyler.resolveColor(config, new TabLensConfig.Match(group, 0)));
    }
}
