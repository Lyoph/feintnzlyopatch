package dev.feintclient.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.UnsupportedGraphicsWarningScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.worldselection.ConfirmExperimentalFeaturesScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditGameRulesScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.gui.screens.worldselection.ExperimentsScreen;
import net.minecraft.client.gui.screens.worldselection.OptimizeWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;

public final class FeintNavigationTheme {
    private FeintNavigationTheme() {}

    public static boolean includes(Screen screen) {
        return FeintTransitions.includes(screen) || screen instanceof SelectWorldScreen || screen instanceof CreateWorldScreen
            || screen instanceof EditWorldScreen || screen instanceof OptimizeWorldScreen
            || screen instanceof EditGameRulesScreen || screen instanceof ExperimentsScreen
            || screen instanceof ConfirmExperimentalFeaturesScreen || screen instanceof BackupConfirmScreen
            || screen instanceof JoinMultiplayerScreen || screen instanceof ManageServerScreen
            || screen instanceof DirectJoinServerScreen || screen instanceof SafetyScreen
            || screen instanceof ConnectScreen || screen instanceof DisconnectedScreen
            || screen instanceof OptionsScreen || screen instanceof OptionsSubScreen
            || screen instanceof LanguageSelectScreen || screen instanceof UnsupportedGraphicsWarningScreen
            || screen instanceof PackSelectionScreen || screen instanceof ConfirmScreen;
    }

    public static boolean active() {
        return includes(Minecraft.getInstance().screen);
    }

    /** Feint-styled tooltips also cover the Feint-owned screens, which draw their own widgets. */
    public static boolean tooltips() {
        Screen screen = Minecraft.getInstance().screen;
        return active() || screen instanceof FeintModulesScreen || screen instanceof FeintTitleScreen;
    }

    public static void backdrop(Screen screen, GuiGraphics graphics) {
        if (FeintTransitions.includes(screen)) {
            FeintTransitions.backdrop(screen, graphics);
            return;
        }
        FeintUi.backdrop(graphics, screen.width, screen.height);
        if (screen.width >= 220) {
            FeintUi.emblem(graphics, 10, 5, 18, 210);
            if (!(screen instanceof CreateWorldScreen)) {
                FeintUi.label(graphics, Minecraft.getInstance().font, "FEINT", 32, 10, 40, FeintUi.MUTED);
            }
        }
    }

    public static Component label(Component original) {
        return active() ? FeintUi.text(original) : original;
    }

    public static void control(GuiGraphics graphics, int x, int y, int width, int height,
                               boolean enabled, boolean highlighted) {
        int border = !enabled ? FeintUi.lerpColor(FeintUi.OUTLINE, FeintUi.PANEL, 0.5)
            : highlighted ? FeintUi.SELECTED_EDGE : FeintUi.OUTLINE;
        int fill = !enabled ? FeintUi.PANEL : highlighted ? FeintUi.SELECTED : FeintUi.SURFACE;
        FeintUi.surface(graphics, x, y, width, height, 5, border, fill);
    }

    public static void tab(GuiGraphics graphics, AbstractWidget tab, boolean selected) {
        int x = tab.getX();
        int y = tab.getY();
        int width = tab.getWidth();
        int height = tab.getHeight();
        if (selected || tab.isHoveredOrFocused()) {
            FeintUi.round(graphics, x + 2, y + 2, width - 4, height - 4, 5,
                selected ? FeintUi.SELECTED : FeintUi.SURFACE);
        }
        var font = Minecraft.getInstance().font;
        FeintUi.centered(graphics, font, tab.getMessage().getString(), x + width / 2,
            y + (height - font.lineHeight) / 2, width - 10, selected ? FeintUi.TEXT : FeintUi.MUTED);
        if (selected || tab.isFocused()) {
            FeintUi.round(graphics, x + width / 4, y + height - 2, width / 2, 1, 0, FeintUi.ACCENT);
        }
    }

    public static void listPanel(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, FeintUi.BLACK);
        FeintUi.hline(graphics, x, x + width, y - 1, FeintUi.OUTLINE);
        FeintUi.hline(graphics, x, x + width, y + height, FeintUi.OUTLINE);
    }

    public static void listCard(GuiGraphics graphics, int x, int y, int width, int height, boolean selected) {
        if (selected) FeintUi.surface(graphics, x, y + 1, width, height - 2, 5, FeintUi.SELECTED_EDGE, FeintUi.SELECTED);
        else FeintUi.round(graphics, x, y + 1, width, height - 2, 5, FeintUi.SURFACE);
    }

    public static void sliderHandle(GuiGraphics graphics, int x, int y, int width, int height, boolean highlight) {
        FeintUi.round(graphics, x + 1, y + height - 5, width - 2, 3, 1,
            highlight ? FeintUi.TEXT : FeintUi.MUTED);
    }

    public static void tooltip(GuiGraphics graphics, int x, int y, int width, int height) {
        FeintUi.surface(graphics, x - 5, y - 4, width + 10, height + 8, 4, FeintUi.OUTLINE, FeintUi.PANEL);
    }
}
