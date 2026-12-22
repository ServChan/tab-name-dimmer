package org.lts.tablens.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lts.tablens.GroupGradient;
import org.lts.tablens.ServerScopeTracker;
import org.lts.tablens.TabAppearance;
import org.lts.tablens.TabLensConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public final class TabLensScreen extends LensPanel {
    private static final String[] TABS = {"layout", "names", "groups", "appearance"};
    private record Label(String text, int y) {}
    private final List<Label> labels = new ArrayList<>();
    private final List<Runnable> updates = new ArrayList<>();
    private int tab;
    private int groupIndex;
    private int step;
    private boolean saving;
    private boolean failed;
    private record Choice(Component heading, List<Component> items, int selected, IntConsumer pick) {}
    private Choice choice;
    private int choicePage;
    private int pageSize;

    public TabLensScreen(Screen parent) {
        super(Component.literal("TabLens"), parent, TabLensConfig.currentCopy());
    }

    private boolean enabled() {
        return draft.enabled && draft.tab.custom;
    }

    @Override
    protected void init() {
        super.init();
        if (!enabled()) tab = 0;
        step = Math.min(28, (height - 80) / 8);
        labels.clear();
        updates.clear();
        if (choice != null) {
            options();
            return;
        }
        int textWidth = 0;
        for (String id : TABS) textWidth += font.width(tr(id));
        int extra = inner - textWidth - (TABS.length - 1) * 2;
        int x = left;
        for (int i = 0; i < TABS.length; i++) {
            int target = i;
            int padding = extra / (TABS.length - i);
            int w = font.width(tr(TABS[i])) + padding;
            extra -= padding;
            tab(tr(TABS[i]), x, 24, w, i == tab, () -> {
                tab = target;
                rebuildWidgets();
            }).active = i == 0 || enabled();
            x += w + 2;
        }
        var opt = draft.tab;
        switch (tab) {
            case 0 -> {
                toggle(0, "custom", this::enabled, value -> {
                    opt.custom = value;
                    if (value) draft.enabled = true;
                    board.resetPage();
                    rebuildWidgets();
                });
                if (enabled()) {
                    cycle(1, "sort", () -> opt.sort, v -> opt.sort = v);
                    toggle(2, "reverse", () -> opt.reverse, v -> opt.reverse = v);
                    cycle(3, "spacing", () -> opt.spacing, v -> opt.spacing = v);
                    var counts = java.util.stream.IntStream.rangeClosed(0, 12)
                            .mapToObj(i -> i == 0 ? tr("auto") : Component.literal("" + i)).toList();
                    value(4, "columns", counts, opt.columns, i -> opt.columns = i, 0);
                    var scales = List.of(75, 100, 125, 150);
                    value(5, "scale", scales.stream().map(i -> (Component) Component.literal(i + "%")).toList(),
                            Math.clamp(Math.round(opt.scale / 25f) - 3, 0, 3), i -> opt.scale = scales.get(i), 0);
                    cycle(6, "ping", () -> opt.ping, v -> opt.ping = v);
                }
                action(tr("advanced"), left, row(7), inner, () ->
                        minecraft.gui.setScreen(new TabLensConfigScreen(this, draft.copy())));
            }
            case 1 -> {
                cycle(0, "rank", () -> opt.rank, v -> opt.rank = v);
                toggle(1, "tags", () -> opt.tags, v -> opt.tags = v);
                toggle(2, "icons", () -> opt.icons, v -> opt.icons = v);
                toggle(3, "faces", () -> opt.faces, v -> opt.faces = v);
                cycle(4, "header", () -> opt.header, v -> opt.header = v);
                toggle(5, "footer", () -> opt.footer, v -> opt.footer = v);
                color(6, () -> opt.color, () -> !opt.serverColors, v -> opt.serverColors = !v, v -> opt.color = v);
            }
            case 2 -> groupPanel();
            case 3 -> appearancePanel();
        }
        footer(old("button.cancel"), this::onClose, old("button.save"), this::save);
        updates.forEach(Runnable::run);
    }

    private void groupPanel() {
        String scope = ServerScopeTracker.currentScope();
        var profile = draft.activeProfile(scope);
        var groups = profile.groups;
        groupIndex = Math.clamp(groupIndex, 0, groups.size() - 1);
        var group = groups.get(groupIndex);
        value(0, "group", groups.stream().map(g -> (Component) Component.literal(g.name)).toList(),
                groupIndex, i -> groupIndex = i, 23).setTooltip(Tooltip.create(tr("next_group", group.name)));
        var add = action(Component.literal("+"), left + inner - 21, row(0), 21, () -> {
            var added = TabLensConfig.PlayerGroup.defaultGroup();
            added.name = tr("new_group", groups.size() + 1).getString();
            added.colorizeNames = true;
            groupIndex = groups.size();
            groups.add(added);
            rebuildWidgets();
        });
        add.active = groups.size() < TabLensConfig.MAX_GROUPS;
        add.setTooltip(Tooltip.create(old("button.add_group")));
        toggle(1, "active", () -> group.enabled, v -> group.enabled = v);
        field(2, "tag", group.tabTag, 12, v -> group.tabTag = v);
        field(3, "icon", group.tabIcon, 4, v -> group.tabIcon = v);
        int mode = !group.colorizeNames ? 0 : group.gradient ? 2 : 1;
        value(4, "name_style", List.of(tr("shared"), tr("solid"), tr("gradient")), mode, i -> {
            group.colorizeNames = i != 0;
            group.gradient = i == 2;
        }, 0);
        if (group.gradient && group.colorizeNames) {
            int half = (inner - 24) / 2;
            swatch("start_color", left, row(5), half, () -> group.color, v -> group.color = v);
            action(Component.literal("⇄"), left + half + 2, row(5), 20, () -> {
                int first = group.color;
                group.color = group.gradientEnd;
                group.gradientEnd = first;
            }).setTooltip(Tooltip.create(tr("reverse_colors")));
            swatch("end_color", left + half + 24, row(5), inner - half - 24, () -> group.gradientEnd, v -> group.gradientEnd = v);
        } else {
            label(5, "paint");
            int start = inner * 2 / 5;
            widget(tr("palette"), left + start, row(5) + 1, inner - start, 18, PanelButton.Kind.SWATCH,
                    () -> Component.literal(ColorPanel.hex(group.color)), null, () -> group.color,
                    () -> minecraft.gui.setScreen(new ColorPanel(this, draft, group.color, group.colorizeNames,
                            v -> group.colorizeNames = v, v -> group.color = v)));
        }
        var members = action(old("button.manage_members_count", group.members.size()), left, row(6), inner,
                () -> minecraft.gui.setScreen(new GroupMembersScreen(this, draft, profile, group)));
        updates.add(() -> members.setMessage(old("button.manage_members_count", group.members.size())));
        action(old("button.manage_groups"), left, row(7), inner,
                () -> minecraft.gui.setScreen(new GroupManagerScreen(this, draft, scope)));
    }

    private void swatch(String key, int x, int y, int width, IntSupplier color, IntConsumer set) {
        widget(tr(key), x, y + 1, width, 18, PanelButton.Kind.SWATCH,
                () -> Component.literal(ColorPanel.hex(color.getAsInt())), null, color,
                () -> minecraft.gui.setScreen(new ColorPanel(this, draft, color.getAsInt(), true, ignored -> {}, set)))
                .setTooltip(Tooltip.create(tr(key)));
    }

    private void appearancePanel() {
        var theme = draft.tab.appearance;
        var presets = TabAppearance.Preset.values();
        var names = java.util.Arrays.stream(presets)
                .map(p -> tr("preset." + p.name().toLowerCase(Locale.ROOT))).toList();
        value(0, "preset", names, theme::presetIndex, i -> draft.tab.appearance = TabAppearance.preset(presets[i]), 0);
        label(1, "opacity");
        int start = Math.max(inner * 2 / 5, font.width(tr("opacity")) + 6);
        addRenderableWidget(new OpacitySlider(left + start, row(1) + 1, inner - start, tr("opacity"),
                () -> theme.opacity, value -> theme.opacity = value));
        layer(2, "background", theme.background);
        layer(3, "heading", theme.heading);
        layer(4, "odd", theme.odd);
        layer(5, "even", theme.even);
        layer(6, "border", theme.border);
        toggle(7, "shadow", () -> theme.shadow, value -> theme.shadow = value);
    }

    private void layer(int index, String key, TabAppearance.Layer layer) {
        label(index, key);
        int start = inner * 2 / 5;
        int width = inner >= 210 ? 66 : 22;
        int y = row(index) + 1;
        var button = widget(tr(key), left + start, y, width, 18, PanelButton.Kind.SWATCH,
                () -> width == 22 ? Component.empty() : Component.literal(ColorPanel.hex(layer.color)), null,
                () -> layer.color, () -> {
                    int originalAlpha = layer.alpha;
                    minecraft.gui.setScreen(new ColorPanel(this, draft, layer.color, originalAlpha > 0,
                            on -> layer.alpha = on ? (originalAlpha == 0 ? 128 : originalAlpha) : 0,
                            v -> layer.color = v));
                });
        button.setTooltip(Tooltip.create(tr(key).copy().append(" " + ColorPanel.hex(layer.color))));
        int slider = start + width + 4;
        addRenderableWidget(new OpacitySlider(left + slider, y, inner - slider, tr(key),
                () -> (layer.alpha * 100 + 127) / 255, value -> layer.alpha = (value * 255 + 50) / 100));
    }

    void acceptAdvanced(TabLensConfig config) {
        draft = config;
        board.clear();
    }

    private int row(int index) {
        return 48 + step * index;
    }

    private void label(int index, String key) {
        labels.add(new Label(tr(key).getString(), row(index) + 6));
    }

    private void toggle(int index, String key, BooleanSupplier get, Consumer<Boolean> set) {
        label(index, key);
        toggleAt(index, key, get, set);
    }

    private void toggleAt(int index, String key, BooleanSupplier get, Consumer<Boolean> set) {
        PanelButton button = widget(tr(key), left + inner - 28, row(index), 28, 20, PanelButton.Kind.SWITCH,
                null, get, null, () -> {
                    set.accept(!get.getAsBoolean());
                    updates.forEach(Runnable::run);
                });
        updates.add(() -> button.setMessage(tr(key).copy().append(" ").append(old(get.getAsBoolean() ? "state.on" : "state.off"))));
    }

    private PanelButton value(int index, String key, List<Component> items, int selected, IntConsumer pick, int reserve) {
        return value(index, key, items, () -> selected, pick, reserve);
    }

    private PanelButton value(int index, String key, List<Component> items, IntSupplier current, IntConsumer pick, int reserve) {
        label(index, key);
        int start = Math.min(inner / 2, Math.max(font.width(tr(key)) + 6, inner * 2 / 5));
        Component custom = tr("choose");
        Supplier<Component> value = () -> {
            int selected = current.getAsInt();
            return selected < 0 ? custom : items.get(selected);
        };
        return widget(tr(key).copy().append(" ").append(value.get()), left + start, row(index) + 1,
                inner - start - reserve, 18, PanelButton.Kind.VALUE, value, null, null, () -> {
                    choice = new Choice(tr(key), items, current.getAsInt(), pick);
                    choicePage = -1;
                    rebuildWidgets();
                });
    }

    private <T extends Enum<T>> void cycle(int index, String key, Supplier<T> get, Consumer<T> set) {
        T current = get.get();
        T[] values = current.getDeclaringClass().getEnumConstants();
        var labels = java.util.Arrays.stream(values)
                .map(v -> tr(key + "." + v.name().toLowerCase(Locale.ROOT))).toList();
        value(index, key, labels, current.ordinal(), i -> set.accept(values[i]), 0);
    }

    private void options() {
        pageSize = Math.max(1, (height - 82) / 22);
        int last = (choice.items.size() - 1) / pageSize;
        choicePage = choicePage < 0 ? choice.selected / pageSize : Math.min(choicePage, last);
        int first = choicePage * pageSize;
        for (int i = first; i < Math.min(choice.items.size(), first + pageSize); i++) {
            int target = i;
            boolean selected = choice.selected == i;
            var text = choice.items.get(i);
            widget(text, left, 25 + (i - first) * 22, inner, 20, PanelButton.Kind.ROW,
                    () -> selected ? Component.literal("✓ ").append(text) : text, () -> selected, null, () -> {
                        choice.pick.accept(target);
                        board.resetPage();
                        onClose();
                    });
        }
        if (last > 0) {
            int half = (inner - 4) / 2;
            action(Component.literal("<"), left, height - 56, half, () -> changePage(-1)).active = choicePage > 0;
            action(Component.literal(">"), left + half + 4, height - 56, half, () -> changePage(1)).active = choicePage < last;
        }
        action(Component.translatable("gui.back"), left, height - 26, inner, this::onClose);
    }

    private void changePage(int by) {
        choicePage = Math.clamp(choicePage + by, 0, (choice.items.size() - 1) / pageSize);
        rebuildWidgets();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (choice != null && x >= split && dy != 0) {
            changePage(dy < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    private void field(int index, String id, String value, int limit, Consumer<String> set) {
        label(index, id);
        int start = inner * 2 / 5;
        EditBox field = addRenderableWidget(new EditBox(font, left + start + 1, row(index) + 1,
                inner - start - 2, 18, tr(id)));
        field.setMaxLength(limit);
        field.setValue(value);
        field.setHint(tr("inherit"));
        field.setTooltip(Tooltip.create(tr("override")));
        field.setResponder(v -> {
            set.accept(v);
            board.invalidate();
        });
    }

    private void color(int index, IntSupplier color, BooleanSupplier enabled, Consumer<Boolean> toggle, IntConsumer set) {
        label(index, "paint");
        toggleAt(index, "paint", enabled, toggle);
        int start = inner < 190 ? 42 : inner * 2 / 5;
        var swatch = widget(tr("palette"), left + start, row(index) + 1, inner - start - 33, 18, PanelButton.Kind.SWATCH,
                () -> Component.literal(ColorPanel.hex(color.getAsInt())), null, color,
                () -> minecraft.gui.setScreen(new ColorPanel(this, draft, color.getAsInt(), enabled.getAsBoolean(), toggle, set)));
        swatch.setTooltip(Tooltip.create(tr("palette")));
    }

    @Override
    protected void drawPanel(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (choice != null) {
            String position = choice.items.size() > pageSize ? (choicePage + 1) + " / " + Math.ceilDiv(choice.items.size(), pageSize) : "";
            titleLine(g, choice.heading.getString(), position, 0xFFBBC7D6);
            return;
        }
        Component state = failed ? tr("error") : tr(enabled() ? "live" : "disabled");
        titleLine(g, "TabLens", state.getString(), failed ? 0xFFFF8989 : 0xFFBBC7D6);
        for (var label : labels) g.text(font, label.text, left + 1, label.y, 0xFFE0E6EE, false);
        if (!enabled()) hint(g, tr("original_hint"), row(1) + 4);
        else if (tab == 2) {
            var group = draft.activeProfile(ServerScopeTracker.currentScope()).groups.get(groupIndex);
            int y = row(8) + 6;
            if (group.gradient && group.colorizeNames && y + 24 < height - 33) {
                for (int i = 0; i < inner; i++) {
                    int rgb = GroupGradient.mix(group.color, group.gradientEnd, i, inner - 1);
                    g.fill(left + i, y, left + i + 1, y + 4, 0xFF000000 | rgb);
                }
                g.centeredText(font, GroupGradient.paint("PlayerName", group), left + inner / 2, y + 10, -1);
                y += 26;
            }
            hint(g, tr("groups_hint"), y);
        } else hint(g, tr(TABS[tab] + "_hint"), row(tab == 1 ? 7 : 8) + 7);
        String hovered = board.nameAt(mouseX, mouseY);
        if (hovered != null) {
            g.setTooltipForNextFrame(tab == 2 ? tr("pick", hovered) : Component.literal(hovered), mouseX, mouseY);
        }
    }

    @Override
    protected boolean selectPlayer(String name) {
        if (tab != 2 || choice != null) return false;
        var group = draft.activeProfile(ServerScopeTracker.currentScope()).groups.get(groupIndex);
        GroupMembersScreen.toggle(group, name, draft.caseSensitive);
        updates.forEach(Runnable::run);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return saving || super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (saving) return true;
        if (getFocused() instanceof OpacitySlider slider && slider.keyPressed(event)) return true;
        if (choice != null && (event.key() == InputConstants.KEY_PAGEDOWN || event.key() == InputConstants.KEY_PAGEUP)) {
            changePage(event.key() == InputConstants.KEY_PAGEDOWN ? 1 : -1);
            return true;
        }
        if (choice == null && event.key() == InputConstants.KEY_S && event.hasControlDown()) {
            save();
            return true;
        }
        return super.keyPressed(event);
    }

    private void save() {
        if (saving) return;
        saving = true;
        var snapshot = draft.copy();
        CompletableFuture.supplyAsync(() -> TabLensConfig.save(snapshot)).whenCompleteAsync((ok, error) -> {
            saving = false;
            failed = error != null || !Boolean.TRUE.equals(ok);
            if (!failed && minecraft.gui.screen() == this) onClose();
        }, minecraft);
    }

    @Override
    public void onClose() {
        if (choice != null) {
            choice = null;
            rebuildWidgets();
        } else if (!saving) super.onClose();
    }
}
