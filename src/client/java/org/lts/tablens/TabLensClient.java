package org.lts.tablens;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class TabLensClient implements ClientModInitializer {
    public static final String MOD_ID = "tabnamedimmer";
    public static final ModLog LOGGER = ModLog.root();
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main"));
    private static KeyMapping activationKey;
    private static KeyMapping settingsKey;
    private static KeyMapping nextPage;
    private static KeyMapping previousPage;
    private static volatile boolean tabListOpen;

    @Override
    public void onInitializeClient() {
        TabLensConfig.load();
        TabLensConfig.startWatching();
        activationKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.tabnamedimmer.activate",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_LALT,
                CATEGORY
        ));
        settingsKey = register("key.tabnamedimmer.settings", InputConstants.KEY_INSERT);
        nextPage = register("key.tabnamedimmer.next", InputConstants.KEY_RIGHT);
        previousPage = register("key.tabnamedimmer.previous", InputConstants.KEY_LEFT);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            tabListOpen = client != null && client.options != null && client.options.keyPlayerList.isDown();
            while (settingsKey.consumeClick()) {
                if (client.gui.screen() == null) client.gui.setScreen(new org.lts.tablens.gui.TabLensScreen(null));
            }
            if (!tabListOpen) TabBoard.HUD.resetPage();
            while (nextPage.consumeClick()) if (tabListOpen) TabBoard.HUD.turn(1);
            while (previousPage.consumeClick()) if (tabListOpen) TabBoard.HUD.turn(-1);
            AfkDetector.clearCache();
            ServerScopeTracker.update(client);
            ActivationController.tick(client, activationKey);
            LineOfSightCache.INSTANCE.refresh(client);
            OnlinePlayerTracker.INSTANCE.tick(client);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            PlayerTransparencyTracker.INSTANCE.clear();
            LineOfSightCache.INSTANCE.clear();
            TabStateTracker.INSTANCE.clear();
            ServerScopeTracker.clear();
            ActivationController.reset();
            OnlinePlayerTracker.INSTANCE.clear();
            AfkDetector.clearCache();
            TabBoard.HUD.clear();
            tabListOpen = false;
        });
        LOGGER.ready();
    }

    private static KeyMapping register(String name, int key) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYBOARD, key, CATEGORY));
    }

    public static String pageKeys() {
        return previousPage.getTranslatedKeyMessage().getString() + " / " + nextPage.getTranslatedKeyMessage().getString();
    }

    public static int pageDirection(net.minecraft.client.input.KeyEvent key) {
        return previousPage.matches(key) ? -1 : nextPage.matches(key) ? 1 : 0;
    }

    public static boolean isShiftDown() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getWindow() == null) {
            return false;
        }

        return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
    }

    public static boolean isTabListOpen() {
        return tabListOpen;
    }

    public static boolean isActivationActive() {
        return ActivationController.isActive();
    }
}
