package dev.feintclient.core.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/**
 * Development only (-Dfeint.shots=true): walks the main screens and saves a screenshot of each into
 * run/screenshots/shot-*.png, then quits. Used to check the menus without clicking through them by hand.
 */
final class DevShots {
	private int tick;
	private boolean started;
	private int shot;

	private DevShots() {
	}

	static void start() {
		ClientTickEvents.END_CLIENT_TICK.register(new DevShots()::tick);
	}

	private void tick(Minecraft mc) {
		if (!started) {
			if (mc.getOverlay() != null || mc.screen == null) {
				return;
			}
			started = true;
		}
		tick++;
		String only = System.getProperty("feint.shots.only", "");
		// Frame rate on each screen (menus are capped at 60 FPS, so anything lower is lag).
		if (tick == 100 || tick == 118 || tick == 210 || tick == 228 || tick == 300 || tick == 318) {
			System.out.println("[feint] perf " + (mc.screen == null ? "-" : mc.screen.getClass().getSimpleName()) + " fps=" + mc.getFps()
					+ " window=" + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
		}
		switch (tick) {
			case 120 -> grab(mc, "title");
			case 124 -> {
				if (mc.screen instanceof dev.feintclient.core.client.gui.GlassTitleScreen title) {
					title.showcase("drag:0.64,0.5,0.8,0.3");
				}
			}
			case 125 -> {
				if (mc.screen instanceof dev.feintclient.core.client.gui.GlassTitleScreen title) {
					title.showcase("drop");
				}
			}
			case 140 -> grab(mc, "title-thrown");
			case 160 -> FeintCoreClient.openMenu(mc.screen);
			case 230 -> grab(mc, "menu");
			case 250 -> {
				var m = FeintCoreClient.modules().byName(System.getProperty("feint.shots.module", "Kill Aura"));
				FeintCoreClient.openGlassMenu(null, m);
			}
			case 320 -> grab(mc, "settings");
			case 340 -> mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(
					new net.minecraft.client.gui.screens.TitleScreen(), mc.options));
			case 400 -> grab(mc, "options");
			case 420 -> {
				if (!only.equals("noreload")) {
					mc.reloadResourcePacks();
				}
			}
			case 422, 424, 427, 431, 436, 445 -> grab(mc, "loading");
			case 640 -> grab(mc, "after");
			case 650 -> mc.setScreen(new dev.feintclient.core.client.gui.GlassCreditsScreen(mc.screen));
			case 730 -> grab(mc, "credits");
			case 740 -> mc.stop();
			default -> {
			}
		}
	}

	private void grab(Minecraft mc, String what) {
		String name = "shot-" + (++shot) + "-" + what + ".png";
		Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), 1,
				message -> System.out.println("[feint] saved " + name + " on " + (mc.screen == null ? "-" : mc.screen.getClass().getSimpleName())));
	}
}
