package org.lts.tablens;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.scores.PlayerTeam;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

final class TabSample extends PlayerInfo {
    private static final String[] NAMES = {"Aster", "Nord", "Birch", "Redstone", "Finch", "Yuki", "Archer",
            "Cobalt", "Snowfall", "Daylight", "Amber", "Frost", "Alpine", "Emerald", "Copper", "River"};
    private static final String[] CLANS = {"DLT", "SVMR", "", "IV", "BNB", "ГРИП", "", "TMOT"};
    static final List<PlayerInfo> PLAYERS = IntStream.range(0, 130).mapToObj(i -> (PlayerInfo) new TabSample(i)).toList();
    private final int latency;

    private TabSample(int index) {
        super(new GameProfile(new UUID(0, index + 1), NAMES[index % NAMES.length] + (index < 16 ? "" : "_" + index)), false);
        latency = 18 + index * 37 % 215;
        String role = index == 0 ? "Администратор " : index == 1 ? "Старший модер " : index < 6 ? "Модератор " : "";
        String clan = CLANS[index % CLANS.length];
        setTabListDisplayName(Component.literal("★ ").withColor(0xFFD063)
                .append(Component.literal(clan.isEmpty() ? "" : clan + " ").withColor(0xB6BEC9))
                .append(Component.literal(role).withColor(0xFFFF55))
                .append(Component.literal(getProfile().name()).withColor(0x77DDFF ^ index * 39083))
                .append(index % 4 == 0 ? " ♫" : ""));
    }

    @Override public PlayerTeam getTeam() { return null; }
    @Override public PlayerSkin getSkin() { return DefaultPlayerSkin.get(getProfile()); }
    @Override public int getLatency() { return latency; }
}
