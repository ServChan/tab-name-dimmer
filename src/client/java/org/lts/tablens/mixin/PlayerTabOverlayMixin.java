package org.lts.tablens.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.network.chat.Component;
import org.lts.tablens.PlayerNameStyler;
import org.lts.tablens.TabLensClient;
import org.lts.tablens.TabLensConfig;
import org.lts.tablens.ServerScopeTracker;
import org.lts.tablens.TabStateTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.lts.tablens.TabBoard;
import org.lts.tablens.TabSource;
import java.util.Comparator;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin implements TabSource {
    @Unique private java.util.List<PlayerInfo> tablens$preview;
    @Shadow protected abstract void extractPingIcon(net.minecraft.client.gui.GuiGraphicsExtractor graphics,
                                                    int width, int x, int y, PlayerInfo player);
    @Shadow private Component header;
    @Shadow private Component footer;
    @Shadow @Final private static Comparator<PlayerInfo> PLAYER_COMPARATOR;

    @Override
    public Component tablens$header() {
        return header;
    }

    @Override
    public Component tablens$footer() {
        return footer;
    }

    @Override
    public Comparator<PlayerInfo> tablens$order() {
        return PLAYER_COMPARATOR;
    }

    @Override
    public void tablens$vanilla(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int width,
                                     java.util.List<PlayerInfo> players, net.minecraft.world.scores.Scoreboard scoreboard,
                                     net.minecraft.world.scores.Objective objective) {
        if (scoreboard == null) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            int columns = Math.max(1, Math.ceilDiv(players.size(), 20));
            int rows = Math.max(1, Math.ceilDiv(players.size(), columns));
            int cell = (width - 30) / columns;
            for (int i = 0; i < players.size(); i++) {
                PlayerInfo player = players.get(i);
                int x = 15 + i / rows * cell;
                int y = 12 + i % rows * 9;
                graphics.fill(x, y, x + cell - 3, y + 8, 0x90000000);
                PlayerFaceExtractor.extractRenderState(graphics, player.getSkin(), x, y, 8);
                graphics.text(font, player.getTabListDisplayName(), x + 9, y, -1);
                extractPingIcon(graphics, cell - 3, x, y, player);
            }
            return;
        }
        tablens$preview = players;
        try {
            ((PlayerTabOverlay) (Object) this).extractRenderState(graphics, width, scoreboard, objective);
        } finally {
            tablens$preview = null;
        }
    }

    @Inject(method = "getPlayerInfos", at = @At("HEAD"), cancellable = true)
    private void tablens$previewList(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<java.util.List<PlayerInfo>> ci) {
        if (tablens$preview != null) ci.setReturnValue(tablens$preview);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void tablens$renderBoard(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int width,
            net.minecraft.world.scores.Scoreboard scoreboard, net.minecraft.world.scores.Objective objective,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        TabLensConfig config = TabLensConfig.current();
        if (tablens$preview != null || !config.enabled || !config.tab.custom) return;
        int reserved = tablens$drawTracked(graphics, width, config);
        boolean top = config.hudAnchor == TabLensConfig.HudAnchor.TOP_LEFT
                || config.hudAnchor == TabLensConfig.HudAnchor.TOP_RIGHT;
        graphics.pose().pushMatrix();
        if (top) graphics.pose().translate(0, reserved);
        TabBoard.HUD.render(graphics, this, config, 0, 0, width, graphics.guiHeight() - reserved, scoreboard, objective);
        graphics.pose().popMatrix();
        ci.cancel();
    }

    @ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
    private Component tablens$dimUnlistedName(Component original, PlayerInfo playerInfo) {
        if (tablens$preview != null || !TabLensClient.isActivationActive()) {
            return original;
        }
        if (playerInfo == null || playerInfo.getProfile() == null || playerInfo.getProfile().name() == null) {
            return original;
        }
        String playerName = playerInfo.getProfile().name();
        return PlayerNameStyler.style(original, playerName);
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void tablens$renderExtraHud(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int width, net.minecraft.world.scores.Scoreboard scoreboard, net.minecraft.world.scores.Objective objective, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        TabLensConfig config = TabLensConfig.current();
        if (tablens$preview == null && !config.tab.custom) tablens$drawTracked(graphics, width, config);
    }

    @Unique
    private int tablens$drawTracked(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int width,
                                         TabLensConfig config) {
        if (!config.enabled || !TabLensClient.isActivationActive()
                || config.displayMode != TabLensConfig.DisplayMode.EXTRA_HUD) return 0;

        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null || mc.player.connection == null) return 0;

        String scope = ServerScopeTracker.currentScope();
        java.util.List<PlayerInfo> whitelisted = TabStateTracker.sortedTrackedPlayers(
                mc.player.connection.getListedOnlinePlayers(), config, scope);

        if (whitelisted.isEmpty()) return 0;

        int padding = 5;
        int margin = 8;
        int columnGap = 8;
        int avatarSize = config.hudShowAvatars ? 8 : 0;
        int avatarGap = config.hudShowAvatars ? 3 : 0;
        int guiHeight = mc.getWindow().getGuiScaledHeight();
        net.minecraft.client.gui.Font font = mc.font;
        int cellWidth = 0;
        for (PlayerInfo p : whitelisted) {
            int pingWidth = config.hudShowPing ? font.width(p.getLatency() + " ms") + 6 : 0;
            cellWidth = Math.max(cellWidth, avatarSize + avatarGap + font.width(p.getProfile().name()) + pingWidth);
        }
        int availableContentWidth = Math.max(1, width - margin * 2 - padding * 2);
        int columnsByWidth = Math.max(1, (availableContentWidth + columnGap) / Math.max(1, cellWidth + columnGap));
        int columns = Math.min(Math.min(config.hudColumns, whitelisted.size()), columnsByWidth);
        int maxHeight = config.tab.custom ? guiHeight / 3 : guiHeight - 50;
        int rowsByHeight = Math.max(1, (maxHeight - padding * 2) / 10);
        int maxEntries = Math.min(config.hudMaxRows, rowsByHeight) * columns;
        if (whitelisted.size() > maxEntries) {
            whitelisted = whitelisted.subList(0, maxEntries);
        }
        int rows = (whitelisted.size() + columns - 1) / columns;
        int boxWidth = cellWidth * columns + columnGap * (columns - 1) + padding * 2;
        int boxHeight = rows * 10 + padding * 2;
        int x = switch (config.hudAnchor) {
            case TOP_LEFT, BOTTOM_LEFT -> margin;
            case TOP_RIGHT, BOTTOM_RIGHT -> width - boxWidth - margin;
            case BOTTOM_CENTER -> width / 2 - boxWidth / 2;
        };
        int y = switch (config.hudAnchor) {
            case TOP_LEFT, TOP_RIGHT -> margin;
            case BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT -> Math.max(margin, guiHeight - boxHeight - 40);
        };

        graphics.fill(x, y, x + boxWidth, y + boxHeight, 0x80000000);
        for (int index = 0; index < whitelisted.size(); index++) {
            PlayerInfo info = whitelisted.get(index);
            int column = index / rows;
            int row = index % rows;
            int cellX = x + padding + column * (cellWidth + columnGap);
            int cellY = y + padding + row * 10;
            if (config.hudShowAvatars) {
                PlayerFaceExtractor.extractRenderState(graphics, info.getSkin(), cellX, cellY, avatarSize);
            }
            int textX = cellX + avatarSize + avatarGap;
            TabLensConfig.Match match = config.findMatch(info.getProfile().name(), scope);
            String nickname = info.getProfile().name();
            Component name = match == null ? Component.literal(nickname)
                    : org.lts.tablens.GroupGradient.paint(nickname, match.group());
            graphics.text(font, name, textX, cellY, 0xFFFFFFFF, config.tab.appearance.shadow);
            if (config.hudShowPing) {
                String ping = info.getLatency() + " ms";
                graphics.text(font, Component.literal(ping), cellX + cellWidth - font.width(ping), cellY, 0xFFA0A0A0);
            }
        }
        return y == margin ? boxHeight + margin : guiHeight - y;
    }
}
