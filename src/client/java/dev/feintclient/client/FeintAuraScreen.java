package dev.feintclient.client;

import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class FeintAuraScreen extends Screen {
    private static final int CARD_HEIGHT = 27;
    private static final int ROW = 32;
    private static final int GAP = 7;
    private final Screen parent;
    private int firstRow;
    private int columns;
    private int rows;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;

    FeintAuraScreen(Screen parent) {
        super(Component.literal("Player Aura"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(515, width - 16);
        panelHeight = Math.min(330, height - 16);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        columns = panelWidth >= 348 ? 2 : 1;
        rows = Math.max(1, (panelHeight - 78) / ROW);
        firstRow = Math.min(firstRow, maxFirstRow());
        int x = left + 12;
        int available = panelWidth - 24;
        int controlWidth = (available - 2 * GAP) / 3;
        int y = top + 31;
        var module = ClientSettings.module(AuraSettings.MODULE);
        action(x, y, controlWidth, "Toggle Player Aura", () -> ClientSettings.enabled(module.id()) ? "Aura on" : "Aura off",
            () -> ClientSettings.toggle(module));
        action(x + controlWidth + GAP, y, controlWidth, "Aura size",
            () -> "Size " + Math.round(AuraSettings.scale() * 100) + "%", AuraSettings::cycleScale);
        action(x + 2 * (controlWidth + GAP), y, controlWidth, "Aura speed",
            () -> "Speed " + Math.round(AuraSettings.speed() * 100) + "%", AuraSettings::cycleSpeed);

        int cardWidth = (available - (columns - 1) * GAP) / columns;
        int start = firstRow * columns;
        int end = Math.min(AuraSettings.PIECES.size(), start + rows * columns);
        for (int i = start; i < end; i++) {
            int slot = i - start;
            addPiece(AuraSettings.PIECES.get(i), x + slot % columns * (cardWidth + GAP),
                top + 55 + slot / columns * ROW, cardWidth);
        }

        int footer = top + panelHeight - 22;
        action(x, footer, 47, "Back", () -> "Back", this::onClose);
        action(x + 56, footer, 47, "Reset Player Aura", () -> "Reset", () -> {
            ClientSettings.reset(module);
            rebuildWidgets();
        });
        if (maxFirstRow() > 0) {
            var up = action(left + panelWidth - 70, footer, 25, "Scroll up", () -> "↑", () -> scroll(-1));
            var down = action(left + panelWidth - 40, footer, 25, "Scroll down", () -> "↓", () -> scroll(1));
            up.active = firstRow > 0;
            down.active = firstRow < maxFirstRow();
        }
    }

    private void addPiece(AuraSettings.Piece piece, int x, int y, int width) {
        int styleWidth = piece.styles.isEmpty() ? 0 : Math.min(90, width / 2);
        int toggleWidth = styleWidth == 0 ? width : width - styleWidth - 2;
        var toggle = new FeintButton(x, y, toggleWidth, CARD_HEIGHT, Component.literal(piece.label),
            button -> AuraSettings.toggle(piece)) {
            @Override
            protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                boolean hot = isHoveredOrFocused();
                FeintUi.surface(g, x, y, toggleWidth, CARD_HEIGHT, 5, hot ? FeintUi.SELECTED_EDGE : FeintUi.OUTLINE,
                    hot ? FeintUi.HOVER : FeintUi.SURFACE);
                FeintUi.label(g, font, piece.label, x + 8, y + 9, toggleWidth - 40, FeintUi.TEXT);
                FeintModulesScreen.drawSwitch(g, x + toggleWidth - 29, y + 8, AuraSettings.enabled(piece), hot);
            }
        };
        toggle.setTooltip(Tooltip.create(Component.literal("Toggle " + piece.label)));
        addRenderableWidget(toggle);

        if (styleWidth > 0) {
            var style = action(x + toggleWidth + 2, y + 4, styleWidth, piece.label + " style",
                () -> piece.styles.get(AuraSettings.style(piece)), () -> AuraSettings.cycleStyle(piece));
            style.setTooltip(Tooltip.create(Component.literal("Click to cycle " + piece.label.toLowerCase(java.util.Locale.ROOT) + " styles")));
        }
    }

    private FeintButton action(int x, int y, int width, String name, Supplier<String> label, Runnable run) {
        return addRenderableWidget(new FeintButton(x, y, width, 19, Component.literal(name), button -> run.run()) {
            @Override
            protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
                boolean hot = active && isHoveredOrFocused();
                FeintUi.surface(g, x, y, width, 19, 5, hot ? FeintUi.SELECTED_EDGE : FeintUi.OUTLINE,
                    hot ? FeintUi.HOVER : FeintUi.PANEL);
                FeintUi.centered(g, font, label.get(), x + width / 2, y + 5, width - 8,
                    active ? FeintUi.TEXT : FeintUi.FAINT);
            }
        });
    }

    private int maxFirstRow() {
        return Math.max(0, (AuraSettings.PIECES.size() + columns - 1) / columns - rows);
    }

    private void scroll(int change) {
        int next = Math.clamp(firstRow + change, 0, maxFirstRow());
        if (next == firstRow) return;
        firstRow = next;
        rebuildWidgets();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical != 0 && x >= left && x < left + panelWidth && y >= top + 52 && y < top + panelHeight) {
            scroll(vertical < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        FeintUi.backdrop(graphics, width, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        FeintUi.surface(graphics, left, top, panelWidth, panelHeight, 11, FeintUi.OUTLINE, FeintUi.PANEL);
        FeintUi.emblem(graphics, left + 11, top + 6, 18);
        FeintUi.label(graphics, font, "Player Aura", left + 36, top + 11, panelWidth - 48, FeintUi.TEXT);
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
