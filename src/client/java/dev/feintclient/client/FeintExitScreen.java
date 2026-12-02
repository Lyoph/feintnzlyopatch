package dev.feintclient.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

final class FeintExitScreen extends Screen {
    private final long requestedAt = Util.getMillis();
    private long presentedAt = -1;

    FeintExitScreen() {
        super(Component.literal("Closing Feint Client"));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        FeintUi.backdrop(graphics, width, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        int middle = height / 2;
        FeintUi.emblem(graphics, (width - 54) / 2, middle - 70, 54);
        FeintUi.centered(graphics, font, getTitle().getString(), width / 2, middle, width - 24, FeintUi.TEXT);
        FeintTransitions.pulse(graphics, width, middle + 20);
        if (presentedAt < 0) presentedAt = Util.getMillis();
    }

    @Override
    public void tick() {
        long now = Util.getMillis();
        if ((presentedAt >= 0 && now - presentedAt >= 280) || now - requestedAt >= 900) minecraft.stop();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
