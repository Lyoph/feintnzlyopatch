package dev.feintclient.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import net.fabricmc.loader.api.FabricLoader;

/** Stores client-side choices. None of these settings modify server packets. */
public final class ClientSettings {
	public enum Category {
		CLIENT("Client"), HUD("HUD"), COSMETICS("Cosmetics"), VISUALS("Visuals"), PRIVACY("Privacy");

		private final String label;

		Category(String label) {
			this.label = label;
		}

		public String label() {
			return label;
		}
	}

	public record Module(String id, String name, String description, Category category, boolean defaultEnabled) {
	}

	/*
	 * Feint's own modules. They are listed in the glass menu next to the rest of the module engine
	 * (dev.feintclient.client.FeintModules); the ones the engine already does better were retired:
	 * the old HUD pieces (HUD, watermark, coordinates, keystrokes, effects list, notifications), the old click GUI and
	 * title animation, and the toggles that had no implementation (stretched res, world lyrics, zoom, freelook, kill FX,
	 * config profiles, pets, emotes, motion blur, mask server). The engine's HUD, Zoom, Freelook, Music lyrics, Death
	 * Effects, config profiles, Pets, Emotes, Motion Blur and Streamer Mode replace them.
	 */
	private static final List<Module> MODULES = List.of(
			new Module("korblox", "Headless Korblox", "Hide your head and replace a leg with a tapered bone spike.", Category.COSMETICS, false),
			new Module("self_visuals", "Self Visuals", "Tint your character and orbit it with comet particles.", Category.COSMETICS, false),
			new Module("skin_changer", "Skin Changer", "Wear a local PNG or copy an online player’s skin on this client.", Category.COSMETICS, false),
			new Module("appearance", "Copy Appearance", "Preview an online player’s skin, cape and name locally.", Category.COSMETICS, false),
			new Module("name_changer", "Name Changer", "Use a local display alias in the menu and player list.", Category.PRIVACY, false),
			new Module("chams", "Tint Chams", "Tint visible player models with an animated gradient.", Category.VISUALS, false),
			new Module("hide_armour", "Hide Armour", "Hide worn player armour on this client.", Category.VISUALS, false),
			new Module("custom_crosshair", "Split Crosshair", "Use a split reticle with a dot in the center.", Category.HUD, false),
			new Module("capes", "Sigil Cape", "Show the Feint sigil cape on your character in third person.", Category.COSMETICS, true),
			// Kept so its saved choices load; the engine's Player Aura (a superset of the same pieces) is the one listed.
			new Module(AuraSettings.MODULE, "Classic Aura", "Combine wearable cosmetics in third person.", Category.COSMETICS, false),
			new Module("jump_fx", "Jump FX", "Add a brief silver ring when you jump or land.", Category.COSMETICS, false),
			new Module("trails", "Spark Trail", "Leave a trail of sparks behind you as you walk.", Category.COSMETICS, false),
			new Module("block_overlay", "Block Overlay", "Tint the normal outline of the block you are looking at.", Category.VISUALS, false),
			new Module("custom_sky", "Custom Sky", "Tint the Overworld sky and its sunrise and sunset colors.", Category.VISUALS, true),
			new Module("ambience", "Cool Fog", "Give outdoor fog a cooler tone.", Category.VISUALS, false),
			new Module("aurora", "Aurora Tint", "Add a shifting teal glow to the night sky.", Category.VISUALS, false),
			new Module("particles", "Ash Particles", "Show floating ash and motes around your player.", Category.VISUALS, true)
	);

	/** Listed in the glass menu. Classic Aura stays off the list: Player Aura replaces it. */
	public static boolean available(Module module) {
		return !module.id().equals(AuraSettings.MODULE);
	}

	private static final Set<String> favorites = new HashSet<>();
	private static final Map<String, Boolean> enabled = new LinkedHashMap<>();
	private static final Map<String, Integer> keys = new LinkedHashMap<>();
	private static FeintTheme theme = FeintTheme.DEFAULT;
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("feint-client.properties");

	private ClientSettings() {
	}

