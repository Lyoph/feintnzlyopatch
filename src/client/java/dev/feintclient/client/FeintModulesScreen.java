package dev.feintclient.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Feint Click GUI.
 * Sidebar (brand, pages, session clock) | page header + module cards | module settings panel.
 * Cards open the inspector; the switch on a card toggles the module directly.
 */
public final class FeintModulesScreen extends Screen {
    private enum Page {
        COSMETICS("Cosmetics", "Capes, auras and effects only you can see.", ClientSettings.Category.COSMETICS),
        VISUALS("Visuals", "Sky, fog and overlays drawn by the renderer.", ClientSettings.Category.VISUALS),
        HUD("HUD", "Watermark, coordinates, keystrokes and effects.", ClientSettings.Category.HUD),
        PRIVACY("Privacy", "Hide names, servers and coordinates on stream.", ClientSettings.Category.PRIVACY),
        CLIENT("Client", "How the Feint menus behave.", ClientSettings.Category.CLIENT),
        PINNED("Pinned", "Modules you starred, all in one place.", null),
        THEMES("Themes", "Pick how Feint looks. Changes apply instantly.", null);

        final String label;
        final String blurb;
        final ClientSettings.Category category;

        Page(String label, String blurb, ClientSettings.Category category) {
            this.label = label;
            this.blurb = blurb;
            this.category = category;
        }
    }

    private static final int CARD_H = 38;
    private static final int GAP = 8;
    private static final int ROW_H = 20;
    private static Page lastPage = Page.COSMETICS;

    private final Screen parent;
    private final List<AbstractWidget> dynamic = new ArrayList<>();
    private final java.util.Map<AbstractWidget, ClientSettings.Module> cards = new java.util.LinkedHashMap<>();
    private Page page = lastPage;
    private ClientSettings.Module current;
    private ClientSettings.Module capturing;
    private EditBox search;
    private String query = "";
    private int firstRow;
    private int itemCount;
    private int cols;
    private int visibleRows;
    // layout
    private int left;
    private int top;
    private int panelW;
    private int panelH;
    private int sidebarW;
    private int inspectorW;
    private int mainX;
    private int mainW;
    private int colW;
    private int gridTop;
    private int gridBottom;
    private boolean showClock;
    private String status = "";
    private long statusAt;

    public FeintModulesScreen(Screen parent) {
        super(Component.literal("Feint Client"));
        this.parent = parent;
    }

    // ================================================================== layout

    @Override
    protected void init() {
        panelW = Math.min(660, width - 20);
        panelH = Math.min(390, height - 20);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        sidebarW = Math.clamp(panelW * 19 / 100, 96, 124);

        search = new EditBox(font, 0, top + 17, 60, 12, Component.literal("Search modules"));
        search.setBordered(false);
        search.setMaxLength(60);
        search.setHint(FeintUi.text("Search modules"));
        search.setValue(query);
        search.setResponder(value -> {
            if (value.equals(query)) return;
            query = value;
            firstRow = 0;
            refresh();
        });
        addRenderableWidget(search);

        addSidebar();
        refresh();
    }

    /** Recomputes the main/inspector split and rebuilds every widget that depends on it. */
    private void refresh() {
        for (AbstractWidget widget : dynamic) {
            if (widget == getFocused()) clearFocus();
            removeWidget(widget);
        }
        dynamic.clear();
        cards.clear();

        boolean inspecting = current != null && page != Page.THEMES;
        inspectorW = inspecting ? Math.clamp(panelW * 27 / 100, 136, 172) : 0;
        mainX = left + sidebarW + 16;
        mainW = panelW - sidebarW - inspectorW - 32;
        cols = mainW >= 250 ? 2 : 1;
        colW = (mainW - GAP * (cols - 1)) / cols;
        gridTop = top + 62;
        gridBottom = top + panelH - 12;
        visibleRows = Math.max(1, (gridBottom - gridTop + GAP) / (CARD_H + GAP));

        int searchW = Math.clamp(mainW * 38 / 100, 80, 150);
        search.setX(mainX + mainW - searchW + 20);
        search.setWidth(searchW - 26);
        search.visible = searchShown();

        if (page == Page.THEMES) populateThemes();
        else populateModules();
        if (inspecting) populateInspector();
    }

