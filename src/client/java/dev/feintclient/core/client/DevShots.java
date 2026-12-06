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
		if (only.equals("library")) {
			library(mc);
			return;
		}
		if (only.equals("worlds")) {
			worlds(mc);
			return;
		}
		if (only.equals("logo")) {
			logo(mc);
			return;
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

	/**
	 * -Dfeint.shots.only=logo: the title screen with the "Feint logo" theme at a few angles as it turns, then the "Yin
	 * yang" theme, then puts the theme back the way it was.
	 */
	private void logo(Minecraft mc) {
		if (tick == 60) {
			logoThemeBefore = dev.feintclient.core.client.modules.client.MenuModule.theme();
			dev.feintclient.core.client.modules.client.MenuModule.setTheme("Feint logo");
		} else if (tick == 160 || tick == 178 || tick == 196 || tick == 214) {
			grab(mc, "logo-" + (tick - 160) / 18);
		} else if (tick == 230) {
			dev.feintclient.core.client.modules.client.MenuModule.setTheme("Yin yang");
		} else if (tick == 330 || tick == 345) {
			grab(mc, "yinyang-" + (tick - 330) / 15);
		} else if (tick == 360) {
			if (logoThemeBefore != null) {
				dev.feintclient.core.client.modules.client.MenuModule.setTheme(logoThemeBefore);
			}
		} else if (tick == 370) {
			mc.stop();
		}
	}

	private String logoThemeBefore;

	/** -Dfeint.shots.only=worlds: the title screen with each world background, then the menu style list open. */
	private void worlds(Minecraft mc) {
		String[] styles = {"Overworld", "Nether", "The End"};
		for (int i = 0; i < styles.length; i++) {
			int at = 60 + i * 140;
			if (tick == at) {
				dev.feintclient.core.client.modules.client.MenuModule.setTheme(styles[i]);
			} else if (tick == at + 100) {
				grab(mc, "world-" + styles[i].toLowerCase().replace(' ', '-'));
			}
		}
		int after = 60 + styles.length * 140;
		if (tick == after && mc.screen instanceof dev.feintclient.core.client.gui.GlassTitleScreen title) {
			title.showcase("styles");
		} else if (tick == after + 20) {
			grab(mc, "world-styles-open");
		} else if (tick == after + 30) {
			mc.stop();
		}
	}

	/** -Dfeint.shots.only=library: browse, publish, open, vote, comment on and load a config in the online library. */
	private void library(Minecraft mc) {
		java.util.function.BiConsumer<String, String> act = (action, arg) -> {
			if (mc.screen instanceof dev.feintclient.core.client.gui.GlassScreen glass) {
				glass.showcase(action, arg);
			}
		};
		switch (tick) {
			case 100 -> FeintCoreClient.openGlassMenu(null, null);
			case 130 -> act.accept("library", "");
			case 190 -> {
				act.accept("librarystate", "");
				grab(mc, "library");
			}
			case 200 -> act.accept("publish", "E2E test config|Published from the dev client to check the library.");
			case 210 -> act.accept("publishsend", "");
			case 270 -> {
				act.accept("librarystate", "");
				grab(mc, "library-published");
			}
			case 280 -> act.accept("library", "");
			case 285 -> act.accept("librarysort", "new");
			case 340 -> {
				act.accept("librarystate", "");
				grab(mc, "library-list");
			}
			case 350 -> act.accept("libraryopen", System.getProperty("feint.shots.code", ""));
			case 400 -> act.accept("libraryvote", "");
			case 430 -> act.accept("librarycomment", "Works from the client.");
			case 490 -> {
				act.accept("librarystate", "");
				grab(mc, "library-open");
			}
			case 500 -> act.accept("libraryload", "");
			case 560 -> {
				act.accept("librarystate", "");
				grab(mc, "library-loaded");
			}
			case 580 -> mc.stop();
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
