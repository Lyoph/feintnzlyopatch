package dev.feintclient.core.client.modules.client;

import dev.feintclient.core.client.FeintCoreClient;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;

public final class Streamproof extends Module {
	public static final String HELP = "Hides Feint from OBS, Discord and other recording software. They capture plain Minecraft "
			+ "while you still see your visuals, HUD and menus, which are drawn in an overlay that screen capture skips. Works "
			+ "windowed and fullscreen, but not with Exclusive Fullscreen (Video Settings). May reduce performance on some computers.";
	public Streamproof() {
		super("Streamproof", Category.CLIENT, HELP);
	}

	@Override
	public boolean listedInCategory() {
		return false;
	}
	public static boolean on() {
		var modules = FeintCoreClient.modules();
		Streamproof m = modules == null ? null : modules.get(Streamproof.class);
		return m != null && m.isEnabled();
	}
	public static void turnOff() {
		var modules = FeintCoreClient.modules();
		Streamproof m = modules == null ? null : modules.get(Streamproof.class);
		if (m != null) {
			m.setEnabled(false);
		}
	}
}
