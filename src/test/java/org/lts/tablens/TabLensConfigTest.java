package org.lts.tablens;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TabLensConfigTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void migratesLegacyAllowlistWithoutLosingNames() {
        TabLensConfig config = TabLensConfig.fromJsonForTests("""
                {
                  "enabled": true,
                  "caseSensitive": false,
                  "glowingEnabled": true,
                  "allowedNames": ["Alice", "Bob"]
                }
                """);

        assertEquals(TabLensConfig.CURRENT_SCHEMA_VERSION, config.schemaVersion);
        assertEquals(java.util.List.of("Alice", "Bob"), config.globalProfile.groups.getFirst().members);
        assertTrue(config.globalProfile.groups.getFirst().glowingEnabled);
    }

    @Test
    void parsesAfkIconCodesAndLiteralSymbols() {
        assertEquals(List.of("ꐖ", "ꐣ", "ꐟ", "💤", "☾"),
                TabLensConfig.parseAfkIcons(" A416, U+a423 \\uA41F 1F4A4 ☾ A416 "));
        assertEquals(List.of(), TabLensConfig.parseAfkIcons("   "));
        assertEquals(List.of(), TabLensConfig.parseAfkIcons(null));
    }

    @Test
    void afkIconsDefaultWhenMissingAndKeepEmptyValue() {
        TabLensConfig missing = TabLensConfig.fromJsonForTests("""
                {"schemaVersion": 2}
                """);
        assertEquals(TabLensConfig.DEFAULT_AFK_ICONS, missing.afkIcons);
        assertEquals(List.of("ꐖ"), missing.afkIconList());

        TabLensConfig empty = TabLensConfig.fromJsonForTests("""
                {"schemaVersion": 2, "afkIcons": ""}
                """);
        assertEquals("", empty.afkIcons);
        assertEquals(List.of(), empty.afkIconList());
        assertEquals("", empty.copy().afkIcons);
    }

    @Test
    void serverProfileOverridesGlobalAndFallsBackWhenMissing() {
        TabLensConfig config = new TabLensConfig();
        config.globalProfile.groups.getFirst().members.add("GlobalPlayer");
        TabLensConfig.Profile server = new TabLensConfig.Profile("Example");
        server.groups.add(TabLensConfig.PlayerGroup.defaultGroup());
        server.groups.getFirst().members.add("ServerPlayer");
        config.serverProfiles.put("server:example.org", server);
        config = TabLensConfig.sanitizeForTests(config);

        assertNotNull(config.findMatch("GlobalPlayer", "server:other.org"));
        assertNull(config.findMatch("GlobalPlayer", "server:example.org"));
        assertNotNull(config.findMatch("ServerPlayer", "server:example.org"));
    }

    @Test
    void highestPriorityMatchingGroupWins() {
        TabLensConfig config = new TabLensConfig();
        config.globalProfile.groups = new ArrayList<>();
        TabLensConfig.PlayerGroup low = TabLensConfig.PlayerGroup.defaultGroup();
        low.name = "Low";
        low.priority = 1;
        low.members.add("Alice");
        TabLensConfig.PlayerGroup high = TabLensConfig.PlayerGroup.defaultGroup();
        high.name = "High";
        high.priority = 10;
        high.members.add("alice");
        config.globalProfile.groups.add(low);
        config.globalProfile.groups.add(high);

        TabLensConfig.Match match = config.findMatch("ALICE", TabLensConfig.GLOBAL_SCOPE);
        assertNotNull(match);
        assertEquals("High", match.group().name);
    }

    @Test
    void sanitizeClampsVisualAndHudValues() {
        TabLensConfig config = new TabLensConfig();
        config.dimOpacity = Float.NaN;
        config.animationSpeed = 99.0F;
        config.hudColumns = 99;
        config.hudMaxRows = 0;
        config = TabLensConfig.sanitizeForTests(config);

        assertEquals(0.3F, config.dimOpacity);
        assertEquals(1.0F, config.animationSpeed);
        assertEquals(4, config.hudColumns);
        assertEquals(1, config.hudMaxRows);
    }

    @Test
    void copyPreservesNotificationOptions() {
        TabLensConfig config = new TabLensConfig();
        config.compactNotifications = true;
        config.notificationSoundsEnabled = true;
        config.afkHandlingMode = TabLensConfig.AfkHandlingMode.HIDE;

        TabLensConfig copy = config.copy();

        assertTrue(copy.compactNotifications);
        assertTrue(copy.notificationSoundsEnabled);
        assertEquals(TabLensConfig.AfkHandlingMode.HIDE, copy.afkHandlingMode);
    }

    @Test
    void rejectsFutureSchemaInsteadOfSilentlyDowngradingIt() {
        assertThrows(IllegalArgumentException.class,
                () -> TabLensConfig.fromJsonForTests("{\"schemaVersion\":999}"));
    }

    @Test
    void copiesMalformedProfilesWithoutCrashing() {
        TabLensConfig.Profile profile = new TabLensConfig.Profile("Broken");
        profile.groups = null;
        TabLensConfig.PlayerGroup group = new TabLensConfig.PlayerGroup();
        group.members = null;

        assertTrue(profile.copy().groups.isEmpty());
        assertTrue(group.copy().members.isEmpty());

        TabLensConfig config = new TabLensConfig();
        config.globalProfile = null;
        config.serverProfiles = null;
        assertNotNull(config.copy().globalProfile);
        assertTrue(config.copy().serverProfiles.isEmpty());
    }

    @Test
    void restoresMissingPrimaryConfigurationFromBackup() throws Exception {
        TabLensConfig.useConfigDirectoryForTests(temporaryDirectory);
        try {
            TabLensConfig saved = new TabLensConfig();
            saved.globalProfile.groups.getFirst().members.add("Alice");
            assertTrue(TabLensConfig.save(saved));
            saved.globalProfile.groups.getFirst().members.add("Bob");
            assertTrue(TabLensConfig.save(saved));
            Files.delete(temporaryDirectory.resolve("tab-name-dimmer.json"));

            TabLensConfig loaded = TabLensConfig.load();

            assertEquals(List.of("Alice"), loaded.globalProfile.groups.getFirst().members);
            assertTrue(Files.isRegularFile(temporaryDirectory.resolve("tab-name-dimmer.json")));
            assertEquals(List.of("Alice"), TabLensConfig.load().globalProfile.groups.getFirst().members);
        } finally {
            TabLensConfig.useConfigDirectoryForTests(null);
        }
    }

    @Test
    void restoresCorruptPrimaryConfigurationFromBackup() throws Exception {
        TabLensConfig.useConfigDirectoryForTests(temporaryDirectory);
        try {
            TabLensConfig saved = new TabLensConfig();
            saved.globalProfile.groups.getFirst().members.add("Alice");
            assertTrue(TabLensConfig.save(saved));
            assertTrue(TabLensConfig.save(saved));
            Files.writeString(temporaryDirectory.resolve("tab-name-dimmer.json"), "{ broken");

            TabLensConfig loaded = TabLensConfig.load();

            assertEquals(List.of("Alice"), loaded.globalProfile.groups.getFirst().members);
            assertTrue(Files.isRegularFile(temporaryDirectory.resolve("tab-name-dimmer.json.corrupt")));
        } finally {
            TabLensConfig.useConfigDirectoryForTests(null);
        }
    }

    @Test
    void createsDefaultsWhenNoConfigurationExists() {
        TabLensConfig.useConfigDirectoryForTests(temporaryDirectory);
        try {
            TabLensConfig loaded = TabLensConfig.load();

            assertEquals(1, loaded.globalProfile.groups.size());
            assertTrue(Files.isRegularFile(temporaryDirectory.resolve("tab-name-dimmer.json")));
        } finally {
            TabLensConfig.useConfigDirectoryForTests(null);
        }
    }

    @Test
    void reloadsConfigurationChangedOnDisk() throws Exception {
        TabLensConfig.useConfigDirectoryForTests(temporaryDirectory);
        try {
            assertTrue(TabLensConfig.save(new TabLensConfig()));
            Path file = temporaryDirectory.resolve("tab-name-dimmer.json");
            Files.writeString(file, Files.readString(file).replace("\"members\": []", "\"members\": [\"Carol\"]"));
            Files.setLastModifiedTime(file, FileTime.fromMillis(Files.getLastModifiedTime(file).toMillis() + 5000L));

            TabLensConfig.reloadIfChanged();

            assertEquals(List.of("Carol"), TabLensConfig.current().globalProfile.groups.getFirst().members);
        } finally {
            TabLensConfig.useConfigDirectoryForTests(null);
        }
    }

    @Test
    void masksMatchNamesUsingWildcards() {
        TabLensConfig config = new TabLensConfig();
        config.globalProfile.groups.getFirst().members.addAll(List.of("Clan_*", "Bot?", "a.b*"));

        assertNotNull(config.findMatch("Clan_Steve", TabLensConfig.GLOBAL_SCOPE));
        assertNotNull(config.findMatch("clan_", TabLensConfig.GLOBAL_SCOPE));
        assertNotNull(config.findMatch("Bot7", TabLensConfig.GLOBAL_SCOPE));
        assertNull(config.findMatch("Bot77", TabLensConfig.GLOBAL_SCOPE));
        assertNotNull(config.findMatch("a.bc", TabLensConfig.GLOBAL_SCOPE));
        assertNull(config.findMatch("axbc", TabLensConfig.GLOBAL_SCOPE));
        assertNull(config.findMatch("MyClan_Steve", TabLensConfig.GLOBAL_SCOPE));

        config.caseSensitive = true;
        assertNull(config.findMatch("clan_Steve", TabLensConfig.GLOBAL_SCOPE));
    }

    @Test
    void exactAndMaskMatchesRespectPriorityAndListOrder() {
        TabLensConfig config = new TabLensConfig();
        config.globalProfile.groups = new ArrayList<>();
        TabLensConfig.PlayerGroup masked = TabLensConfig.PlayerGroup.defaultGroup();
        masked.name = "Masked";
        masked.priority = 5;
        masked.members.add("Clan_*");
        TabLensConfig.PlayerGroup exact = TabLensConfig.PlayerGroup.defaultGroup();
        exact.name = "Exact";
        exact.priority = 5;
        exact.members.add("Clan_Bob");
        config.globalProfile.groups.add(masked);
        config.globalProfile.groups.add(exact);

        assertEquals("Masked", config.findMatch("Clan_Bob", TabLensConfig.GLOBAL_SCOPE).group().name);

        exact.priority = 6;
        assertEquals("Exact", config.findMatch("Clan_Bob", TabLensConfig.GLOBAL_SCOPE).group().name);
        assertEquals("Masked", config.findMatch("Clan_Amy", TabLensConfig.GLOBAL_SCOPE).group().name);

        masked.enabled = false;
        assertNull(config.findMatch("Clan_Amy", TabLensConfig.GLOBAL_SCOPE));
    }

    @Test
    void matchIndexFollowsMemberEdits() {
        TabLensConfig config = new TabLensConfig();
        TabLensConfig.PlayerGroup group = config.globalProfile.groups.getFirst();
        assertNull(config.findMatch("Dave", TabLensConfig.GLOBAL_SCOPE));

        group.members.add("Dave");
        assertNotNull(config.findMatch("Dave", TabLensConfig.GLOBAL_SCOPE));

        group.members = new ArrayList<>(List.of("Eve"));
        assertNull(config.findMatch("Dave", TabLensConfig.GLOBAL_SCOPE));
        assertNotNull(config.findMatch("eve", TabLensConfig.GLOBAL_SCOPE));

        config.enabled = false;
        assertNull(config.findMatch("Eve", TabLensConfig.GLOBAL_SCOPE));
    }

    @Test
    void comparesProfilesByGroupContent() {
        TabLensConfig.Profile profile = TabLensConfig.Profile.defaultProfile();
        profile.groups.getFirst().members.add("Alice");
        TabLensConfig.Profile copy = profile.copy();
        copy.name = "server:example.org";

        assertTrue(copy.sameGroupsAs(profile));
        copy.groups.getFirst().glowingEnabled = true;
        assertFalse(copy.sameGroupsAs(profile));
    }

    @Test
    void exportsAndImportsCompleteProfile() {
        TabLensConfig.Profile profile = TabLensConfig.Profile.defaultProfile();
        profile.name = "Friends";
        profile.groups.getFirst().color = 0x123456;
        profile.groups.getFirst().colorizeNames = true;
        profile.groups.getFirst().gradient = true;
        profile.groups.getFirst().gradientEnd = 0xFEDCBA;
        profile.groups.getFirst().members.addAll(java.util.List.of("Alice", "Bob"));
        Path file = temporaryDirectory.resolve("profile.json");

        assertTrue(TabLensConfig.exportProfile(profile, file));
        TabLensConfig.Profile imported = TabLensConfig.importProfile(file);

        assertNotNull(imported);
        assertEquals("Friends", imported.name);
        assertEquals(0x123456, imported.groups.getFirst().color);
        assertTrue(imported.groups.getFirst().gradient);
        assertEquals(0xFEDCBA, imported.groups.getFirst().gradientEnd);
        assertEquals(java.util.List.of("Alice", "Bob"), imported.groups.getFirst().members);
    }
}
