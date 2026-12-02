package dev.feintclient.core.client.modules.client;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

import java.io.InputStream;
import java.net.URL;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;

/**
 * Stops the translation-key probe. A server can open a sign editor (or put an item in an anvil) whose text holds translation
 * or keybind names from mods, such as {@code key.feintclient.menu}. The client turns them into their translated text and
 * sends it back when the sign is closed or the item renamed, so the server learns which mods are installed. While that text
 * is being read ({@link #enter()} .. {@link #exit()}, with Privacy on), only names that vanilla Minecraft knows are
 * translated; any other name stays as itself, which is exactly what a vanilla client sends.
 */
public final class ServerTextGuard {
	private static final String VANILLA_LANG = "assets/minecraft/lang/en_us.json";
	private static int depth;
	private static Set<String> vanillaKeys;
	private static VanillaOnly wrapper;

	private ServerTextGuard() {
	}

	public static void enter() {
		depth++;
	}

	public static void exit() {
		depth = Math.max(0, depth - 1);
	}

	/** Called every tick, so an exception thrown while the guard was on can never leave it on. */
	public static void reset() {
		depth = 0;
	}

	public static boolean active() {
		return depth > 0 && Privacy.filtersPayloads();
	}

	/** Whether vanilla Minecraft has this translation key (vanilla keybind names are translation keys too). */
	public static boolean vanilla(String key) {
		return vanillaKeys().contains(key);
	}

	/** {@code real}, limited to vanilla's keys. The same object is returned until the game's language changes. */
	public static Language language(Language real) {
		VanillaOnly w = wrapper;
		if (w == null || w.real != real) {
			w = new VanillaOnly(real);
			wrapper = w;
		}
		return w;
	}

	private static synchronized Set<String> vanillaKeys() {
		if (vanillaKeys == null) {
			Set<String> keys = new HashSet<>();
			try (InputStream in = vanillaLangFile()) {
				if (in != null) {
					Language.loadFromJson(in, (key, value) -> keys.add(key));
				}
			} catch (Exception ignored) {
				// with no list, nothing is translated in server text: safe, if plainer
			}
			vanillaKeys = keys;
		}
		return vanillaKeys;
	}

	/** Vanilla's English file from the Minecraft jar itself, not a copy that another mod may ship at the same path. */
	private static InputStream vanillaLangFile() throws Exception {
		ClassLoader loader = Language.class.getClassLoader();
		URL home = Language.class.getProtectionDomain().getCodeSource() == null ? null
				: Language.class.getProtectionDomain().getCodeSource().getLocation();
		URL first = null;
		for (Enumeration<URL> found = loader.getResources(VANILLA_LANG); found.hasMoreElements(); ) {
			URL url = found.nextElement();
			if (first == null) {
				first = url;
			}
			if (home != null && url.toString().contains(home.getPath())) {
				return url.openStream();
			}
		}
		return first == null ? Language.class.getResourceAsStream("/" + VANILLA_LANG) : first.openStream();
	}

	private static final class VanillaOnly extends Language {
		private final Language real;

		VanillaOnly(Language real) {
			this.real = real;
		}

		@Override
		public String getOrDefault(String key, String fallback) {
			return vanilla(key) ? real.getOrDefault(key, fallback) : fallback;
		}

		@Override
		public boolean has(String key) {
			return vanilla(key) && real.has(key);
		}

		@Override
		public boolean isDefaultRightToLeft() {
			return real.isDefaultRightToLeft();
		}

		@Override
		public FormattedCharSequence getVisualOrder(FormattedText text) {
			return real.getVisualOrder(text);
		}
	}
}
