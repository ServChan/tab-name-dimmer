package org.lts.tablens;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class TabBoard {
    public static final TabBoard HUD = new TabBoard(false);
    private final boolean preview;
    private final TabStateTracker tracker;
    private final Map<PlayerInfo, TabLabel> labels = new IdentityHashMap<>();
    private final List<PlayerInfo> sorted = new ArrayList<>();
    private int page;
    private int pages = 1;
    private long refreshAt;
    private boolean focused;
    private List<PlayerInfo> visible = List.of();
    private TabGrid lastGrid;
    private int origin;
    private int base;
    private float scale;
    private int lineHeight;
    private int naturalWidth;
    private TabLensConfig lastConfig;

    public TabBoard(boolean preview) {
        this.preview = preview;
        tracker = preview ? new TabStateTracker() : TabStateTracker.INSTANCE;
    }

    public static List<PlayerInfo> listed(Minecraft client) {
        return client.player == null ? TabSample.PLAYERS : List.copyOf(client.player.connection.getListedOnlinePlayers());
    }

    private void original(GuiGraphicsExtractor g, TabSource source, TabLensConfig config, int width, int height,
                          Scoreboard scores, Objective objective) {
        Minecraft client = Minecraft.getInstance();
        var original = new ArrayList<>(listed(client));
        if (scores != null) original.sort(source.tablens$order());
        var players = tracker.process(original, config, false, true).limit(80).toList();
        lastGrid = null;
        pages = 1;
        int widest = 0;
        for (var player : players) {
            Component label = player.getTabListDisplayName();
            if (label == null) label = PlayerTeam.formatNameForTeam(player.getTeam(), Component.literal(player.getProfile().name()));
            widest = Math.max(widest, client.font.width(label));
        }
        int columns = Math.max(1, Math.ceilDiv(players.size(), 20));
        int target = Math.max(width, (widest + (objective == null ? 28 : 115)) * columns + 50);
        float fit = Math.min((float) width / target, height / 230f);
        g.enableScissor(0, 0, width, height);
        g.pose().pushMatrix();
        try {
            g.pose().scale(fit, fit);
            source.tablens$vanilla(g, (int) (width / fit), players, scores, objective);
        } finally {
            g.pose().popMatrix();
            g.disableScissor();
        }
    }

    public boolean hasPages() {
        return pages > 1;
    }

    public void resetPage() {
        page = 0;
    }

    public void turn(int by) {
        page = Math.floorMod(page + by, pages);
    }

    public void clear() {
        sorted.clear();
        labels.clear();
        refreshAt = 0;
        lastConfig = null;
        visible = List.of();
        lastGrid = null;
        resetPage();
    }

    public void invalidate() {
        refreshAt = 0;
    }

    public String nameAt(double mouseX, double mouseY) {
        if (lastGrid == null) return null;
        int dx = (int) Math.floor(mouseX / scale) - origin;
        int dy = (int) Math.floor(mouseY / scale) - base;
        if (dx < 0 || dy < 0 || dx >= lastGrid.columns() * lastGrid.cellWidth()
                || dy >= lastGrid.rows() * lineHeight) return null;
        int index = lastGrid.start() + dx / lastGrid.cellWidth() * lastGrid.rows() + dy / lineHeight;
        return index < lastGrid.end() ? visible.get(index).getProfile().name() : null;
    }

    private void prepare(Minecraft client, TabSource source, TabLensConfig config, boolean sample,
                         boolean active, boolean scores) {
        long now = System.nanoTime();
        if (lastConfig == config && now < refreshAt && focused == active && !sorted.isEmpty()) return;
        lastConfig = config;
        refreshAt = now + 150_000_000L;
        focused = active;
        labels.clear();
        sorted.clear();
        if (sample) sorted.addAll(TabSample.PLAYERS);
        else if (client.player != null) {
            sorted.addAll(client.player.connection.getListedOnlinePlayers());
            sorted.sort(source.tablens$order());
        }
        String scope = ServerScopeTracker.currentScope();
        TabOptions options = config.tab;
        Map<PlayerInfo, TabLensConfig.Match> matches = new IdentityHashMap<>();
        int max = 0;
        for (PlayerInfo info : sorted) {
            String name = info.getProfile().name();
            var match = config.findMatch(name, scope);
            matches.put(info, match);
            Component display = info.getTabListDisplayName();
            if (display == null) display = PlayerTeam.formatNameForTeam(info.getTeam(), Component.literal(name));
            TabLabel label = TabLabel.create(display, name, options, match == null ? null : match.group(),
                    active ? PlayerNameStyler.resolveColor(config, match) : null);
            labels.put(info, label);
            max = Math.max(max, client.font.width(label.prefix()) + client.font.width(label.name())
                    + client.font.width(label.suffix()));
        }
        naturalWidth = max + 16 + (options.faces ? 11 : 0) + (options.ping == TabOptions.Ping.HIDE ? 0 : 30)
                + (scores ? 30 : 0);
        Comparator<PlayerInfo> byName = Comparator.comparing(p -> p.getProfile().name(), String.CASE_INSENSITIVE_ORDER);
        Comparator<PlayerInfo> order = switch (options.sort) {
            case SERVER -> null;
            case NAME -> byName;
            case PING -> Comparator.comparingInt((PlayerInfo p) -> p.getLatency() < 0 ? Integer.MAX_VALUE : p.getLatency())
                    .thenComparing(byName);
            case GROUP -> TabStateTracker.groupedComparator(config, sorted, matches);
            case RANK -> Comparator.comparingInt((PlayerInfo p) -> labels.get(p).rank()).thenComparing(byName);
            case TAG -> Comparator.comparing((PlayerInfo p) -> labels.get(p).tag(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(byName);
        };
        if (order != null) sorted.sort(order);
        if (options.reverse) java.util.Collections.reverse(sorted);
    }

    public void render(GuiGraphicsExtractor g, TabSource source, TabLensConfig config,
                       int x, int y, int width, int height, Scoreboard scoreboard, Objective objective) {
        Minecraft client = Minecraft.getInstance();
        Font font = client.font;
        if (preview && (!config.enabled || !config.tab.custom)) {
            original(g, source, config, width, height, scoreboard, objective);
            return;
        }
        boolean sample = preview && client.player == null;
        boolean active = !preview && TabLensClient.isActivationActive();
        prepare(client, source, config, sample, active, objective != null);
        List<PlayerInfo> players = tracker.process(sorted, config, active, preview).toList();
        TabOptions options = config.tab;
        scale = Math.min(options.scale / 100f, Math.max(1f, width / 145f));
        width = (int) (width / scale);
        height = (int) (height / scale);
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        int available = Math.max(1, width - 12);
        Component header = sample ? Component.literal("★  ★  ★\nTPS 20   MSPT 18") : source.tablens$header();
        Component footer = sample ? Component.literal("VANILLASQUAD   130/300") : source.tablens$footer();
        if (header != null && options.header == TabOptions.Header.TEXT) {
            header = Component.literal(TabLabel.textHeader(header.getString()));
        }
        List<FormattedCharSequence> top = lines(font, options.header == TabOptions.Header.HIDE ? null : header, available);
        List<FormattedCharSequence> bottom = lines(font, options.footer ? footer : null, available);
        int rowHeight = options.spacing.height;
        int maxLines = Math.max(0, (height - 38 - rowHeight) / 10);
        top = top.subList(0, Math.min(top.size(), maxLines));
        bottom = bottom.subList(0, Math.min(bottom.size(), maxLines - top.size()));
        int bands = (top.size() + bottom.size()) * 10;
        TabGrid grid = TabGrid.fit(available, height - 38 - bands, players.size(), naturalWidth, options, page);
        page = grid.page();
        pages = grid.pages();
        int w = grid.columns() * grid.cellWidth();
        for (var line : top) w = Math.max(w, font.width(line) + 8);
        for (var line : bottom) w = Math.max(w, font.width(line) + 8);
        w = Math.min(available, w);
        int left = x + (width - w) / 2;
        int topY = y + 8;
        base = topY + 19 + top.size() * 10;
        int end = base + grid.rows() * rowHeight + bottom.size() * 10 + 3;
        g.enableScissor(left, topY, left + w, Math.min(end, y + height));
        TabAppearance theme = options.appearance;
        int opacity = theme.opacity;
        int border = theme.border.argb(opacity);
        g.fill(left, topY, left + w, end, theme.background.argb(opacity));
        g.fill(left, topY, left + w, topY + 16, theme.heading.argb(opacity));
        if ((border >>> 24) > 0) g.outline(left, topY, w, end - topY, border);
        String right = pages > 1 ? (page + 1) + "/" + pages : "";
        if (!preview && pages > 1 && font.width(TabLensClient.pageKeys() + right) + 100 < w) {
            right = TabLensClient.pageKeys() + "   " + right;
        }
        String unit = Component.translatable("tablens.ms").getString();
        if (options.ping != TabOptions.Ping.HIDE && font.width(unit + right) + 100 < w) {
            right = right.isEmpty() ? unit : unit + "    " + right;
        }
        String title = Component.translatable(sample ? "tablens.sample" : "tablens.list", players.size()).getString();
        int free = w - font.width(right) - 12;
        boolean dark = theme.darkTitle();
        g.text(font, font.plainSubstrByWidth(title, Math.max(0, free)), left + 5, topY + 4, dark ? 0xFF101319 : 0xFFF4F6FA, theme.shadow && !dark);
        g.text(font, right, left + w - font.width(right) - 5, topY + 4, dark ? 0xFF1E2831 : 0xFFCED8E6, theme.shadow && !dark);
        for (int i = 0; i < top.size(); i++) g.centeredText(font, top.get(i), left + w / 2, topY + 18 + i * 10, -1);
        lastGrid = grid;
        visible = players;
        lineHeight = rowHeight;
        origin = x + (width - grid.columns() * grid.cellWidth()) / 2;
        if ((border >>> 24) > 0) {
            for (int col = 1; col < grid.columns(); col++) {
                int line = origin + col * grid.cellWidth();
                g.fill(line, base, line + 1, base + grid.rows() * rowHeight, border);
            }
        }
        int odd = theme.odd.argb(opacity);
        int even = theme.even.argb(opacity);
        for (int i = grid.start(); i < grid.end(); i++) {
            int offset = i - grid.start();
            int col = offset / grid.rows();
            int row = offset % grid.rows();
            int cell = origin + col * grid.cellWidth();
            int lineY = base + row * rowHeight;
            PlayerInfo info = players.get(i);
            g.fill(cell + 2, lineY, cell + grid.cellWidth() - 2, lineY + rowHeight,
                    row % 2 == 0 ? odd : even);
            drawRow(g, font, info, labels.get(info), options, cell + 5, cell + grid.cellWidth() - 5,
                    lineY + (rowHeight - 8) / 2, scoreboard, objective);
        }
        if (players.isEmpty()) g.centeredText(font, Component.translatable("tablens.empty"), left + w / 2, base + 1, -1);
        for (int i = 0; i < bottom.size(); i++) {
            g.centeredText(font, bottom.get(i), left + w / 2, base + grid.rows() * rowHeight + 2 + i * 10, -1);
        }
        g.disableScissor();
        g.pose().popMatrix();
    }

    private static List<FormattedCharSequence> lines(Font font, Component text, int width) {
        if (text == null || text.getString().isBlank()) return List.of();
        return font.split(text, width).stream().limit(3).toList();
    }

    private static void drawRow(GuiGraphicsExtractor g, Font font, PlayerInfo info, TabLabel label, TabOptions options,
                                int left, int right, int y, Scoreboard scores, Objective objective) {
        boolean shadow = options.appearance.shadow;
        if (options.faces && right - left > 48) {
            PlayerFaceExtractor.extractRenderState(g, info.getSkin(), left, y, 8);
            left += 11;
        }
        if (options.ping != TabOptions.Ping.HIDE) {
            int ping = info.getLatency();
            String number = ping < 0 ? "—" : ping > 9999 ? "9999+" : Integer.toString(ping);
            int color = options.ping == TabOptions.Ping.NUMBER || ping < 0 ? 0xFFCDD4DF
                    : ping < 100 ? 0xFF85E7AD : ping < 180 ? 0xFFFFCF78 : 0xFFFF8C88;
            right -= font.width(number);
            g.text(font, number, right, y, color, shadow);
            right -= 5;
        }
        if (objective != null && scores != null && right - left >= 60) {
            var score = scores.getPlayerScoreInfo(ScoreHolder.forNameOnly(info.getProfile().name()), objective);
            if (score != null) {
                String value = Integer.toString(score.value());
                if (font.width(value) + 32 < right - left) {
                    right -= font.width(value);
                    g.text(font, value, right, y, 0xFFFFDE94, shadow);
                    right -= 5;
                }
            }
        }
        int nameWidth = font.width(label.name());
        int prefixWidth = font.width(label.prefix());
        int room = right - left;
        if (room < 1) return;
        int allowed = Math.max(0, room - nameWidth);
        if (prefixWidth > 0 && allowed >= 6) {
            int used = Math.min(prefixWidth, allowed);
            if (used < prefixWidth) {
                int dots = font.width("…");
                int limit = Math.max(0, used - dots - 3);
                var cut = font.substrByWidth(label.prefix(), limit);
                g.text(font, net.minecraft.locale.Language.getInstance().getVisualOrder(cut), left, y, 0xFFB6C2D3, shadow);
                if (dots + 2 <= used) g.text(font, "…", left + limit, y, 0xFFB6C2D3, shadow);
            } else {
                g.text(font, label.prefix(), left, y, 0xFFB6C2D3, shadow);
            }
            left += used;
        }
        drawFit(g, font, label.name(), left, y, right - left, -1, shadow);
        if (info.getGameMode() == GameType.SPECTATOR) {
            g.fill(left, y + 8, Math.min(right, left + nameWidth), y + 9, 0xFF9AA2AD);
        }
        left += nameWidth;
        if (left < right) drawFit(g, font, label.suffix(), left, y, right - left, 0xFFB6C2D3, shadow);
    }

    private static void drawFit(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int room, int color, boolean shadow) {
        if (font.width(text) <= room) {
            g.text(font, text, x, y, color, shadow);
        } else {
            var cut = font.substrByWidth(text, room);
            g.text(font, net.minecraft.locale.Language.getInstance().getVisualOrder(cut), x, y, color, shadow);
        }
    }
}