	public static void load() {
		enabled.clear();
		favorites.clear();
		keys.clear();
		AuraSettings.reset();
		VisualOptions.values.clear();
		theme = FeintTheme.DEFAULT;
		for (Module module : MODULES) {
			enabled.put(module.id(), module.defaultEnabled());
		}
		Properties properties = new Properties();
		if (Files.isRegularFile(FILE)) {
			try (InputStream input = Files.newInputStream(FILE)) {
				properties.load(input);
			} catch (IOException ignored) {
				theme.apply();
				return;
			}
			AuraSettings.load(properties);
			VisualOptions.load(properties);
			theme = FeintTheme.byId(properties.getProperty("theme", FeintTheme.DEFAULT.id()));
			for (Module module : MODULES) {
				if (Boolean.parseBoolean(properties.getProperty("favorite." + module.id()))) favorites.add(module.id());
				try {
					String key = properties.getProperty("key." + module.id());
					if (key != null) keys.put(module.id(), Integer.parseInt(key));
				} catch (NumberFormatException ignored) {
					// a hand-edited key falls back to unbound
				}
				String value = properties.getProperty(module.id());
				if (value != null) {
					enabled.put(module.id(), Boolean.parseBoolean(value));
				}
			}
		}
		// Player Aura in the module engine draws the same pieces; two copies would overlap.
		enabled.put(AuraSettings.MODULE, false);
		theme.apply();
	}

	public static FeintTheme theme() {
		return theme;
	}

	public static void setTheme(FeintTheme next) {
		theme = next;
		next.apply();
		save();
	}

	/** GLFW key code bound to a module, or -1 when unbound. */
	public static int key(Module module) {
		return keys.getOrDefault(module.id(), -1);
	}

	public static void setKey(Module module, int key) {
		if (key < 0) keys.remove(module.id());
		else keys.put(module.id(), key);
		save();
	}

	public static Map<String, Integer> keys() {
		return keys;
	}

	/** Restores a module's default state and clears its keybind and pin. */
	public static void reset(Module module) {
		enabled.put(module.id(), module.defaultEnabled());
		keys.remove(module.id());
		VisualOptions.values.remove(module.id());
		favorites.remove(module.id());
		if (module.id().equals(AuraSettings.MODULE)) AuraSettings.reset();
		save();
	}

	public static List<Module> modules() {
		return MODULES;
	}

	public static Module module(String id) {
		for (Module module : MODULES) {
			if (module.id().equals(id)) return module;
		}
		throw new IllegalArgumentException("Unknown module " + id);
	}

	public static boolean favorite(Module module) {
		return favorites.contains(module.id());
	}

	public static void toggleFavorite(Module module) {
		if (!favorites.remove(module.id())) favorites.add(module.id());
		save();
	}

	public static boolean enabled(String id) {
		return enabled.getOrDefault(id, false);
	}

	public static void toggle(Module module) {
		enabled.put(module.id(), !enabled(module.id()));
		save();
	}

	/** Sets a module's state from the glass menu (the Feint module engine owns the toggle; this keeps the file in step). */
	public static void setEnabled(String id, boolean on) {
		if (enabled.getOrDefault(id, false) == on) return;
		enabled.put(id, on);
		save();
	}

	private static boolean loaded;

	/** Loads once; later calls are no-ops so the engine and the Feint entrypoint can both ask for it. */
	public static void ensureLoaded() {
		if (!loaded) {
			loaded = true;
			load();
		}
	}

	public static void save() {
		Properties properties = new Properties();
		enabled.forEach((id, value) -> properties.setProperty(id, Boolean.toString(value)));
		favorites.forEach(id -> properties.setProperty("favorite." + id, "true"));
		keys.forEach((id, key) -> properties.setProperty("key." + id, Integer.toString(key)));
		properties.setProperty("theme", theme.id());
		AuraSettings.save(properties);
		VisualOptions.values.forEach((k,v) -> properties.setProperty("visual." + k, v));
		try {
			Files.createDirectories(FILE.getParent());
			try (OutputStream output = Files.newOutputStream(FILE)) {
				properties.store(output, "Feint Client local settings");
			}
		} catch (IOException ignored) {
			// A failure to persist preferences must not prevent Minecraft from loading.
		}
	}
}
