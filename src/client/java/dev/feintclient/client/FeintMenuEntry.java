package dev.feintclient.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Centred title-screen entry. On hover the label brightens and a hairline grows out from under it. */
final class FeintMenuEntry extends Button {
    private final boolean primary;
    private double hover;
    private long lastFrame;

    FeintMenuEntry(int x, int y, int width, int height, boolean primary, Component label, OnPress press) {
        super(x, y, width, height, label, press, DEFAULT_NARRATION);
        this.primary = primary;
    }

    @Override
    protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        double dt = lastFrame == 0 ? 0 : Math.min(0.1, (now - lastFrame) / 1_000_000_000.0);
        lastFrame = now;
        boolean lit = active && isHoveredOrFocused();
        hover += ((lit ? 1 : 0) - hover) * Math.min(1, dt * (ClientSettings.enabled("gui_animation") ? 14 : 1000));

        var font = Minecraft.getInstance().font;
        String label = getMessage().getString();
        int cx = getX() + getWidth() / 2;
        int textY = getY() + (getHeight() - font.lineHeight) / 2 + 1;
        int rest = !active ? FeintUi.FAINT
            : primary ? FeintUi.lerpColor(FeintUi.MUTED, FeintUi.TEXT, 0.75) : FeintUi.MUTED;
        FeintUi.centered(g, font, label, cx, textY, getWidth() - 8, FeintUi.lerpColor(rest, FeintUi.TEXT, hover));

        if (hover > 0.02) {
            double e = hover * hover * (3 - 2 * hover);
            int half = (int) (Math.min(FeintUi.width(font, label), getWidth() - 8) / 2 * e);
            FeintUi.hline(g, cx - half, cx + half, textY + font.lineHeight + 1, ((int) (200 * e) << 24) | FeintUi.accentRgb());
        }
    }
}
