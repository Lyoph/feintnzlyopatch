package dev.feintclient.core.client.gui;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import dev.feintclient.core.client.FeintCoreClient;
import dev.feintclient.core.client.modules.client.MenuModule;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.module.ModuleManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The menu layout: which tab every module is listed under, whatever tab it was made for. {@link #LAYOUT} is the one place
 * to change it. The HvH tab can be hidden with Menu → "Show HvH tab"; hiding it only hides the tab, it never turns
 * modules off. Modules missing from the layout keep the tab they were made for and are logged at startup.
 */
public final class HvhTab {
	private static final Logger LOGGER = LoggerFactory.getLogger("feint");

	public static final Map<String, Category> LAYOUT = new LinkedHashMap<>();

	static {
		put(Category.COMBAT, "Aim Assist", "Attribute Swap", "Auto Block", "Auto Clicker", "Auto Weapon", "Bow Aimbot",
				"Criticals", "Fake Lag", "Kill Aura", "Reach", "Shield Breaker", "Trigger Bot", "Triggerbot", "Velocity");
		put(Category.HVH, "Anchor Aura", "Auto Trap", "Auto Web", "Cover Planner", "Crystal Aura", "Hole Filler", "Macro",
				"Pearl Trap", "Surround", "Target Strafe", "TP Aura", "Trap Early Warning");
		put(Category.MOVEMENT, "Blink", "Boat Fly", "Elytra Autopilot", "Elytra Boost", "Entity Speed", "Fast Fall",
				"Fast Ladder", "Fly", "Glide", "Ground Strafe", "High Jump", "Jesus", "Keep Sprint", "Long Jump", "No Fall",
				"No Slow", "Noclip", "Parkour", "Reverse Step", "Safe Walk", "Speed", "Spider", "Step", "Timer");
		put(Category.RENDER, "Ambience", "Better Tooltips", "Block ESP", "Block Highlight", "Chams", "Chat Animations",
				"Chunk Finder", "Clean View", "Damage Numbers", "ESP", "Freecam", "Freelook", "Fullbright", "Item ESP",
				"Logout Spots", "Map", "Motion Blur", "Music", "Nametags", "No Block Rotation", "Ore ESP", "OreSim",
				"Smooth Hotbar", "Spawner Notifier", "Spoof", "Stash Finder", "Storage ESP", "Sus Chunk Finder", "Target ESP",
				"Totem Pops", "Tracers", "Trajectories", "Waypoints", "Xray", "Zoom");
		put(Category.COSMETICS, "Air Effects", "Aurora", "Block Effects", "Break Animation", "Cape", "Contrails",
				"Crystal Chams", "Custom Animations", "Custom Models", "Damage Effects", "Death Effects", "Emotes",
				"Explosion Effects", "Footsteps", "Glint Color", "Hand Chams", "Hand Tweaks", "Hit Particles",
				"Hit Sounds", "Item Physics", "Jump Circles", "Knives", "Pets", "Pickup Streaks", "Place Animation",
				"Place Preview", "Player Aura", "Projectile Trails", "Realistic World", "Skybox", "Spinbot", "Storm Effects",
				"Teleport Effects", "Trails", "Walk Style");
		put(Category.HUD, "Crosshair", "Hit Markers", "Vitals");
		put(Category.WORLD, "Air Place", "Auto Farm", "Auto Tunnel", "Baritone", "Bed Breaker", "Flatten",
				"No Block Interact", "Nuker", "Scaffold", "Speed Mine", "Tower", "Vein Miner");
		put(Category.PLAYER, "Anti AFK", "Auto Armor", "Auto Eat", "Auto Fish", "Auto Gapple", "Auto Leave", "Auto Mend",
				"Auto Reconnect", "Auto Relog", "Auto Respawn", "Auto Tool", "Auto Totem", "Auto Walk", "Chest Stealer",
				"Coord Snapper", "Death Recovery", "Donut Region", "Durability Alert", "Fake Player", "Inventory Manager",
				"Inventory Tweaks", "Key Pearl", "Middle Click Friend", "Notifier", "Pearl Follow", "Player Detection", "Refill",
				"Staff Display", "Stash Disconnect");
		put(Category.CLIENT, "All Legit", "Custom Discord Status", "Glass", "HUD", "Menu", "Privacy", "Streamer Mode",
				"Streamproof");
	}

	private static void put(Category category, String... names) {
		for (String name : names) {
			LAYOUT.put(name, category);
		}
	}

	private HvhTab() {
	}

	/** Puts every module in its tab. Called once, after all modules are registered. */
	public static void apply(ModuleManager modules) {
		for (Module m : modules.all()) {
			Category target = LAYOUT.get(m.name());
			if (target != null) {
				m.moveTo(target);
			} else if (m.category() != Category.HUD) {
				LOGGER.info("[feint] unlisted module: {} ({})", m.name(), m.category().displayName());
			}
		}
		// The Legit edition leaves the cheat modules out, so most of the layout is expectedly unregistered there.
		if (!dev.feintclient.core.Edition.LEGIT) {
			for (String name : missing(modules)) {
				LOGGER.info("[feint] layout module not registered: {}", name);
			}
		}
	}

	/** Names in the layout that no registered module has (for the dev check). */
	public static List<String> missing(ModuleManager modules) {
		return LAYOUT.keySet().stream().filter(n -> modules.byName(n) == null && !n.equals("Triggerbot")
				&& !n.equals("Trigger Bot")).toList();
	}

	public static boolean shown() {
		var modules = FeintCoreClient.modules();
		MenuModule menu = modules == null ? null : modules.get(MenuModule.class);
		return menu == null || menu.showHvhTab();
	}

	/** Whether the menus list this module (false only for HvH modules while the HvH tab is hidden). */
	public static boolean listed(Module m) {
		return m.category() != Category.HVH || shown();
	}
}
