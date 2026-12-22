package org.lts.tablens.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lts.tablens.TabBoard;
import org.lts.tablens.TabLensClient;
import org.lts.tablens.TabLensConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class GroupMembersScreen extends LensPanel {
    private final TabLensConfig.Profile profile;
    private final TabLensConfig.PlayerGroup group;
    private final List<PanelButton> rows = new ArrayList<>();
    private List<String> online = List.of();
    private final Map<String, Integer> latency = new HashMap<>();
    private List<String> filtered = List.of();
    private int page;
    private int capacity;
    private int section;
    private int ticks;
    private String query = "";
    private String input = "";
    private String editing;
    private Component status;
    private boolean armed;
    private boolean focusEntry;
    private boolean busy;
    private EditBox search;
    private EditBox entry;
    private PanelButton submit;
    private PanelButton prevPage;
    private PanelButton nextPage;

    GroupMembersScreen(Screen parent, TabLensConfig draft, TabLensConfig.Profile profile,
                       TabLensConfig.PlayerGroup group) {
        super(old("screen.members", group.name), parent, draft);
        this.profile = profile;
        this.group = group;
    }

    private static boolean same(String a, String b, boolean sensitive) {
        return sensitive ? a.equals(b) : a.equalsIgnoreCase(b);
    }

    static void toggle(TabLensConfig.PlayerGroup group, String name, boolean sensitive) {
        boolean removed = group.members.removeIf(member -> same(name, member, sensitive));
        if (!removed && group.members.size() < TabLensConfig.MAX_MEMBERS_PER_GROUP) {
            group.members.add(name);
        }
    }

    private boolean contains(String name) {
        return group.members.stream().anyMatch(member -> same(name, member, draft.caseSensitive));
    }

    @Override
    protected void init() {
        super.init();
        rows.clear();
        int half = (inner - 27) / 2;
        tab(tr("members"), left, 24, half, section == 0, () -> switchSection(0));
        tab(tr("online"), left + half + 2, 24, half, section == 1, () -> switchSection(1));
        tab(Component.literal("…"), left + inner - 23, 24, 23, section == 2, () -> switchSection(2))
                .setTooltip(Tooltip.create(tr("tools")));
        if (section == 2) {
            tools();
        } else {
            search = addRenderableWidget(new EditBox(font, left + 1, 49, inner - 2, 18, old("field.member_filter")));
            search.setMaxLength(64);
            search.setHint(old("field.member_filter"));
            search.setValue(query);
            search.setResponder(value -> {
                query = value;
                page = 0;
                status = null;
                refresh();
            });
            capacity = Math.max(1, (height - 72 - 86) / 20);
            int y = height - 79;
            prevPage = action(Component.literal("<"), left, y, 23, () -> turn(-1));
            nextPage = action(Component.literal(">"), left + inner - 23, y, 23, () -> turn(1));
            prevPage.setTooltip(Tooltip.create(tr("prev_members")));
            nextPage.setTooltip(Tooltip.create(tr("next_members")));
            entry = addRenderableWidget(new EditBox(font, left + 1, height - 55, inner - 29, 18, tr("entry")));
            entry.setMaxLength(64);
            entry.setHint(tr("entry"));
            entry.setValue(input);
            entry.setResponder(text -> {
                input = text;
                status = null;
                if (text.isEmpty()) editing = null;
                updateSubmit();
            });
            submit = action(Component.literal("+"), left + inner - 24, height - 56, 24, this::submit);
            updateSubmit();
            online = players();
            refresh();
        }
        action(Component.translatable("gui.done"), left, height - 26, inner, this::onClose);
    }

    private List<String> players() {
        latency.clear();
        for (var player : TabBoard.listed(minecraft)) {
            latency.put(player.getProfile().name(), player.getLatency());
        }
        return latency.keySet().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    @Override
    public void tick() {
        if (section == 1 && ++ticks % 20 == 0) {
            var current = players();
            if (!online.equals(current)) {
                online = current;
                refresh();
            }
        }
    }

    private void updateSubmit() {
        submit.active = !input.isBlank();
        submit.setMessage(Component.literal(editing == null ? "+" : "✓"));
        submit.setTooltip(Tooltip.create(editing == null ? old("button.add") : tr("rename")));
    }

    private void switchSection(int target) {
        if (busy) return;
        section = target;
        page = 0;
        armed = false;
        status = null;
        rebuildWidgets();
    }

    private void refresh() {
        if (section == 2) return;
        for (PanelButton row : rows) removeWidget(row);
        rows.clear();
        String needle = query.strip().toLowerCase(Locale.ROOT);
        filtered = (section == 0 ? group.members : online).stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(needle)).toList();
        page = Math.clamp(page, 0, pages() - 1);
        prevPage.active = page > 0;
        nextPage.active = page + 1 < pages();
        for (int i = page * capacity; i < Math.min(filtered.size(), (page + 1) * capacity); i++) {
            String name = filtered.get(i);
            int y = 72 + (i % capacity) * 20;
            boolean selected = section == 1 ? contains(name) : name.equals(editing);
            PanelButton row = widget(Component.literal(name), left, y, inner - 23, 18, PanelButton.Kind.ROW,
                    null, () -> selected, null, () -> {
                        if (section == 1) selectPlayer(name);
                        else edit(name);
                    });
            row.setTooltip(Tooltip.create(section == 1 ? onlineInfo(name, selected) : tr("edit_name", name)));
            row.setTooltipDelay(java.time.Duration.ofMillis(450));
            rows.add(row);
            boolean remove = section == 0 || selected;
            PanelButton change = widget(tr(remove ? "remove_name" : "add_name", name),
                    left + inner - 21, y, 21, 18, PanelButton.Kind.ACTION,
                    () -> Component.literal(remove ? "−" : "+"), null, null, () -> selectPlayer(name));
            change.setTooltip(Tooltip.create(change.getMessage()));
            change.setTooltipDelay(java.time.Duration.ofMillis(450));
            rows.add(change);
        }
    }

    private Component onlineInfo(String name, boolean selected) {
        var info = Component.literal(name);
        int ping = latency.getOrDefault(name, -1);
        if (ping >= 0) info.append("  " + ping + " ms");
        var match = profile.findMatch(name, draft.caseSensitive);
        if (match != null) {
            String key = match.group() != group ? "online.in_group"
                    : selected ? "online.in_this_group" : "online.by_mask";
            info.append("\n").append(old(key, match.group().name));
        }
        return info.append("\n").append(old(selected ? "button.remove" : "button.add"));
    }

    private int pages() {
        return Math.max(1, Math.ceilDiv(filtered.size(), capacity));
    }

    private void turn(int by) {
        page = Math.clamp(page + by, 0, pages() - 1);
        status = null;
        refresh();
    }

    private void edit(String name) {
        editing = name;
        entry.setValue(name);
        entry.setCursorPosition(name.length());
        focusEntry = true;
        status = null;
        updateSubmit();
        refresh();
    }

    private void submit() {
        String name = input.strip();
        if (name.isBlank()) return;
        int index = editing == null ? -1 : group.members.indexOf(editing);
        if (group.members.stream().anyMatch(member -> !member.equals(editing) && same(member, name, draft.caseSensitive))) {
            status = tr("duplicate");
            return;
        }
        if (index >= 0) {
            var copy = new ArrayList<>(group.members);
            copy.set(index, name);
            group.members = copy;
        } else if (group.members.size() < TabLensConfig.MAX_MEMBERS_PER_GROUP) {
            group.members.add(name);
            index = group.members.size() - 1;
        } else {
            status = tr("limit");
            return;
        }
        editing = null;
        input = query = "";
        section = 0;
        status = null;
        page = index / capacity;
        rebuildWidgets();
        focusEntry = true;
    }

    private void focusEditor() {
        if (!focusEntry) return;
        focusEntry = false;
        setFocused(entry);
        entry.setFocused(true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        boolean result = super.mouseClicked(event, twice);
        focusEditor();
        return result;
    }

    @Override
    protected boolean selectPlayer(String name) {
        if (busy || section == 2) return false;
        if (!contains(name) && group.members.size() >= TabLensConfig.MAX_MEMBERS_PER_GROUP) {
            status = tr("limit");
            return true;
        }
        toggle(group, name, draft.caseSensitive);
        if (editing != null && same(name, editing, draft.caseSensitive)) {
            editing = null;
            entry.setValue("");
        }
        status = null;
        refresh();
        board.invalidate();
        return true;
    }

    @Override
    protected void drawPanel(GuiGraphicsExtractor g, int mx, int my) {
        titleLine(g, group.name, Integer.toString(group.members.size()), 0xFFBBC7D6);
        if (section != 2) {
            if (filtered.isEmpty()) hint(g, tr("no_matches"), 80);
            String count = status == null ? (page + 1) + " / " + pages() + "   ·   " + filtered.size() : status.getString();
            g.centeredText(font, font.plainSubstrByWidth(count, inner - 52), left + inner / 2, height - 73,
                    status == null ? 0xFFCCD5E0 : 0xFFFFBB87);
            String name = board.nameAt(mx, my);
            if (name != null) g.setTooltipForNextFrame(tr(contains(name) ? "remove_name" : "add_name", name), mx, my);
        } else {
            hint(g, status == null ? tr("members_hint") : status, 166);
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (section != 2 && x >= split && dy != 0) {
            turn(dy < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (section != 2) {
            if (getFocused() == entry && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
                submit();
                focusEditor();
                return true;
            }
            if (event.key() == InputConstants.KEY_PAGEDOWN || event.key() == InputConstants.KEY_PAGEUP) {
                turn(event.key() == InputConstants.KEY_PAGEDOWN ? 1 : -1);
                return true;
            }
        }
        if (event.key() == InputConstants.KEY_S && event.hasControlDown()) {
            onClose();
            return true;
        }
        boolean result = super.keyPressed(event);
        focusEditor();
        return result;
    }

    private void tools() {
        action(old("button.sort_members"), left, 49, inner, () -> {
            if (busy) return;
            var sorted = new ArrayList<String>();
            var unique = new java.util.TreeSet<String>(draft.caseSensitive ? Comparator.naturalOrder() : String.CASE_INSENSITIVE_ORDER);
            for (String name : group.members) if (unique.add(name)) sorted.add(name);
            sorted.sort(String.CASE_INSENSITIVE_ORDER);
            group.members = sorted;
            switchSection(0);
        });
        action(old("button.import_txt"), left, 72, inner, () -> dialog(false, this::importText));
        action(old("button.export_profile"), left, 95, inner, () -> dialog(true, this::exportProfile));
        action(old("button.import_profile"), left, 118, inner, () -> dialog(false, this::importProfile));
        action(old(armed ? "button.confirm" : "button.clear_members"), left, 141, inner, () -> {
            if (busy) return;
            if (armed) {
                group.members = new ArrayList<>();
                editing = null;
                input = "";
                switchSection(0);
            } else {
                armed = true;
                rebuildWidgets();
            }
        });
    }

    private void dialog(boolean save, Consumer<String> callback) {
        if (busy) return;
        armed = false;
        rebuildWidgets();
        try {
            Consumer<String> selected = path -> {
                if (path != null && minecraft.gui.screen() == this) callback.accept(path);
            };
            if (save) FileDialogs.saveFile(minecraft, "tablens-profile.json", selected);
            else FileDialogs.openFile(minecraft, false, selected);
        } catch (RuntimeException | LinkageError error) {
            TabLensClient.LOGGER.warn("Could not open file dialog", error);
            status = old("import.no_dialog");
        }
    }

    private <T> void transfer(Supplier<T> operation, Consumer<T> finish) {
        busy = true;
        status = Component.literal("…");
        CompletableFuture.supplyAsync(operation).whenCompleteAsync((result, failure) -> {
            busy = false;
            if (minecraft.gui.screen() != this) return;
            if (failure != null) {
                TabLensClient.LOGGER.warn("Profile transfer failed", failure);
                status = old("import.failed");
            } else finish.accept(result);
            board.invalidate();
        }, minecraft);
    }

    private void importText(String path) {
        if (!path.toLowerCase(Locale.ROOT).endsWith(".txt")) {
            status = old("import.not_txt");
            return;
        }
        transfer(() -> {
            try {
                Path file = Path.of(path);
                if (Files.size(file) > TabLensConfig.MAX_TRANSFER_BYTES) return null;
                return Files.readString(file);
            } catch (java.io.IOException error) {
                throw new java.io.UncheckedIOException(error);
            }
        }, text -> {
            if (text == null) {
                status = old("import.too_large");
                return;
            }
            int before = group.members.size();
            var unique = new java.util.TreeSet<String>(draft.caseSensitive ? Comparator.naturalOrder() : String.CASE_INSENSITIVE_ORDER);
            unique.addAll(group.members);
            for (String part : text.split("[,;\\r\\n]+")) {
                if (group.members.size() >= TabLensConfig.MAX_MEMBERS_PER_GROUP) break;
                String name = part.replace("\uFEFF", "").strip();
                if (!name.isEmpty() && name.length() <= 64 && unique.add(name)) group.members.add(name);
            }
            status = old("import.added", group.members.size() - before);
        });
    }

    private void exportProfile(String selected) {
        var snapshot = profile.copy();
        Path file = Path.of(selected.toLowerCase(Locale.ROOT).endsWith(".json") ? selected : selected + ".json");
        transfer(() -> TabLensConfig.exportProfile(snapshot, file),
                ok -> status = old(ok ? "export.success" : "export.failed"));
    }

    private void importProfile(String path) {
        transfer(() -> TabLensConfig.importProfile(Path.of(path)), imported -> {
            if (imported == null) {
                status = old("import_profile.failed");
                return;
            }
            profile.name = imported.name;
            profile.groups = imported.groups;
            onClose();
        });
    }
}
