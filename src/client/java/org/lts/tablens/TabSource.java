package org.lts.tablens;

import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.Comparator;

public interface TabSource {
    Component tablens$header();
    Component tablens$footer();
    Comparator<PlayerInfo> tablens$order();
    void tablens$vanilla(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int width,
                              java.util.List<PlayerInfo> players, net.minecraft.world.scores.Scoreboard scoreboard,
                              net.minecraft.world.scores.Objective objective);
}
