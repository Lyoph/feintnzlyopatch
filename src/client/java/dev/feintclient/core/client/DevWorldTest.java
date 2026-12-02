package dev.feintclient.core.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;

import java.util.ArrayList;
import java.util.List;

final class DevWorldTest {
	private static final int PLAY_TICKS = 400;
	private int stage;
	private int waited;
	private boolean listening;
	private final List<String> errors = new ArrayList<>();
	private DevWorldTest() {
	}

	private static boolean wanted(Module module) {
		String only = System.getProperty("feint.worldTest.modules", "").trim();
		if (only.equalsIgnoreCase("keep")) {
			return false;
		}
		if (only.isEmpty()) {
			return module.category() == Category.RENDER || module.category() == Category.COSMETICS;
		}
		if (only.equalsIgnoreCase("ALL")) {
			// every module, except the ones that end the session or take the camera/inputs away from the test
			for (String name : System.getProperty("feint.worldTest.skip", "").split(",")) {
				if (module.name().equalsIgnoreCase(name.trim())) {
					return false;
				}
			}
			return true;
		}
		for (String name : only.split(",")) {
			if (module.name().equalsIgnoreCase(name.trim())) {
				return true;
			}
		}
		return false;
	}
	private static final boolean WALK = Boolean.getBoolean("feint.worldTest.walk");
	private static void grab(Minecraft mc, String name) {
		net.minecraft.client.Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), 1,
				message -> System.out.println("[feint] world test: saved " + name));
	}

	static void start() {
		ClientTickEvents.END_CLIENT_TICK.register(new DevWorldTest()::tick);
	}
	private void tick(Minecraft mc) {
		mc.options.pauseOnLostFocus = false;
		switch (stage) {
			case 0 -> {
				if (!listening) {
					listening = true;
					FeintCoreClient.modules().addErrorListener((module, error) -> errors.add(module.name() + ": " + error));
				}
				if (mc.getOverlay() != null || mc.screen == null || ++waited < 40) {
					return;
				}
				mc.options.onboardAccessibility = false;
				CreateWorldScreen.testWorld(mc, () -> { });
				stage = 1;
			}
			case 1 -> {
				if (mc.screen instanceof CreateWorldScreen screen) {
					for (var child : screen.children()) {
						if (child instanceof AbstractButton button && button.getMessage().getString().toLowerCase().contains("create")) {
							button.onPress(null);
							stage = 2;
							waited = 0;
							return;
						}
					}
				}
			}
			case 2 -> {
				if (mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen confirm) {
					for (var child : confirm.children()) {
						if (child instanceof AbstractButton button) {
							String label = button.getMessage().getString().toLowerCase();
							if (!label.contains("back") && !label.contains("cancel") && !label.equals("no")) {
								button.onPress(null);
								return;
							}
						}
					}
					return;
				}
				if (mc.level != null && mc.player != null && ++waited > 80) {
					for (Module module : FeintCoreClient.modules().all()) {
						if (wanted(module) && !module.isEnabled()) {
							try {
								module.setEnabled(true);
							} catch (RuntimeException e) {
								errors.add(module.name() + " (enabling): " + e);
							}
						}
					}
					System.out.println("[feint] world test: in the world, render and cosmetic modules on");
					stage = 3;
					waited = 0;
				}
			}
			case 3 -> {
				++waited;
				if (waited == 60 && !System.getProperty("feint.worldTest.time", "").isEmpty()) {
					mc.player.connection.sendCommand("time set " + System.getProperty("feint.worldTest.time"));
				}
				if (waited == 50 && !System.getProperty("feint.worldTest.parts", "").isEmpty()) {
					List<String> parts = List.of(System.getProperty("feint.worldTest.parts").toLowerCase().split(","));
					for (Module module : FeintCoreClient.modules().all()) {
						if (module.name().equals("Realistic World")) {
							for (var setting : module.allSettings()) {
								if (setting instanceof dev.feintclient.core.setting.BoolSetting toggle
										&& java.util.Set.of("water", "wet ground", "foliage", "grass", "lighting").contains(toggle.name().toLowerCase())) {
									toggle.set(parts.contains(toggle.name().toLowerCase()));
								}
							}
						}
					}
				}
				if (waited == 60) {
					for (String name : System.getProperty("feint.worldTest.off", "").split(",")) {
						for (Module module : FeintCoreClient.modules().all()) {
							if (!name.isBlank() && module.name().equalsIgnoreCase(name.trim()) && module.isEnabled()) {
								module.setEnabled(false);
							}
						}
					}
				}
				mc.options.pauseOnLostFocus = false;
				// -PworldScene=showcase: third person from the front (cosmetics), then the glass menu over the world.
				boolean showcase = "showcase".equals(System.getProperty("feint.worldTest.scene", ""));
				if (mc.screen != null && !(showcase && waited > 130)) {
					mc.setScreen(null);
				}
				if (showcase && waited == 70) {
					mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
					mc.getTutorial().stop();
					mc.getToastManager().clear();
					// Clears the "Set the time" line. Looked up by name: the chat accessor differs between versions.
					try {
						Object chat = mc.gui.getClass().getMethod("getChat").invoke(mc.gui);
						chat.getClass().getMethod("clearMessages", boolean.class).invoke(chat, false);
					} catch (ReflectiveOperationException ignored) {
						// not on this version; the screenshot keeps the chat line
					}
				}
				if (showcase && waited == 100) {
					mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
				}
				if (showcase && waited == 128) {
					mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
				}
				if (showcase && waited == 132) {
					FeintCoreClient.openMenu(null);
				}
				if (showcase && waited == 190) {
					grab(mc, "world-menu.png");
				}
				if (waited == 100) {
					mc.player.setXRot(Float.parseFloat(System.getProperty("feint.worldTest.pitch", "15")));
					mc.player.setYRot(0);
					if (WALK) {
						mc.player.connection.sendCommand("summon minecraft:pig ~4 ~ ~30 {NoAI:1b}");
					}
				}
				// -PworldScene=chams: third person (your own chams), a Fake Player 6 blocks ahead, then a stone wall dropped
				// between you and it, with a screenshot of each. Shows whether chams are drawn through walls.
				boolean chamsScene = "chams".equals(System.getProperty("feint.worldTest.scene", ""));
				if (chamsScene && waited == 100) {
					mc.player.connection.sendCommand("tp @s ~ ~ ~-6 0 10");
					mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
				}
				if (waited == 120 || waited == 121) {
					grab(mc, "world-test-" + waited + ".png");
				}
				if (chamsScene && waited == 125) {
					mc.player.connection.sendCommand("fill ~-4 ~ ~3 ~4 ~5 ~3 minecraft:stone");
				}
				if (chamsScene && waited == 150) {
					grab(mc, "world-chams-wall.png");
					mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
				}
				if (chamsScene && waited == 170) {
					// first person: your own body is not drawn, so anything left on the wall would be the Fake Player behind it
					grab(mc, "world-chams-wall-fp.png");
				}
				if (WALK && waited == 125) {
					mc.options.bobView().set(true);
					mc.options.keyUp.setDown(true);
				}
				if (WALK && waited >= 140 && waited < 148) {
					grab(mc, "world-walk-" + waited + ".png");
				}
				if (WALK && waited == 150) {
					mc.options.keyUp.setDown(false);
				}
				if (waited >= PLAY_TICKS) {
					System.out.println("[feint] world test: " + (errors.isEmpty() ? "no module errors" : errors.size() + " module errors: " + errors));
					Runtime.getRuntime().halt(errors.isEmpty() ? 0 : 1);
				}
			}
			default -> {
			}
		}
	}
}
