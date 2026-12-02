package dev.feintclient.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

class FeintButton extends Button {
    private final boolean selected;

    FeintButton(int x, int y, int width, int height, Component label, OnPress press) {
        this(x, y, width, height, label, false, press);
    }

    FeintButton(int x, int y, int width, int height, Component label, boolean selected, OnPress press) {
        super(x, y, width, height, label, press, DEFAULT_NARRATION);
        this.selected = selected;
    }

    @Override
    protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean highlight = active && isHoveredOrFocused();
        String label = getMessage().getString();
        var font = Minecraft.getInstance().font;
        int labelWidth = Math.min(w - 8, FeintUi.width(font, label));
        int color = !active ? 0xFF737373 : highlight || selected ? FeintUi.TEXT : FeintUi.MUTED;
        FeintUi.centered(graphics, font, label, x + w / 2, y + (h - font.lineHeight) / 2,
            labelWidth, color);
        if (active && (highlight || selected)) {
            int underline = Math.max(6, labelWidth / 2);
            graphics.fill(x + (w - underline) / 2, y + h - 2, x + (w + underline) / 2, y + h - 1,
                highlight ? FeintUi.ACCENT : 0xFF838383);
        }
    }
}
