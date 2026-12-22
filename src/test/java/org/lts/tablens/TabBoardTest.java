package org.lts.tablens;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TabBoardTest {
    @Test
    void gradientUsesWholeUnicodeCharactersAndReachesBothColors() {
        var group = new TabLensConfig.PlayerGroup();
        group.colorizeNames = true;
        group.gradient = true;
        group.color = 0xFF0000;
        group.gradientEnd = 0x0000FF;
        var text = GroupGradient.paint("A🌙Z", group).toFlatList();
        assertEquals(java.util.List.of("A", "🌙", "Z"), text.stream().map(Component::getString).toList());
        assertEquals(java.util.List.of(0xFF0000, 0x800080, 0x0000FF),
                text.stream().map(c -> c.getStyle().getColor().getValue()).toList());
        assertEquals(0xFF0000, GroupGradient.paint("🌙", group).toFlatList().getFirst().getStyle().getColor().getValue());
    }

    @Test
    void changingDraftLayersAndGradientsLeavesOldSettingsUntouched() {
        var saved = TabLensConfig.fromJsonForTests("""
                {"schemaVersion":2,"globalProfile":{"groups":[{"members":["Admin"],"colorizeNames":true}]}}
                """);
        var draft = saved.copy();
        draft.tab.appearance.heading.color = 0xFFFFFF;
        draft.findMatch("Admin", "server").group().gradient = true;
        assertTrue(draft.tab.appearance.darkTitle());
        assertFalse(saved.tab.appearance.darkTitle());
        assertFalse(saved.findMatch("Admin", "server").group().gradient);
        assertEquals(TabAppearance.Preset.DEFAULT.ordinal(), saved.tab.appearance.presetIndex());
        assertEquals(-1, draft.tab.appearance.presetIndex());
        draft.tab.appearance.opacity = 0;
        assertEquals(0, draft.tab.appearance.heading.argb(draft.tab.appearance.opacity) >>> 24);
        assertFalse(draft.tab.appearance.darkTitle());
    }

    @Test
    void keepsNickAndClanWhenStaffRankAndPackGlyphsSpanDifferentStyles() {
        var display = Component.literal("\uA416DLT ").withColor(0xCCCCCC)
                .append(Component.literal("Старший ").withColor(0xDD3300))
                .append(Component.literal("модер ").withColor(0xDD3300))
                .append(Component.literal("Mod_").withColor(0xFF0000))
                .append(Component.literal("Admin").withColor(0x00FFFF))
                .append(" \uE023");
        var options = new TabOptions();
        options.serverColors = true;
        var label = TabLabel.create(display, "Mod_Admin", options, null, null);
        assertEquals("[СМ] DLT", label.prefix().getString().strip());
        assertEquals("Mod_Admin", label.name().getString());
        assertEquals(0xFF0000, label.name().toFlatList().getFirst().getStyle().getColor().getValue());
        assertEquals(0x00FFFF, label.name().toFlatList().getLast().getStyle().getColor().getValue());
        assertTrue(label.suffix().getString().isBlank());
        assertEquals("DLT", label.tag());
        assertEquals("TPS 20", TabLabel.textHeader("\n\uA416\uE023\n\n TPS 20\n"));
    }

    @Test
    void groupOverridesDoNotReplaceTheAccountOrLeakIntoOtherProfiles() {
        var original = TabLensConfig.fromJsonForTests("""
                {"schemaVersion":2,"globalProfile":{"groups":[{"members":["Admin"]}]}}
                """);
        var draft = original.copy();
        var group = draft.findMatch("Admin", "server").group();
        group.tabTag = "[LTS]";
        group.tabIcon = "★";
        group.color = 0x124578;
        group.colorizeNames = true;
        var display = Component.literal("\uE023 TMOT Модератор Admin \uA416");
        var label = TabLabel.create(display, "Admin", draft.tab, group, null);
        assertEquals("[М] ★ [LTS] ", label.prefix().getString());
        assertEquals("Admin", label.name().getString());
        assertEquals(0x124578, label.name().getStyle().getColor().getValue());
        assertTrue(label.suffix().getString().isEmpty());
        assertEquals("", original.findMatch("Admin", "server").group().tabTag);
        assertEquals("Admin", TabLabel.create(Component.literal("Admin"), "Admin", draft.tab, null, null).name().getString());
        assertEquals("[А]", TabLabel.create(Component.literal("Администратор Admin"), "Admin", draft.tab, null, null)
                .prefix().getString().strip());
    }

    @Test
    void fitsAll130OnWideScreensAndReachesEveryPlayerOnNarrowOnes() {
        var options = new TabOptions();
        assertEquals(130, TabGrid.fit(1268, 644, 130, 170, options, 0).end());
        for (int width : new int[]{150, 308, 427, 768, 1280}) {
            for (int count : new int[]{0, 1, 80, 81, 130, 300}) {
                int next = 0;
                for (int page = 0; ; page++) {
                    var grid = TabGrid.fit(width, 124, count, 186, options, page);
                    assertEquals(next, grid.start());
                    assertTrue(grid.rows() * 12 <= 124 && grid.columns() * grid.cellWidth() <= width);
                    assertTrue(grid.end() - grid.start() <= grid.rows() * grid.columns());
                    next = grid.end();
                    if (page + 1 == grid.pages()) break;
                }
                assertEquals(count, next);
            }
        }
    }
}
