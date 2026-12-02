package dev.feintclient.core.client.cosmetic;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;

import dev.feintclient.core.client.hud.Notifications;
import dev.feintclient.core.client.render.Projection;

public interface PetsAccess {
	boolean say(String title, String detail, Notifications.Kind kind);
	void renderBubble(GuiGraphics g, DeltaTracker delta, Projection projection);
}