    private int searchBoxX() {
        return search.getX() - 20;
    }

    /** Search hides on the themes page and when the open inspector leaves too little header room. */
    private boolean searchShown() {
        return page != Page.THEMES && (mainW >= 220 || !query.isBlank());
    }

    // ================================================================== sidebar

    private void addSidebar() {
        int x = left + 10;
        int w = sidebarW - 20;
        int y = top + 46;
        int available = top + panelH - 26 - y;
        int step = Math.clamp((available - 10) / Page.values().length, 14, 19);
        for (Page entry : Page.values()) {
            if (entry == Page.CLIENT) y += 10; // small gap before the non-feature pages
            addRenderableWidget(new FeintButton(x, y, w, step - 2, Component.literal(entry.label), button -> openPage(entry)) {
                @Override
                protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                    boolean chosen = page == entry && query.isBlank();
                    boolean hot = isHoveredOrFocused();
                    int bx = getX();
                    int by = getY();
                    int bh = getHeight();
                    if (chosen) FeintUi.surface(g, bx, by, getWidth(), bh, 5, FeintUi.OUTLINE, FeintUi.SELECTED);
                    else if (hot) FeintUi.round(g, bx, by, getWidth(), bh, 5, FeintUi.HOVER);
                    int ink = chosen ? FeintUi.TEXT : hot ? FeintUi.lerpColor(FeintUi.MUTED, FeintUi.TEXT, 0.6) : FeintUi.MUTED;
                    pageIcon(g, entry, bx + 10, by + bh / 2, ink);
                    FeintUi.label(g, font, entry.label, bx + 22, by + (bh - font.lineHeight) / 2 + 1, getWidth() - 26, ink);
                }
            });
            y += step;
        }
        showClock = y + 4 <= top + panelH - 22;
    }

    private static boolean inPage(ClientSettings.Module module, Page entry) {
        return entry == Page.PINNED ? ClientSettings.favorite(module) : module.category() == entry.category;
    }

    private void openPage(Page next) {
        page = next;
        lastPage = next;
        capturing = null;
        firstRow = 0;
        if (!query.isEmpty()) {
            query = "";
            search.setValue("");
        }
        if (next == Page.THEMES || (current != null && !inPage(current, next))) current = null;
        refresh();
    }

    /** Tiny hand-drawn glyph for each page. */
    private static void pageIcon(GuiGraphics g, Page entry, int cx, int cy, int c) {
        switch (entry) {
            case COSMETICS -> {
                FeintUi.sparkle(g, cx, cy, 3, c);
                FeintUi.ring(g, cx, cy, 5, c, true);
            }
            case VISUALS -> {
                FeintUi.ellipse(g, cx, cy, 4, 2, c);
                FeintUi.round(g, cx - 1, cy - 1, 3, 3, 1, c);
            }
            case HUD -> {
                FeintUi.round(g, cx - 4, cy - 4, 4, 4, 1, c);
                FeintUi.round(g, cx + 1, cy - 4, 4, 4, 1, c);
                FeintUi.round(g, cx - 4, cy + 1, 4, 4, 1, c);
                FeintUi.round(g, cx + 1, cy + 1, 4, 4, 1, c);
            }
            case PRIVACY -> {
                FeintUi.ring(g, cx, cy - 2, 2, c, false);
                FeintUi.round(g, cx - 3, cy - 1, 7, 5, 1, c);
            }
            case CLIENT -> { // sliders
                FeintUi.hline(g, cx - 4, cx + 5, cy - 2, c);
                FeintUi.hline(g, cx - 4, cx + 5, cy + 2, c);
                FeintUi.round(g, cx + 1, cy - 4, 3, 4, 1, c);
                FeintUi.round(g, cx - 3, cy, 3, 4, 1, c);
            }
            case PINNED -> FeintUi.sparkle(g, cx, cy, 4, c);
            case THEMES -> {
                FeintUi.ring(g, cx, cy, 4, c, false);
                FeintUi.yinYang(g, cx, cy, 4, 0, c, 0);
            }
        }
    }

    /** Preview disc for a theme: a yin-yang for the monochrome sets, the accent colour otherwise. */
    private static void themeSwatch(GuiGraphics g, FeintTheme theme, int cx, int cy, int r, double angle) {
        switch (theme) {
            case YIN_YANG -> FeintUi.yinYangBadge(g, cx, cy, r, angle);
            case ALL_BLACK -> {
                FeintUi.round(g, cx - r - 1, cy - r - 1, r * 2 + 2, r * 2 + 2, r + 1, 0xFF3A3A3A);
                FeintUi.round(g, cx - r, cy - r, r * 2, r * 2, r, 0xFF000000);
            }
            default -> {
                FeintUi.round(g, cx - r - 1, cy - r - 1, r * 2 + 2, r * 2 + 2, r + 1, FeintUi.lerpColor(theme.accent, 0xFF000000, 0.5));
                FeintUi.round(g, cx - r, cy - r, r * 2, r * 2, r, theme.accent);
            }
        }
    }

    // ================================================================== module grid

    private List<ClientSettings.Module> filtered() {
        String needle = query.strip().toLowerCase(Locale.ROOT);
        return ClientSettings.modules().stream()
            .filter(module -> !needle.isEmpty() || inPage(module, page))
            .filter(module -> needle.isEmpty() || module.name().toLowerCase(Locale.ROOT).contains(needle)
                || module.description().toLowerCase(Locale.ROOT).contains(needle))
            .toList();
    }

    private int maxFirstRow() {
        return Math.max(0, (itemCount + cols - 1) / cols - visibleRows);
    }

    private void populateModules() {
        List<ClientSettings.Module> modules = filtered();
        itemCount = modules.size();
        firstRow = Math.clamp(firstRow, 0, maxFirstRow());
        int start = firstRow * cols;
        int end = Math.min(itemCount, start + visibleRows * cols);
        for (int i = start; i < end; i++) {
            int slot = i - start;
            addCard(modules.get(i), mainX + (slot % cols) * (colW + GAP), gridTop + (slot / cols) * (CARD_H + GAP));
        }
    }

    private void addCard(ClientSettings.Module module, int x, int y) {
        boolean available = ClientSettings.available(module);
        var card = new FeintButton(x, y, colW, CARD_H, Component.literal(module.name()), button -> {
            capturing = null;
            current = current == module ? null : module;
            refresh();
        }) {
            @Override
            protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                boolean selected = current == module;
                boolean hot = isHoveredOrFocused();
                int cx = getX();
                int cy = getY();
                int w = getWidth();
                int border = selected ? FeintUi.SELECTED_EDGE : hot ? FeintUi.lerpColor(FeintUi.OUTLINE, FeintUi.MUTED, 0.25) : FeintUi.OUTLINE;
                int fill = selected ? FeintUi.SELECTED : hot ? FeintUi.HOVER : FeintUi.SURFACE;
                FeintUi.surface(g, cx, cy, w, CARD_H, 6, border, fill);
                FeintUi.label(g, font, module.name(), cx + 11, cy + 8, w - 52, available ? FeintUi.TEXT : FeintUi.MUTED);
                FeintUi.label(g, font, module.description(), cx + 11, cy + 21, w - 22, available ? FeintUi.MUTED : FeintUi.FAINT);
                if (!available) {
                    String soon = "Soon";
                    int sw = FeintUi.width(font, soon);
                    FeintUi.label(g, font, soon, cx + w - 11 - sw, cy + 8, sw, FeintUi.FAINT);
                }
            }
        };
        card.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Right-click for settings")));
        dynamic.add(addRenderableWidget(card));
        cards.put(card, module);
        if (available) dynamic.add(addRenderableWidget(switchButton(x + colW - 32, y + 7, module)));
    }

    /** A 22×11 switch bound to a module. */
    private FeintButton switchButton(int x, int y, ClientSettings.Module module) {
        return new FeintButton(x, y, 22, 11, Component.literal(module.name() + " toggle"), button -> toggleModule(module)) {
            @Override
            protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                drawSwitch(g, getX(), getY(), ClientSettings.enabled(module.id()), isHoveredOrFocused());
            }
        };
    }

    static void drawSwitch(GuiGraphics g, int x, int y, boolean on, boolean hot) {
        if (on) {
            FeintUi.round(g, x, y, 22, 11, 5, hot ? FeintUi.lerpColor(FeintUi.ACCENT, 0xFFFFFFFF, 0.2) : FeintUi.ACCENT);
            FeintUi.round(g, x + 13, y + 2, 7, 7, 3, FeintUi.ON_ACCENT);
        } else {
            FeintUi.surface(g, x, y, 22, 11, 5, hot ? FeintUi.MUTED : FeintUi.lerpColor(FeintUi.OUTLINE, FeintUi.MUTED, 0.35),
                FeintUi.lerpColor(FeintUi.SURFACE, FeintUi.OUTLINE, 0.6));
            FeintUi.round(g, x + 2, y + 2, 7, 7, 3, hot ? FeintUi.TEXT : FeintUi.MUTED);
        }
    }

    private void toggleModule(ClientSettings.Module module) {
        ClientSettings.toggle(module);
        if (ClientSettings.enabled("notifications")) {
            status = module.name() + (ClientSettings.enabled(module.id()) ? " enabled" : " disabled");
            statusAt = System.nanoTime();
        }
    }

    // ================================================================== themes page

    private void populateThemes() {
        FeintTheme[] themes = FeintTheme.values();
        itemCount = themes.length;
        firstRow = Math.clamp(firstRow, 0, maxFirstRow());
        int start = firstRow * cols;
        int end = Math.min(itemCount, start + visibleRows * cols);
        for (int i = start; i < end; i++) {
            int slot = i - start;
            FeintTheme theme = themes[i];
            int x = mainX + (slot % cols) * (colW + GAP);
            int y = gridTop + (slot / cols) * (CARD_H + GAP);
            dynamic.add(addRenderableWidget(new FeintButton(x, y, colW, CARD_H, Component.literal(theme.label()), button -> {
                ClientSettings.setTheme(theme);
                status = theme.label() + " theme applied";
                statusAt = System.nanoTime();
            }) {
                @Override
                protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                    boolean active = ClientSettings.theme() == theme;
                    boolean hot = isHoveredOrFocused();
                    int cx = getX();
                    int cy = getY();
                    int w = getWidth();
                    FeintUi.surface(g, cx, cy, w, CARD_H, 6, active ? FeintUi.SELECTED_EDGE : FeintUi.OUTLINE,
                        active ? FeintUi.SELECTED : hot ? FeintUi.HOVER : FeintUi.SURFACE);
                    themeSwatch(g, theme, cx + 19, cy + CARD_H / 2, 8, active ? FeintUi.seconds() * 0.8 : 0);
                    FeintUi.label(g, font, theme.label(), cx + 36, cy + 8, w - 64, FeintUi.TEXT);
                    FeintUi.label(g, font, theme.description(), cx + 36, cy + 21, w - 46, FeintUi.MUTED);
                    // radio
                    int rx = cx + w - 18;
                    int ry = cy + 12;
                    FeintUi.surface(g, rx - 5, ry - 5, 11, 11, 5, active ? FeintUi.ACCENT : FeintUi.MUTED, FeintUi.SURFACE);
                    if (active) FeintUi.round(g, rx - 2, ry - 2, 5, 5, 2, FeintUi.ACCENT);
                }
            }));
        }
    }

    // ================================================================== inspector

    private int inspectorX() {
        return left + panelW - inspectorW;
    }

    private void populateInspector() {
        ClientSettings.Module module = current;
        int x = inspectorX() + 12;
        int w = inspectorW - 24;
        boolean available = ClientSettings.available(module);

        dynamic.add(addRenderableWidget(new FeintButton(inspectorX() + inspectorW - 22, top + 10, 12, 12,
            Component.literal("Close"), button -> {
                current = null;
                capturing = null;
                refresh();
            }) {
            @Override
            protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                int c = isHoveredOrFocused() ? FeintUi.TEXT : FeintUi.MUTED;
                FeintUi.cross(g, getX() + 6, getY() + 6, 3, c);
            }
        }));

        // Enabled row
        int y = top + 62;
        dynamic.add(addRenderableWidget(new FeintButton(x, y, w, 22, Component.literal("Enabled"), button -> {
            if (available) toggleModule(module);
        }) {
            @Override
            protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                boolean hot = available && isHoveredOrFocused();
                FeintUi.surface(g, getX(), getY(), getWidth(), getHeight(), 6, FeintUi.OUTLINE, hot ? FeintUi.HOVER : FeintUi.SURFACE);
                FeintUi.label(g, font, "Enabled", getX() + 9, getY() + 7, getWidth() - 50, FeintUi.TEXT);
                if (available) {
                    drawSwitch(g, getX() + getWidth() - 31, getY() + 6, ClientSettings.enabled(module.id()), hot);
                } else {
                    String soon = "Coming soon";
                    int sw = FeintUi.width(font, soon);
                    FeintUi.label(g, font, soon, getX() + getWidth() - 9 - sw, getY() + 7, sw, FeintUi.FAINT);
                }
            }
        }));

        // Settings group
        y += 46;
        int groupX = x + 1;
        int groupW = w - 2;
        int keyW = Math.min(66, groupW / 2);
        dynamic.add(addRenderableWidget(new FeintButton(groupX + groupW - keyW - 7, y + 4, keyW, 13,
            Component.literal("Keybind"), button -> {
                if (available) capturing = capturing == module ? null : module;
            }) {
            @Override
            protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                boolean listening = capturing == module;
                boolean hot = available && isHoveredOrFocused();
                FeintUi.surface(g, getX(), getY(), getWidth(), getHeight(), 4,
                    listening ? FeintUi.ACCENT : hot ? FeintUi.SELECTED_EDGE : FeintUi.OUTLINE,
                    hot || listening ? FeintUi.HOVER : FeintUi.PANEL);
                String label = listening ? "Press key" : keyName(ClientSettings.key(module));
                FeintUi.centered(g, font, label, getX() + getWidth() / 2, getY() + 3, getWidth() - 6,
                    !available ? FeintUi.FAINT : listening ? FeintUi.ACCENT : FeintUi.TEXT);
            }
        }));
        dynamic.add(addRenderableWidget(new FeintButton(groupX + groupW - 31, y + ROW_H + 5, 22, 11,
            Component.literal("Pinned"), button -> {
                ClientSettings.toggleFavorite(module);
                if (page == Page.PINNED) refresh();
            }) {
            @Override
            protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                drawSwitch(g, getX(), getY(), ClientSettings.favorite(module), isHoveredOrFocused());
            }
        }));

        // Reset
        int resetY = y + ROW_H * 2 + 12;
        if (VisualOptions.configurable(module.id())) {
            dynamic.add(addRenderableWidget(new FeintButton(x, resetY, w, 18, Component.literal("Options"),
                button -> minecraft.setScreen(new VisualOptions(this, module)))));
            return;
        }
        if (module.id().equals(AuraSettings.MODULE)) {
            dynamic.add(addRenderableWidget(new FeintButton(x, resetY, w, 18, Component.literal("Aura pieces"),
                button -> minecraft.setScreen(new FeintAuraScreen(this)))));
            return;
        }
        dynamic.add(addRenderableWidget(new FeintButton(x, resetY, w, 18, Component.literal("Reset to defaults"), button -> {
            ClientSettings.reset(module);
            capturing = null;
            status = module.name() + " reset";
            statusAt = System.nanoTime();
            refresh();
        }) {
            @Override
            protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                boolean hot = isHoveredOrFocused();
                FeintUi.surface(g, getX(), getY(), getWidth(), getHeight(), 5, hot ? FeintUi.SELECTED_EDGE : FeintUi.OUTLINE,
                    hot ? FeintUi.HOVER : FeintUi.PANEL);
                FeintUi.centered(g, font, "Reset to defaults", getX() + getWidth() / 2, getY() + 5, getWidth() - 10,
                    hot ? FeintUi.TEXT : FeintUi.MUTED);
            }
        }));
    }

    /** Word-wraps to at most maxLines; leftover words are appended to the last line so it ellipsises. */
    private List<String> wrap(String text, int maxWidth, int maxLines) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (lines.size() < maxLines - 1 && !line.isEmpty() && FeintUi.width(font, candidate) > maxWidth) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }

    private static String keyName(int key) {
        if (key < 0) return "None";
        return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
    }

    private void renderInspector(GuiGraphics g) {
        if (inspectorW <= 0 || current == null) return;
        ClientSettings.Module module = current;
        int ix = inspectorX();
        int x = ix + 12;
        int w = inspectorW - 24;
        // panel: slightly lifted surface on the right, square on its left edge
        FeintUi.round(g, ix, top + 1, inspectorW - 1, panelH - 2, 11, FeintUi.PANEL);
        g.fill(ix, top + 1, ix + 12, top + panelH - 1, FeintUi.PANEL);
        FeintUi.vline(g, ix, top + 1, top + panelH - 1, FeintUi.OUTLINE);

        FeintUi.scaledLabel(g, font, module.name(), x, top + 13, 1.2f, w - 16, FeintUi.TEXT);
        List<String> lines = wrap(module.description(), w, 2);
        for (int i = 0; i < lines.size(); i++) {
            FeintUi.label(g, font, lines.get(i), x, top + 28 + i * 11, w, FeintUi.MUTED);
        }
        FeintUi.hline(g, ix + 1, ix + inspectorW - 1, top + 52, FeintUi.OUTLINE);

        int y = top + 94;
        FeintUi.label(g, font, "SETTINGS", x + 2, y, w, FeintUi.FAINT);
        y += 14;
        FeintUi.surface(g, x, y, w, ROW_H * 2 + 2, 6, FeintUi.OUTLINE, FeintUi.SURFACE);
        String[] rows = {"Keybind", "Pinned"};
        for (int i = 0; i < rows.length; i++) {
            int ry = y + 1 + i * ROW_H;
            if (i > 0) FeintUi.hline(g, x + 8, x + w - 8, ry, FeintUi.OUTLINE);
            FeintUi.label(g, font, rows[i], x + 9, ry + 6, w / 2 - 6, FeintUi.lerpColor(FeintUi.MUTED, FeintUi.TEXT, 0.75));
        }
        int keyHintY = y + ROW_H * 2 + 34;
        if (capturing == module && keyHintY + 9 < top + panelH - 6) {
            FeintUi.paragraph(g, font, "Esc cancels · Backspace clears", x, keyHintY, w, 2, FeintUi.FAINT);
        }
    }

    // ================================================================== input

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (capturing != null) {
            int key = event.key();
            if (key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) {
                ClientSettings.setKey(capturing, -1);
            } else if (key != InputConstants.KEY_ESCAPE) {
                ClientSettings.setKey(capturing, key);
                status = capturing.name() + " bound to " + keyName(key);
                statusAt = System.nanoTime();
            }
            capturing = null;
            return true;
        }
        if (event.key() == InputConstants.KEY_ESCAPE && current != null) {
            current = null;
            refresh();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            for (var entry : cards.entrySet()) {
                if (!entry.getKey().isMouseOver(event.x(), event.y())) continue;
                capturing = null;
                var module = entry.getValue();
                if (module.id().equals(AuraSettings.MODULE)) {
                    minecraft.setScreen(new FeintAuraScreen(this));
                } else {
                    current = module;
                    refresh();
                }
                return true;
            }
        }
        // switches and inspector controls sit on top of cards, so test later widgets first
        for (int i = dynamic.size() - 1; i >= 0; i--) {
            AbstractWidget widget = dynamic.get(i);
            if (widget.isMouseOver(event.x(), event.y()) && widget.mouseClicked(event, doubleClick)) {
                if (dynamic.contains(widget)) setFocused(widget);
                return true;
            }
        }
        capturing = null;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical != 0 && x >= mainX && x < mainX + mainW + 8 && y >= gridTop && y <= gridBottom) {
            int next = Math.clamp(firstRow + (vertical < 0 ? 1 : -1), 0, maxFirstRow());
            if (next != firstRow) {
                firstRow = next;
                refresh();
            }
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    // ================================================================== frame

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (minecraft.level == null) {
            FeintUi.veils(graphics, width, height, FeintUi.seconds());
            graphics.fill(0, 0, width, height, 0x80000000);
        } else {
            graphics.fill(0, 0, width, height, 0xB0000000);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // shell + sidebar
        FeintUi.surface(graphics, left, top, panelW, panelH, 12, FeintUi.OUTLINE, 0xF6000000 | (FeintUi.BLACK & 0xFFFFFF));
        FeintUi.round(graphics, left + 1, top + 1, sidebarW, panelH - 2, 11, FeintUi.PANEL);
        graphics.fill(left + sidebarW - 11, top + 1, left + sidebarW, top + panelH - 1, FeintUi.PANEL);
        FeintUi.vline(graphics, left + sidebarW, top + 1, top + panelH - 1, FeintUi.OUTLINE);
        renderSidebar(graphics);
        renderHeader(graphics);
        renderInspector(graphics);
        renderGridChrome(graphics);
        super.render(graphics, mouseX, mouseY, delta);
    }

    private void renderSidebar(GuiGraphics g) {
        int x = left + 14;
        FeintUi.emblem(g, x - 1, top + 13, 18);
        FeintUi.label(g, font, "F E I N T", x + 24, top + 18, sidebarW - 44, FeintUi.TEXT);
        if (showClock) {
            long s = FeintClient.sessionSeconds();
            String clock = s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format("%02d:%02d", s / 60, s % 60);
            FeintUi.label(g, font, "Session " + clock, x, top + panelH - 17, sidebarW - 24, FeintUi.FAINT);
        }
    }

    private void renderHeader(GuiGraphics g) {
        boolean searching = !query.isBlank() && page != Page.THEMES;
        String title = searching ? "Search" : page.label;
        FeintUi.scaledLabel(g, font, title, mainX, top + 15, 1.5f, mainW, FeintUi.TEXT);
        int titleW = FeintUi.width(font, title) * 3 / 2;
        FeintUi.label(g, font, Integer.toString(itemCount), mainX + titleW + 7, top + 19, 30, FeintUi.FAINT);

        // the description line doubles as a short-lived status line
        boolean fresh = !status.isEmpty() && (System.nanoTime() - statusAt) < 2_500_000_000L;
        String line = fresh ? status : searching ? "Results from every category." : page.blurb;
        FeintUi.label(g, font, line, mainX, top + 34, mainW, fresh ? FeintUi.TEXT : FeintUi.MUTED);

        if (searchShown()) {
            int sx = searchBoxX();
            int sw = mainX + mainW - sx;
            boolean focused = search.isFocused();
            FeintUi.surface(g, sx, top + 11, sw, 20, 6, focused ? FeintUi.SELECTED_EDGE : FeintUi.OUTLINE, FeintUi.SURFACE);
            int c = focused ? FeintUi.TEXT : FeintUi.FAINT;
            FeintUi.ring(g, sx + 11, top + 20, 3, c, false);
            FeintUi.round(g, sx + 13, top + 23, 2, 2, 1, c);
        }
        int dividerRight = inspectorW > 0 ? inspectorX() : left + panelW - 1;
        FeintUi.hline(g, left + sidebarW + 1, dividerRight, top + 52, FeintUi.OUTLINE);
    }

    private void renderGridChrome(GuiGraphics g) {
        if (itemCount == 0) {
            String message = page == Page.PINNED && query.isBlank()
                ? "Open a module and switch on Pinned to keep it here." : "Nothing matches that search.";
            FeintUi.centered(g, font, message, mainX + mainW / 2, gridTop + 24, mainW - 10, FeintUi.MUTED);
        }
        int max = maxFirstRow();
        if (max > 0) {
            int trackH = gridBottom - gridTop;
            int rows = (itemCount + cols - 1) / cols;
            int thumbH = Math.max(14, trackH * visibleRows / rows);
            int thumbY = gridTop + (trackH - thumbH) * firstRow / max;
            FeintUi.round(g, mainX + mainW + 5, thumbY, 2, thumbH, 1, FeintUi.OUTLINE);
        }
    }
    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
