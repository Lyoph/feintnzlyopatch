package dev.feintclient.client;

import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.module.ModuleManager;
import dev.feintclient.core.setting.ModeSetting;
import dev.feintclient.core.setting.TextSetting;

import java.util.List;

/**
 * Lists Feint's own modules (block avatar, skin changer, sigil cape, sky tints and the rest) in the module engine, so
 * they appear in the glass menu with the others, take keybinds, show in the module list and save in configs. The engine
 * owns the toggle; each change is written through to {@link ClientSettings} and {@link VisualOptions}, which the Feint
 * renderers and mixins read.
 */
public final class FeintModules {
	private FeintModules() {
	}

	public static void register(ModuleManager modules) {
		ClientSettings.ensureLoaded();
		for (ClientSettings.Module module : ClientSettings.modules()) {
			if (ClientSettings.available(module)) {
				modules.register(new Adapter(module));
			}
		}
	}

	private static Category engineCategory(ClientSettings.Category category) {
		return switch (category) {
			case COSMETICS -> Category.COSMETICS;
			case VISUALS -> Category.RENDER;
			case HUD -> Category.HUD;
			case CLIENT, PRIVACY -> Category.CLIENT;
		};
	}

	static final class Adapter extends Module {
		private final ClientSettings.Module module;

		Adapter(ClientSettings.Module module) {
			super(module.name(), engineCategory(module.category()), module.description());
			this.module = module;
			String id = module.id();
			List<String> presets = VisualOptions.presets(id);
			if (presets != null) {
				ModeSetting preset = add(new ModeSetting("Preset", presets, VisualOptions.get(id)));
				preset.addListener(() -> VisualOptions.set(id, preset.get()));
			}
			String field = VisualOptions.field(id);
			if (field != null) {
				TextSetting text = add(new TextSetting(field, VisualOptions.get(id), 80, field));
				text.addListener(() -> VisualOptions.set(id, text.get().trim()));
				if (id.equals("skin_changer")) {
					text.describe("A PNG file name from config/feint-skins, or an online player's name.");
				}
			}
			int key = ClientSettings.key(module);
			if (key >= 0) {
				keybind().set(key);
			}
			// start from the state saved by earlier Feint versions; a saved engine config then takes over
			super.setEnabled(ClientSettings.enabled(id));
		}

		@Override
		public void setEnabled(boolean on) {
			super.setEnabled(on);
			ClientSettings.setEnabled(module.id(), isEnabled());
		}
	}
}
