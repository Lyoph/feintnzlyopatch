package dev.feintclient.core.client.render;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;

public interface HudSource {
	void render(GuiGraphics g, DeltaTracker delta, Projection projection);
}
