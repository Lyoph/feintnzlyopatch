package dev.feintclient.core.client.util;

import net.minecraft.client.Minecraft;
import dev.feintclient.core.client.FeintCoreClient;
import dev.feintclient.core.client.modules.client.HudModule;

public final class VisualRange {
	private VisualRange() {
	}
	public static double of(double setting) {
		var modules = FeintCoreClient.modules();
		HudModule hud = modules == null ? null : modules.get(HudModule.class);
		if (hud == null || !hud.visualReach.get()) {
			return setting;
		}
		int chunks = Minecraft.getInstance().options.getEffectiveRenderDistance();
		return Math.max(setting, chunks * 16.0 + 8);
	}
}
