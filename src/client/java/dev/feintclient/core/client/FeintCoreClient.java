package dev.feintclient.core.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.feintclient.core.FeintCore;
import dev.feintclient.core.client.gui.GlassScreen;
import dev.feintclient.core.client.gui.SuggestionReminder;
import dev.feintclient.core.client.hud.HudOverlay;
import dev.feintclient.core.client.hud.Notifications;
import dev.feintclient.core.client.hud.TargetInfo;
import dev.feintclient.core.client.input.KeybindPoller;
import dev.feintclient.core.client.modules.client.*;
// <cheats>
import dev.feintclient.core.client.modules.combat.*;
import dev.feintclient.core.client.modules.cosmetic.Spinbot;
import dev.feintclient.core.client.modules.movement.*;
import dev.feintclient.core.client.modules.world.*;
// </cheats>
import dev.feintclient.core.client.modules.player.*;
import dev.feintclient.core.client.modules.render.*;
import dev.feintclient.core.client.render.ChamsLayer;
import dev.feintclient.core.client.render.GlassRenderer;
import dev.feintclient.core.client.render.Projection;
import dev.feintclient.core.client.render.Ui;
import dev.feintclient.core.client.render.WorldEsp;
import dev.feintclient.core.client.render.streamproof.StreamproofRenderer;
import dev.feintclient.core.command.CommandManager;
import dev.feintclient.core.config.ConfigManager;
import dev.feintclient.core.event.EventBus;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.ModuleManager;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.social.FriendManager;

public final class FeintCoreClient implements ClientModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger(FeintCore.NAME);
	private static ModuleManager modules;
	private static dev.feintclient.core.module.Module customAnimations;
	private static GlassRenderer glass;
	private static HudOverlay hud;
	private static Notifications notifications;
	private static ConfigManager config;
	private static Ui ui;
	private static MenuModule menuModule;
	private static SuggestionReminder suggestions;
	private static KeyMapping menuKey;

	public static boolean isMenuKey(net.minecraft.client.input.KeyEvent event) {
		return menuKey != null && menuKey.matches(event);
	}

	public static ConfigManager config() {
		return config;
	}

	public static Notifications notifications() {
		return notifications;
	}

	public static boolean openMenu(Screen returnScreen) {
		if (modules == null || config == null || ui == null || menuModule == null || suggestions == null) {
			return false;
		}
		if (menuModule.modernGui()) {
			Minecraft.getInstance().setScreen(new dev.feintclient.core.client.gui.ModernScreen(modules, ui, returnScreen));
			return true;
		}
		Minecraft.getInstance().setScreen(new GlassScreen(modules, config, ui, menuModule::scale,
				returnScreen, suggestions.menuOpened()));
		return true;
	}

	public static void openGlassMenu(Screen returnScreen, dev.feintclient.core.module.Module module) {
		if (modules == null || config == null || ui == null || menuModule == null || suggestions == null) {
			return;
		}
		GlassScreen screen = new GlassScreen(modules, config, ui, menuModule::scale, returnScreen, false);
		Minecraft.getInstance().setScreen(screen);
		if (module != null) {
			screen.showSettings(module);
		}
	}

	public static void openPopup(Screen returnScreen, String kind) {
		if (modules == null || config == null || ui == null || menuModule == null || suggestions == null) {
			return;
		}
		GlassScreen screen = new GlassScreen(modules, config, ui, menuModule::scale, returnScreen, false);
		Minecraft.getInstance().setScreen(screen);
		screen.popupOnly(kind);
	}
	public static void openHudEditor(Screen returnScreen) {
		openGlassMenu(returnScreen, null);
		if (Minecraft.getInstance().screen instanceof GlassScreen screen) {
			screen.editHud();
		}
	}
	private static dev.feintclient.core.client.render.Fx effects;

	public static String oreSimVerify() {
		// <cheats>
		if (true) {
			return modules.get(dev.feintclient.core.client.modules.render.OreSim.class).verify();
		}
		// </cheats>
		return "OreSim is not in this edition";
	}

	public static java.util.List<String> cosmeticNames() {
		java.util.List<String> out = new java.util.ArrayList<>();
		for (dev.feintclient.core.module.Module m : modules.all()) {
			if (m.category() == dev.feintclient.core.module.Category.COSMETICS) {
				out.add(m.name());
			}
		}
		return out;
	}
	public static java.util.List<String> showcaseStyles(String name) {
		dev.feintclient.core.module.Module m = modules.byName(name);
		var s = m == null ? null : m.setting("Style");
		return s instanceof dev.feintclient.core.setting.ModeSetting mode ? mode.options() : java.util.List.of();
	}
	public static String showcaseStreamproof(String dumpFile) {
		if (dumpFile != null && !dumpFile.isEmpty()) {
			StreamproofRenderer.dumpNextFrame(dumpFile);
		}
		return StreamproofRenderer.state();
	}
	public static void showcasePour(int x, int y, int z) {
		dev.feintclient.core.client.render.water.DropletWater.pretendPour(x, y, z);
	}

	public static void showcaseBreak() {
		dev.feintclient.core.client.render.water.DropletWater.pretendBreak();
	}

	private static dev.feintclient.core.module.Module showcaseModule(String name) {
		dev.feintclient.core.module.Module m = modules.byName(name);
		return m != null ? m : dev.feintclient.core.client.modules.render.RealisticWorld.feature(name);
	}

	public static boolean showcaseEnable(String name, boolean on) {
		dev.feintclient.core.module.Module m = modules.byName(name);
		if (m == null) {
			return dev.feintclient.core.client.modules.render.RealisticWorld.setFeature(name, on);
		}
		m.setEnabled(on);
		return true;
	}
	private static String versionLabel;
	public static String versionLabel() {
		if (versionLabel == null) {
			versionLabel = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("feintcore")
					.map(c -> "Feint Client v" + c.getMetadata().getVersion().getFriendlyString().replaceFirst("^(\\d+\\.\\d+)\\.0$", "$1")).orElse("Feint Client");
		}
		return versionLabel;
	}
	public static String showcaseServerKey() {
		return dev.feintclient.core.client.util.ServerKey.current();
	}
	public static void showcaseKnife(String action) {
		dev.feintclient.core.client.modules.cosmetic.Knives.showcase(action);
	}
	public static void showcaseOpenMap() {
		dev.feintclient.core.client.modules.render.WorldMap.open();
	}
	public static void showcaseReloadMap() {
		dev.feintclient.core.client.map.MapStore.get().leave();
	}
	public static boolean showcaseEnabled(String name) {
		dev.feintclient.core.module.Module m = showcaseModule(name);
		return m != null && m.isEnabled();
	}
	public static boolean showcaseSet(String module, String setting, String value) {
		dev.feintclient.core.module.Module m = showcaseModule(module);
		var s = m == null ? null : m.setting(setting);
		return s != null && s.trySet(value);
	}

	public static String showcaseSettingValue(String module, String setting) {
		dev.feintclient.core.module.Module m = showcaseModule(module);
		var s = m == null ? null : m.setting(setting);
		return s == null ? null : String.valueOf(s.get());
	}
	public static boolean showcaseSettings(String name) {
		dev.feintclient.core.module.Module m = modules.byName(name);
		if (m == null && dev.feintclient.core.client.modules.render.RealisticWorld.feature(name) != null) {
			m = modules.byName("Realistic World");
		}
		var open = net.minecraft.client.Minecraft.getInstance().screen;
		if (m != null && open instanceof GlassScreen screen) {
			screen.showSettings(m);
			return true;
		}
		return false;
	}
	public static boolean showcaseMenu(String action, String arg) {
		if (net.minecraft.client.Minecraft.getInstance().screen instanceof GlassScreen screen) {
			screen.showcase(action, arg);
			return true;
		}
		return false;
	}
	public static boolean showcaseBind(String name, Integer key) {
		dev.feintclient.core.module.Module m = modules.byName(name);
		if (m != null) {
			m.keybind().set(key);
		}
		return m != null;
	}
	public static boolean showcaseZoom(Integer notches) {
		for (int i = 0; i < Math.abs(notches); i++) {
			dev.feintclient.core.client.modules.render.Zoom.scroll(Math.signum(notches));
		}
		return true;
	}
	public static boolean showcasePress(String module, String setting) {
		dev.feintclient.core.module.Module m = modules.byName(module);
		if (m != null && m.setting(setting) instanceof dev.feintclient.core.setting.ActionSetting action) {
			action.press();
			return true;
		}
		return false;
	}
	public static String showcaseHitSound() {
		var hs = modules.get(dev.feintclient.core.client.modules.render.HitSounds.class);
		var pcm = hs == null ? null : hs.customSound();
		return "custom=" + (pcm == null ? "none" : String.format(java.util.Locale.ROOT, "%.2fs@%d", pcm.seconds(), pcm.rate()))
				+ " error=" + (hs == null ? null : hs.customError()) + " output=" + dev.feintclient.core.client.audio.SoundOut.status();
	}
	public static boolean showcaseCapeEditor() {
		var mc = net.minecraft.client.Minecraft.getInstance();
		mc.setScreen(new dev.feintclient.core.client.gui.CapeEditorScreen(null, modules.get(dev.feintclient.core.client.modules.cosmetic.Cape.class)));
		return true;
	}
	public static java.util.List<String> showcaseCategory(String name) {
		java.util.List<String> out = new java.util.ArrayList<>();
		for (dev.feintclient.core.module.Module m : modules.all()) {
			if (m.category().name().equals(name)) {
				out.add(m.name());
			}
		}
		return out;
	}
	public static java.util.List<String> showcaseOptions(String module, String setting) {
		dev.feintclient.core.module.Module m = modules.byName(module);
		var s = m == null ? null : m.setting(setting);
		return s instanceof dev.feintclient.core.setting.ModeSetting mode ? mode.options() : java.util.List.of();
	}
	public static boolean showcasePopup(String kind) {
		openPopup(net.minecraft.client.Minecraft.getInstance().screen, kind);
		return true;
	}

	public static boolean showcaseTitle(String action) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.screen instanceof dev.feintclient.core.client.gui.GlassTitleScreen title) {
			title.showcase(action);
			return true;
		}
		return false;
	}
	public static String showcaseUiSounds() {
		var sm = net.minecraft.client.Minecraft.getInstance().getSoundManager();
		StringBuilder out = new StringBuilder();
		for (String n : new String[] {"tap", "soft", "hover", "tick", "on", "off", "open", "close", "pluck"}) {
			var id = net.minecraft.resources.Identifier.fromNamespaceAndPath(dev.feintclient.core.FeintCore.MOD_ID, "ui." + n);
			var events = sm.getSoundEvent(id);
			var instance = net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
					net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id), 1f, 0.3f);
			var result = sm.play(instance);
			out.append(n).append(events == null ? " missing" : " loaded").append(' ').append(result)
					.append(sm.isActive(instance) ? " active" : "").append("; ");
		}
		return out.toString();
	}
	public static boolean showcaseTheme(Integer index) {
		modules.get(dev.feintclient.core.client.modules.client.HudModule.class).applyTheme(index);
		return true;
	}

	public static boolean showcaseWheel(String action, Float degrees) {
		var emotes = modules.get(dev.feintclient.core.client.modules.cosmetic.Emotes.class);
		switch (action) {
			case "press" -> emotes.keyPressed();
			case "point" -> dev.feintclient.core.client.modules.cosmetic.Emotes.wheelTurn(Math.cos(Math.toRadians(degrees)) * 200,
					Math.sin(Math.toRadians(degrees)) * 200);
			case "scroll" -> dev.feintclient.core.client.modules.cosmetic.Emotes.wheelScroll(degrees);
			default -> emotes.keyReleased();
		}
		return true;
	}
	public static java.util.List<String> showcaseModules() {
		java.util.List<String> out = new java.util.ArrayList<>();
		for (dev.feintclient.core.module.Module m : modules.all()) {
			if (m.category() != dev.feintclient.core.module.Category.COSMETICS && m.category() != dev.feintclient.core.module.Category.CLIENT) {
				out.add(m.name());
			}
		}
		return out;
	}
	private static final java.util.List<String> showcaseErrors = new java.util.concurrent.CopyOnWriteArrayList<>();
	private static boolean watchingErrors;
	public static java.util.List<String> showcaseErrors() {
		if (!watchingErrors) {
			watchingErrors = true;
			modules.addErrorListener((module, error) -> {
				showcaseErrors.add(module.name() + ": " + error);
				error.printStackTrace();
			});
		}
		return java.util.List.copyOf(showcaseErrors);
	}
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void registerJointed(net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar,
			LivingEntityFeatureRendererRegistrationCallback.RegistrationHelper helper) {
		net.minecraft.client.renderer.entity.RenderLayerParent raw = avatar;
		helper.register(new dev.feintclient.core.client.render.JointedLimbsLayer(raw));
		helper.register(new dev.feintclient.core.client.cosmetic.AnchorLayer(raw));
		helper.register(new dev.feintclient.core.client.cosmetic.CustomModelsLayer(raw));
	}
	public static String showcaseServerRotation() {
		var p = net.minecraft.client.Minecraft.getInstance().player;
		return p == null ? "" : dev.feintclient.core.client.util.Rotations.serverYaw(p) + " " + dev.feintclient.core.client.util.Rotations.serverPitch(p);
	}

	public static boolean showcaseTilt(float degrees) {
		dev.feintclient.core.client.util.DetachedCamera.turn(0, degrees / 0.15);
		return true;
	}
	public static java.util.List<String> showcaseAuraPieces() {
		java.util.List<String> out = new java.util.ArrayList<>();
		for (dev.feintclient.core.setting.Setting<?> s : modules.byName("Player Aura").allSettings()) {
			if (s.key().endsWith(" first person") && !s.key().contains("Show in")) {
				out.add(s.key().substring(0, s.key().length() - " first person".length()));
			}
		}
		return out;
	}
	public static String showcaseMeshQuads() {
		return dev.feintclient.core.client.render.Meshes.lastFrameQuads + String.format(" build %.2fms submit %.2fms",
				dev.feintclient.core.client.render.Fx.buildNanos / 1e6, dev.feintclient.core.client.render.Fx.submitNanos / 1e6);
	}

	public static boolean showcaseRealism(String name, boolean on) {
		dev.feintclient.core.module.Module m = modules.byName(name);
		if (m == null) {
			return false;
		}
		for (dev.feintclient.core.setting.Setting<?> s : m.allSettings()) {
			if (s.name().equals("Realism") && s instanceof dev.feintclient.core.setting.BoolSetting b) {
				b.set(on);
			}
		}
		return true;
	}
	public static boolean showcasePieceRealism(String piece, boolean on) {
		dev.feintclient.core.module.Module m = modules.byName("Player Aura");
		for (dev.feintclient.core.setting.Setting<?> s : m.allSettings()) {
			if (s.key().equals(piece + " realism") && s instanceof dev.feintclient.core.setting.BoolSetting b) {
				b.set(on);
				return true;
			}
		}
		return false;
	}
	public static boolean showcaseOrbit(float degrees) {
		dev.feintclient.core.client.util.DetachedCamera.turn(degrees / 0.15, 0);
		return true;
	}
	public static boolean showcaseToast(String title, String detail) {
		if (notifications == null) {
			return false;
		}
		notifications.info(title, detail);
		return true;
	}
	public static boolean showcasePreview(String name) {
		dev.feintclient.core.module.Module m = modules.byName(name);
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.player == null) {
			return false;
		}
		net.minecraft.world.phys.Vec3 ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, mc.player.getYRot());
		net.minecraft.world.phys.Vec3 side = new net.minecraft.world.phys.Vec3(-ahead.z, 0, ahead.x);
		return dev.feintclient.core.client.util.ModuleBridges.preview(m, mc.player.position().add(ahead.scale(3.2)).add(side.scale(2.2)));
	}
	public static boolean titleSceneAvailable() {
		return true;
	}
	public static java.util.List<String> shaderProblems() {
		java.util.List<String> problems = new java.util.ArrayList<>();
		java.util.List<com.mojang.blaze3d.pipeline.RenderPipeline> all = new java.util.ArrayList<>();
		try {
			all.add(dev.feintclient.core.client.render.SkyboxRenderer.pipeline());
			all.addAll(dev.feintclient.core.client.render.ChamsRenderTypes.pipelines());
			all.add(dev.feintclient.core.client.render.Meshes.pipeline());
			all.addAll(dev.feintclient.core.client.modules.render.WetGround.pipelines());
			all.addAll(dev.feintclient.core.client.modules.render.RealisticWater.pipelines());
			all.addAll(dev.feintclient.core.client.modules.render.WavingFoliage.pipelines());
			all.add(dev.feintclient.core.client.render.grass.GrassRenderer.pipeline());
			all.addAll(dev.feintclient.core.client.render.light.LightingPass.pipelines());
			all.add(dev.feintclient.core.client.render.SnowVolume.pipeline());
			all.addAll(dev.feintclient.core.client.render.snow.SnowDrifts.pipelines());
			all.addAll(dev.feintclient.core.client.render.GlowBuffer.pipelines());
			all.add(dev.feintclient.core.client.render.MotionBlur.pipeline());
			all.add(dev.feintclient.core.client.render.WorldPost.pipeline());
			all.add(dev.feintclient.core.client.render.ScreenFilter.pipeline());
			all.add(dev.feintclient.core.client.render.title.SongBackdrop.pipeline());
			if (effects != null) {
				all.addAll(effects.pipelines());
			}
		} catch (RuntimeException e) {
			problems.add("building pipelines: " + e + java.util.Arrays.stream(e.getStackTrace())
					.filter(f -> f.getClassName().startsWith("dev.feintclient.core")).findFirst().map(f -> " at " + f).orElse(""));
			return problems;
		}
		for (var pipeline : all) {
			try {
				if (!dev.feintclient.core.client.compat.Gpu.precompile(pipeline)) {
					problems.add(pipeline.getLocation().toString());
				}
			} catch (RuntimeException e) {
				problems.add(pipeline.getLocation() + ": " + e);
			}
		}
		if (effects != null) {
			String copy = effects.mesh().selfTest();
			if (copy != null) {
				problems.add(copy);
			}
		}
		return problems;
	}
	public static ModuleManager modules() {
		return modules;
	}
	public static dev.feintclient.core.module.Module customAnimations() {
		return customAnimations;
	}

	private static HudModule hudSettings;

	/** Each HUD element as a module in the HUD category, with its own options. */
	private static void registerHudElements(HudModule h) {
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Info Bar", "The bar at the top. In Edit HUD, drag its items to reorder them, drag them off to hide them, and drag them back from the tray.",
				h.watermark, h.infoLogo, h.infoUser, h.infoPing, h.fps, h.speed, h.infoServer, h.infoTps, h.infoCoords, h.infoDate, h.infoTime,
				h.twentyFourHour));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Lyrics", "The current line of the song playing, under the info bar. "
				+ "Needs the Music module.", h.lyricsBar));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Keystrokes", "W, A, S, D, the mouse buttons and space, lighting up as you press them",
				h.keystrokes, h.keysMouse, h.keysSpace));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Coordinates", "Shows your current position", h.coordinates));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("ArrayList", "Lists the modules you have turned on",
				h.moduleList, h.moduleInfo, h.listSort, h.listHideVisuals));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Keybinds", "Your bound modules and their keys", h.keybinds,
				h.keybindsOnlyOn, h.keybindsMax));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Effects List", "Shows your active potion effects", h.potions));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Speed Graph", "Graphs how fast you are moving", h.speedGraph,
				h.graphLength));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Target HUD", "Shows the health of who you are fighting",
				h.targetHud, h.targetPosition, h.targetArmor, h.targetEffects));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Armor HUD", "Your armour with durability bars, next to the hotbar",
				h.armor));
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Elytra HUD",
				"Speed, altitude, climb and fireworks while gliding", h.elytraHud));
		// <cheats>
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Enemy Armor", "Nearby players' armour, health and pops",
				h.enemyArmor, h.enemyCount, h.enemyRange, h.enemyFriends));
		// </cheats>
		modules.register(new dev.feintclient.core.client.modules.hud.HudElementModule("Notifications", "A notice when a module turns on or off",
				h.notifications, h.notificationScale));
	}

	/** The HUD module's settings (theme and colours), or null before the client has started. */
	public static HudModule hudSettings() {
		return hudSettings;
	}

	public static Ui ui() {
		return ui;
	}
	public static GlassRenderer glass() {
		return glass;
	}
	public static boolean glassAvailable() {
		return glass != null && glass.available();
	}
	public static int moduleCount() {
		return modules == null ? 0 : modules.all().size();
	}
	public static HudOverlay hud() {
		return hud;
	}
	@Override
	public void onInitializeClient() {

		if (Boolean.getBoolean("feint.mixinAudit") && net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
			org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
			System.out.println("[feint] mixin audit complete");
			Runtime.getRuntime().halt(0);
		}
		if (Boolean.getBoolean("feint.worldTest") && net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
			DevWorldTest.start();
		}
		if (Boolean.getBoolean("feint.shots") && net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
			DevShots.start();
		}
		if (Boolean.getBoolean("feint.titleTest") && net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
			DevTitleTest.start();
		}
		if (Boolean.getBoolean("feint.shaderAudit") && net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
			int[] ticks = {0};
			ClientTickEvents.END_CLIENT_TICK.register(mc -> {
				if (mc.screen != null && ++ticks[0] == 100) {
					java.util.List<String> problems = shaderProblems();
					System.out.println("[feint] shader audit: " + (problems.isEmpty() ? "all pipelines compiled" : problems));
					Runtime.getRuntime().halt(problems.isEmpty() ? 0 : 1);
				}
			});
		}
		modules = new ModuleManager(new EventBus());
		GlassModule glassModule = modules.register(new GlassModule());
		HudModule hudModule = modules.register(new HudModule());
		hudSettings = hudModule;
		modules.register(new dev.feintclient.core.client.modules.client.ThemesModule(hudModule));
		registerHudElements(hudModule);
		dev.feintclient.core.client.util.ServerTps.register();
		menuModule = modules.register(new MenuModule());
		modules.register(new Privacy()).setEnabled(true);
		modules.register(new dev.feintclient.core.client.modules.client.DiscordStatus()).setEnabled(true);
		// <cheats>
		modules.register(new dev.feintclient.core.client.modules.client.AllLegit());
		// </cheats>
		FriendManager friends = new FriendManager();
		dev.feintclient.core.client.util.Friends.attach(friends);
		modules.register(new Fullbright());
		modules.register(new NoBlockRotation());
		// <cheats>
		modules.register(new Spoof());
		// </cheats>
		MotionBlurModule motionBlur = modules.register(new MotionBlurModule());
		dev.feintclient.core.client.render.light.LightingPass.register();
		dev.feintclient.core.client.render.WorldPost.register();
		dev.feintclient.core.client.render.ScreenFilter.register();
		dev.feintclient.core.client.render.MotionBlur.register(motionBlur::strength);
		modules.register(new dev.feintclient.core.client.modules.render.RealisticWorld());
		dev.feintclient.core.client.modules.render.RealisticWater.register();
		dev.feintclient.core.client.render.grass.GrassRenderer.register();
		modules.register(new Ambience());
		modules.register(new dev.feintclient.core.client.modules.render.Atmosphere());
		Chams chams = modules.register(new Chams());
		CrystalChams crystalChams = modules.register(new CrystalChams());
		modules.register(new dev.feintclient.core.client.modules.render.HandChams());
		modules.register(new dev.feintclient.core.client.modules.render.Skybox());
		modules.register(new dev.feintclient.core.client.modules.render.SmoothHotbar());
		modules.register(new dev.feintclient.core.client.modules.render.ChatAnimations());
		modules.register(new dev.feintclient.core.client.modules.render.Crosshair());
		modules.register(new dev.feintclient.core.client.modules.render.CleanView());
		var deathRecovery = modules.register(new dev.feintclient.core.client.modules.player.DeathRecovery());
		dev.feintclient.core.client.util.DeathLog.register();
		// <cheats>
		Esp esp = modules.register(new Esp());
		Tracers tracers = modules.register(new Tracers(friends));
		Nametags nametags = modules.register(new Nametags());
		LogoutSpots logoutSpots = modules.register(new LogoutSpots(friends));
		StorageESP storageEsp = modules.register(new StorageESP());
		OreESP oreEsp = modules.register(new OreESP());
		OreSim oreSim = modules.register(new OreSim());
		ChunkFinder chunkFinder = modules.register(new ChunkFinder());
		SusChunkFinder susChunkFinder = modules.register(new SusChunkFinder());
		ItemESP itemEsp = modules.register(new ItemESP());
		// </cheats>
		modules.register(new dev.feintclient.core.client.modules.render.BetterTooltips());
		BlockHighlight blockHighlight = modules.register(new BlockHighlight());
		// <cheats>
		BlockESP blockEsp = modules.register(new BlockESP());
		modules.register(new Xray());
		// </cheats>
		modules.register(new Zoom());
		// <cheats>
		modules.register(new Freecam());
		// </cheats>
		Freelook freelook = modules.register(new Freelook());
		dev.feintclient.core.client.modules.render.CinematicCamera cinematicCamera = modules.register(new dev.feintclient.core.client.modules.render.CinematicCamera());
		dev.feintclient.core.module.Module attackEffects = modules.register(new dev.feintclient.core.client.modules.render.AttackEffects());
		dev.feintclient.core.module.Module targetEsp = modules.register(new dev.feintclient.core.client.modules.render.TargetEsp());
		dev.feintclient.core.module.Module jumpCircles = modules.register(new dev.feintclient.core.client.modules.render.JumpCircles());
		dev.feintclient.core.module.Module trails = modules.register(new dev.feintclient.core.client.modules.render.Trails());
		dev.feintclient.core.module.Module deathEffects = modules.register(new dev.feintclient.core.client.modules.render.DeathEffects());
		dev.feintclient.core.module.Module airEffects = modules.register(new dev.feintclient.core.client.modules.render.AirEffects());
		dev.feintclient.core.module.Module blockEffects = modules.register(new dev.feintclient.core.client.modules.render.BlockEffects());
		modules.register(new PlaceAnimation());
		modules.register(new dev.feintclient.core.client.modules.player.FakePlayer());
		modules.register(new dev.feintclient.core.client.modules.cosmetic.Knives());
		modules.register(new dev.feintclient.core.client.modules.cosmetic.CustomModels());
		// <cheats>
		modules.register(new dev.feintclient.core.client.modules.world.BaritoneModule());
		// </cheats>
		dev.feintclient.core.module.Module placePreview = modules.register(new dev.feintclient.core.client.modules.render.PlacePreview());
		dev.feintclient.core.module.Module playerAura = modules.register(new dev.feintclient.core.client.modules.render.PlayerAura());
		var cape = modules.register(new dev.feintclient.core.client.modules.cosmetic.Cape());
		dev.feintclient.core.module.Module damageEffects = modules.register(new dev.feintclient.core.client.modules.render.DamageEffects());
		dev.feintclient.core.module.Module footsteps = modules.register(new dev.feintclient.core.client.modules.render.Footsteps());
		dev.feintclient.core.module.Module projectileTrails = modules.register(new dev.feintclient.core.client.modules.render.ProjectileTrails());
		dev.feintclient.core.module.Module pickupStreaks = modules.register(new dev.feintclient.core.client.modules.render.PickupStreaks());
		dev.feintclient.core.module.Module teleportEffects = modules.register(new dev.feintclient.core.client.modules.render.TeleportEffects());
		dev.feintclient.core.module.Module damageNumbers = modules.register(new dev.feintclient.core.client.modules.render.DamageNumbers());
		dev.feintclient.core.module.Module hitMarkers = modules.register(new dev.feintclient.core.client.modules.render.HitMarkers());
		modules.register(new dev.feintclient.core.client.modules.render.HitSounds());
		dev.feintclient.core.client.modules.render.Music music = modules.register(new dev.feintclient.core.client.modules.render.Music());
		modules.register(new dev.feintclient.core.client.modules.render.ItemPhysics());
		modules.register(new dev.feintclient.core.client.modules.render.GlintColor());
		dev.feintclient.core.module.Module totemPops = modules.register(new dev.feintclient.core.client.modules.render.TotemPops());
		dev.feintclient.core.module.Module contrails = modules.register(new dev.feintclient.core.client.modules.render.Contrails());
		dev.feintclient.core.module.Module aurora = modules.register(new dev.feintclient.core.client.modules.render.Aurora());
		dev.feintclient.core.module.Module pets = modules.register(new dev.feintclient.core.client.modules.cosmetic.Pets());
		modules.register(new dev.feintclient.core.client.modules.cosmetic.WalkStyle());
		dev.feintclient.core.client.modules.cosmetic.Emotes emotes = modules.register(new dev.feintclient.core.client.modules.cosmetic.Emotes());
		dev.feintclient.core.module.Module breakAnimation = modules.register(new dev.feintclient.core.client.modules.cosmetic.BreakAnimation());
		dev.feintclient.core.module.Module explosionEffects = modules.register(new dev.feintclient.core.client.modules.render.ExplosionEffects());
		// <cheats>
		modules.register(new dev.feintclient.core.client.modules.player.InventoryTweaks());
		// </cheats>
		dev.feintclient.core.module.Module stormEffects = modules.register(new dev.feintclient.core.client.modules.render.StormEffects());
		dev.feintclient.core.module.Module vitals = modules.register(new dev.feintclient.core.client.modules.render.Vitals());
		customAnimations = modules.register(new dev.feintclient.core.client.modules.render.CustomAnimations());
		modules.register(new Animations());
		// <cheats>
		SpawnerNotifier spawnerNotifier = modules.register(new SpawnerNotifier());
		StashFinder stashFinder = modules.register(new StashFinder());
		Trajectories trajectories = modules.register(new Trajectories());
		modules.register(new Spinbot());
		modules.register(new NoFall());
		modules.register(new Fly());
		modules.register(new Step());
		modules.register(new Jesus());
		modules.register(new Spider());
		modules.register(new BoatFly());
		modules.register(new dev.feintclient.core.client.modules.movement.ElytraBoost());
		modules.register(new dev.feintclient.core.client.modules.movement.EntitySpeed());
		modules.register(new dev.feintclient.core.client.modules.movement.FastFall());
		modules.register(new dev.feintclient.core.client.modules.movement.FastLadder());
		modules.register(new Glide());
		modules.register(new dev.feintclient.core.client.modules.movement.GroundStrafe());
		modules.register(new HighJump());
		modules.register(new dev.feintclient.core.client.modules.movement.LongJump());
		modules.register(new Noclip());
		modules.register(new dev.feintclient.core.client.modules.movement.NoSlow());
		modules.register(new Parkour());
		modules.register(new dev.feintclient.core.client.modules.movement.ReverseStep());
		modules.register(new dev.feintclient.core.client.modules.movement.SafeWalk());
		modules.register(new dev.feintclient.core.client.modules.movement.Timer());
		Blink blink = modules.register(new Blink());
		// Combat modules with silent rotations. Registered in a fixed order: they share per-frame, packet and movement
		// listeners that must run in this sequence (for example Aim Assist resets the silent aim before Kill Aura sets it).
		modules.register(new dev.feintclient.core.client.modules.combat.TimeFreeze());
		modules.register(new dev.feintclient.core.client.modules.combat.Triggerbot());
		modules.register(new dev.feintclient.core.client.modules.combat.AimAssist());
		dev.feintclient.core.client.modules.combat.KillAura killAura = modules.register(new dev.feintclient.core.client.modules.combat.KillAura());
		modules.register(new dev.feintclient.core.client.modules.combat.ShieldBreaker());
		modules.register(new dev.feintclient.core.client.modules.combat.SprintReset());
		modules.register(new dev.feintclient.core.client.modules.combat.Criticals());
		modules.register(new dev.feintclient.core.client.modules.combat.Piercing());
		modules.register(new dev.feintclient.core.client.modules.combat.Reach());
		modules.register(new dev.feintclient.core.client.modules.combat.Backtrack());
		modules.register(new dev.feintclient.core.client.modules.combat.AntiBot());
		modules.register(new dev.feintclient.core.client.modules.combat.HitSwap());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoCrystal());
		modules.register(new dev.feintclient.core.client.modules.combat.CrystalAura());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoHitCrystal());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoAnchor());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoLunge());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoSpearDtap());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoTrap());
		modules.register(new dev.feintclient.core.client.modules.combat.TargetStrafe());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoMace());
		modules.register(new dev.feintclient.core.client.modules.combat.CartAssist());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoXbow());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoJumpReset());
		modules.register(new dev.feintclient.core.client.modules.combat.AutoClicker());
		modules.register(new dev.feintclient.core.client.modules.client.CustomRotations());
		modules.register(new dev.feintclient.core.client.modules.movement.MoveFix()).setEnabled(true);
		modules.register(new dev.feintclient.core.client.modules.movement.Speed());
		modules.register(new dev.feintclient.core.client.modules.player.Targets());
		modules.register(new dev.feintclient.core.client.modules.combat.FakeLag());
		modules.register(new dev.feintclient.core.client.modules.combat.PearlClutch());
		dev.feintclient.core.client.modules.SchemaModules.registerTickEvent();
		AnchorAura anchorAura = modules.register(new AnchorAura(friends));
		modules.register(new dev.feintclient.core.client.modules.combat.Macro());
		Surround surround = modules.register(new Surround());
		AutoWeb autoWeb = modules.register(new AutoWeb(friends));
		HoleFiller holeFiller = modules.register(new HoleFiller(friends));
		CoverPlanner coverPlanner = modules.register(new CoverPlanner(friends));
		TrapEarlyWarning trapEarlyWarning = modules.register(new TrapEarlyWarning(friends));
		TPAura tpAura = modules.register(new TPAura(friends));
		killAura.addToggleListener(m -> {
			if (m.isEnabled()) {
				tpAura.setEnabled(false);
			}
		});
		tpAura.addToggleListener(m -> {
			if (m.isEnabled()) {
				killAura.setEnabled(false);
			}
		});
		modules.register(new PearlTrap(friends));
		modules.register(new BowAimbot(friends));
		modules.register(new AutoBlock(friends));
		modules.register(new dev.feintclient.core.client.modules.combat.AutoWeapon());
		modules.register(new dev.feintclient.core.client.modules.combat.KeepSprint());
		modules.register(new dev.feintclient.core.client.modules.combat.AttributeSwap());
		modules.register(new Velocity());
		modules.register(new AutoEat());
		modules.register(new dev.feintclient.core.client.modules.player.AntiAFK());
		modules.register(new dev.feintclient.core.client.modules.player.AutoArmor());
		modules.register(new dev.feintclient.core.client.modules.player.AutoFish());
		modules.register(new dev.feintclient.core.client.modules.player.AutoGapple());
		modules.register(new dev.feintclient.core.client.modules.player.AutoLeave());
		modules.register(new dev.feintclient.core.client.modules.player.AutoReconnect());
		modules.register(new dev.feintclient.core.client.modules.player.AutoMend());
		modules.register(new dev.feintclient.core.client.modules.player.AutoRespawn());
		modules.register(new dev.feintclient.core.client.modules.player.AutoTool());
		modules.register(new dev.feintclient.core.client.modules.player.AutoTotem());
		modules.register(new dev.feintclient.core.client.modules.player.AutoWalk());
		modules.register(new dev.feintclient.core.client.modules.player.ChestStealer());
		modules.register(new dev.feintclient.core.client.modules.player.InventoryManager());
		modules.register(new dev.feintclient.core.client.modules.player.MiddleClickFriend()).setEnabled(true);
		modules.register(new dev.feintclient.core.client.modules.player.Notifier());
		modules.register(new dev.feintclient.core.client.modules.player.Refill());
		// </cheats>
		modules.register(new dev.feintclient.core.client.modules.player.CoordSnapper());
		// <cheats>
		modules.register(new dev.feintclient.core.client.modules.player.KeyPearl());
		PearlFollow pearlFollow = modules.register(new PearlFollow());
		modules.register(new dev.feintclient.core.client.modules.player.PlayerDetection());
		// </cheats>
		modules.register(new dev.feintclient.core.client.modules.player.DurabilityAlert());
		// <cheats>
		modules.register(new DonutRegion());
		modules.register(new dev.feintclient.core.client.modules.player.StashDisconnect());
		StaffDisplay staffDisplay = modules.register(new StaffDisplay());
		modules.register(new Nuker());
		modules.register(new dev.feintclient.core.client.modules.world.AirPlace());
		modules.register(new dev.feintclient.core.client.modules.world.AutoFarm());
		modules.register(new dev.feintclient.core.client.modules.world.AutoTunnel());
		modules.register(new dev.feintclient.core.client.modules.movement.ElytraAutopilot());
		modules.register(new dev.feintclient.core.client.modules.player.AutoRelog());
		// </cheats>
		modules.register(new dev.feintclient.core.client.modules.client.StreamerMode());
		modules.register(new dev.feintclient.core.client.modules.client.Streamproof());
		dev.feintclient.core.client.modules.render.WaypointsModule waypoints = modules.register(new dev.feintclient.core.client.modules.render.WaypointsModule());
		waypoints.setEnabled(true);
		modules.register(new dev.feintclient.core.client.modules.render.WorldMap()).setEnabled(true);
		// <cheats>
		modules.register(new dev.feintclient.core.client.modules.world.BedBreaker());
		modules.register(new Flatten());
		modules.register(new Scaffold());
		modules.register(new SpeedMine());
		modules.register(new Tower());
		modules.register(new dev.feintclient.core.client.modules.world.VeinMiner());
		modules.register(new NoBlockInteract());
		// </cheats>
		// Feint's own modules (block avatar, skin changer, sigil cape, sky tints...) listed alongside the rest.
		dev.feintclient.client.FeintModules.register(modules);
		dev.feintclient.core.client.util.MovementProfiles.register(modules);
		Projection projection = new Projection();
		projection.register();
		WorldEsp worldEsp = new WorldEsp();
		// <cheats>
		worldEsp.addSource(esp::collect);
		worldEsp.addSource(storageEsp::collect);
		worldEsp.addSource(storageEsp::collectCarts);
		worldEsp.addSource(oreEsp::collect);
		worldEsp.addSource(oreSim::collect);
		worldEsp.addSource(chunkFinder::collect);
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> chunkFinder.chunkLoaded(chunk));
		dev.feintclient.core.client.util.WorldEvents.onBlockChanged((pos, oldState, newState) -> chunkFinder.blockChanged(pos));
		worldEsp.addSource(susChunkFinder::collect);
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> susChunkFinder.chunkLoaded(chunk));
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> susChunkFinder.chunkUnloaded(chunk));
		dev.feintclient.core.client.util.WorldEvents.onBlockChanged((pos, oldState, newState) -> susChunkFinder.blockChanged(pos));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(susChunkFinder::disconnected));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "chunk_finder"), StreamproofRenderer.hud("chunk_finder", (g, delta) -> chunkFinder.render(g, delta, projection)));
		// </cheats>
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "damage_numbers"), StreamproofRenderer.hud("damage_numbers", (g, delta) -> dev.feintclient.core.client.util.ModuleBridges.renderHud(damageNumbers, g, delta, projection)));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "hit_markers"), StreamproofRenderer.hud("hit_markers", (g, delta) -> dev.feintclient.core.client.util.ModuleBridges.renderHud(hitMarkers, g, delta, projection)));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "music_word"), StreamproofRenderer.hud("music_word", music::renderCrosshair));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "vitals"), StreamproofRenderer.hud("vitals", (g, delta) -> dev.feintclient.core.client.util.ModuleBridges.renderHud(vitals, g, delta, projection)));
		HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "letterbox"), StreamproofRenderer.hud("letterbox", freelook::renderBars));
		HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "cinematic_letterbox"), StreamproofRenderer.hud("cinematic_letterbox", cinematicCamera::renderBars));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "emote_wheel"), StreamproofRenderer.hud("emote_wheel", (g, delta) -> emotes.renderWheel(g, ui)));
		// <cheats>
		worldEsp.addSource(itemEsp::collect);
		// </cheats>
		worldEsp.addSource(blockHighlight::collect);
		// <cheats>
		worldEsp.addSource(blockEsp::collect);
		worldEsp.addSource(anchorAura::collect);
		worldEsp.addSource(surround::collect);
		worldEsp.addSource(autoWeb::collect);
		worldEsp.addSource(holeFiller::collect);
		worldEsp.addSource(coverPlanner::collect);
		worldEsp.addSource(trapEarlyWarning::collect);
		worldEsp.addSource(blink::collect);
		// </cheats>
		dev.feintclient.core.client.render.WorldDraw.attach(worldEsp);
		// <cheats>
		worldEsp.addSource(trajectories::collect);
		worldEsp.addSource(pearlFollow::collect);
		worldEsp.addSource(spawnerNotifier::collect);
		worldEsp.addSource(stashFinder::collect);
		// </cheats>
		worldEsp.register();
		dev.feintclient.core.client.render.Fx fx = new dev.feintclient.core.client.render.Fx();
		effects = fx;
		dev.feintclient.core.client.modules.render.ChinaHat chinaHat = modules.register(new dev.feintclient.core.client.modules.render.ChinaHat());
		fx.addSource("chinaHat", chinaHat::emit);
		fx.addSource("targetEsp", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(targetEsp, f, partial));
		fx.addSource("jumpCircles", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(jumpCircles, f, partial));
		fx.addSource("trails", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(trails, f, partial));
		fx.addSource("attackEffects", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(attackEffects, f, partial));
		// <cheats>
		fx.addSource("chunkFinder", chunkFinder::emit);
		// </cheats>
		fx.addSource("deathEffects", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(deathEffects, f, partial));
		fx.addSource("airEffects", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(airEffects, f, partial));
		fx.addSource("hitMarkers", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(hitMarkers, f, partial));
		fx.addSource("blockEffects", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(blockEffects, f, partial));
		fx.addSource("placePreview", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(placePreview, f, partial));
		// <cheats>
		fx.addSource("logoutSpots", logoutSpots::emit);
		// </cheats>
		fx.addSource("playerAura", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(playerAura, f, partial));
		fx.addSource("damageEffects", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(damageEffects, f, partial));
		fx.addSource("footsteps", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(footsteps, f, partial));
		fx.addSource("projectileTrails", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(projectileTrails, f, partial));
		fx.addSource("pickupStreaks", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(pickupStreaks, f, partial));
		fx.addSource("teleportEffects", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(teleportEffects, f, partial));
		fx.addSource("totemPops", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(totemPops, f, partial));
		fx.addSource("crystalChams", crystalChams::emit);
		fx.addSource("contrails", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(contrails, f, partial));
		fx.addSource("aurora", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(aurora, f, partial));
		fx.addSource("WorldEffects", dev.feintclient.core.client.render.WorldEffects::emit);
		fx.addSource("pets", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(pets, f, partial));
		fx.addSource("breakAnimation", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(breakAnimation, f, partial));
		fx.addSource("explosionEffects", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(explosionEffects, f, partial));
		fx.addSource("stormEffects", (f, partial) -> dev.feintclient.core.client.util.ModuleBridges.emit(stormEffects, f, partial));
		fx.addSource("deathRecovery", deathRecovery::emit);
		// <cheats>
		fx.addSource("itemEsp", itemEsp::emit);
		// </cheats>
		fx.addSource("cape", cape::emit);
		dev.feintclient.core.client.render.GlowBuffer.register();
		dev.feintclient.core.client.render.GlowBuffer.addUser(() -> pets != null && pets.isEnabled());
		dev.feintclient.core.client.render.GlowBuffer.addUser(() -> dev.feintclient.core.client.util.ModuleBridges.glowing(attackEffects));
		dev.feintclient.core.client.render.GlowBuffer.addUser(() -> dev.feintclient.core.client.util.ModuleBridges.glowing(damageEffects));
		dev.feintclient.core.client.render.GlowBuffer.addUser(() -> dev.feintclient.core.client.util.ModuleBridges.glowing(trails));
		dev.feintclient.core.client.render.GlowBuffer.addUser(dev.feintclient.core.client.modules.cosmetic.Look::glowingRecently);
		dev.feintclient.core.client.render.GlowBuffer.addUser(() -> {
			Chams c = modules.get(Chams.class);
			if (c != null && c.glowOn()) {
				dev.feintclient.core.client.render.GlowBuffer.style(c.glowSpread(), 1f);
				return true;
			}
			return false;
		});
		fx.register();
		new dev.feintclient.core.client.render.SnowVolume(() -> dev.feintclient.core.client.util.ModuleBridges.snowVolume(airEffects)).register();
		new dev.feintclient.core.client.render.snow.SnowDrifts(() -> dev.feintclient.core.client.util.ModuleBridges.driftSettings(airEffects)).register();
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> ChamsLayer.register(renderer, helper));
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
				registerJointed(avatar, helper);
			}
		});
		// <cheats>
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "esp"), StreamproofRenderer.hud("esp", (g, delta) -> esp.render(g, delta, projection)));
		// </cheats>
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "petbubble"), StreamproofRenderer.hud("petbubble", (g, delta) -> dev.feintclient.core.client.util.ModuleBridges.renderPetBubble(pets, g, delta, projection)));
		// <cheats>
		worldEsp.addLineSource(tracers::collect);
		worldEsp.addLineSource(storageEsp::lines);
		worldEsp.addLineSource(trajectories::lines);
		worldEsp.addLineSource(coverPlanner::lines);
		worldEsp.addLineSource(trapEarlyWarning::lines);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "nametags"), StreamproofRenderer.hud("nametags", (g, delta) -> nametags.render(g, delta, projection)));
		// </cheats>
		notifications = new Notifications(Util::getMillis, hudModule.notifications::get);
		notifications.setRedirect((title, detail, kind) -> dev.feintclient.core.client.util.ModuleBridges.say(pets, title, detail, kind));
		glass = new GlassRenderer(glassModule::params, () -> notifications.error("Glass", "shader failed, using plain panels"));
		ui = new Ui(glass);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "death_recovery"), StreamproofRenderer.hud("death_recovery", (g, delta) -> deathRecovery.render(g, delta, ui)));
		// <cheats>
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "logout_spots"), StreamproofRenderer.hud("logout_spots", (g, delta) -> logoutSpots.render(g, delta, projection, ui)));
		// </cheats>
		worldEsp.addLineSource(waypoints::lines);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "waypoints"), StreamproofRenderer.hud("waypoints", (g, delta) -> waypoints.render(g, delta, projection, ui)));
		dev.feintclient.core.client.util.PlayerHistory.register();
		dev.feintclient.core.module.Module.deferHooks();
		ClientLifecycleEvents.CLIENT_STARTED.register(mc -> dev.feintclient.core.module.Module.runDeferredHooks(modules.all()));
		dev.feintclient.core.module.LazyPayloadModule.onLoadFailure((module, error) -> {
			LOGGER.error("Module {} could not be loaded", module.name());
			notifications.error(module.name(), "could not be loaded, try again");
		});
		java.util.concurrent.Executor payloadFetch = java.util.concurrent.Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, "feint-payload");
			thread.setDaemon(true);
			return thread;
		});
		dev.feintclient.core.module.LazyPayloadModule.asyncLoader(payloadFetch, runnable -> Minecraft.getInstance().execute(runnable));
		// The Legit edition keeps its module settings apart from the full client's (same game folder, different config).
		java.nio.file.Path configDir = FabricLoader.getInstance().getConfigDir().resolve(FeintCore.MOD_ID);
		if (dev.feintclient.core.Edition.LEGIT) {
			configDir = configDir.resolve("legit");
		}
		config = new ConfigManager(configDir, modules, Util::getMillis);
		if (config.load() == ConfigManager.LoadResult.CORRUPT) {
			notifications.error("Config", "was corrupt, defaults loaded (backup kept)");
		}
		dev.feintclient.core.client.gui.HvhTab.apply(modules);
		suggestions = new SuggestionReminder(config, Util::getMillis);
		dev.feintclient.core.setting.ColorSetting.palette(role -> role == 2
				? dev.feintclient.core.client.render.Theme.secondary() : dev.feintclient.core.client.render.Theme.primary());
		modules.addToggleListener(notifications::toggled);
		modules.addToggleListener(module -> {
			if (!module.isEnabled() && module.disableWarning() != null) {
				notifications.error(module.name() + " off", "servers can detect this client");
			}
		});
		modules.addErrorListener((module, error) -> {
			LOGGER.error("Module {} crashed and was disabled", module.name(), error);
			notifications.error(module.name(), "crashed and was disabled");
		});
		hud = new HudOverlay(ui, modules, hudModule, notifications);
		hud.setTargetSource(FeintCoreClient::targetInfo);
		hud.setEntitySource(FeintCoreClient::combatTarget);
		hud.setBlockSource(blockHighlight::info);
		// <cheats>
		hud.setStaffSource(staffDisplay::online, staffDisplay::showWhenEmpty, staffDisplay::isEnabled);
		// </cheats>
		hud.setFriends(friends);
		hud.setConfig(config);
		hud.setProjection(projection);
		notifications.setDarkStyle(() -> hudModule.style.is("Dark"));
		notifications.setSize(() -> hudModule.notificationScale.get() / 100.0);
		hud.register();
		CommandManager commands = new CommandManager(modules, friends, line -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) {
				dev.feintclient.core.client.compat.Players.message(mc.player, Component.literal("§8[§bFeint§8] §r" + line));
			}
		});
		dev.feintclient.core.client.util.ClientCommands.register(commands);
		ClientSendMessageEvents.ALLOW_CHAT.register(message -> !commands.handle(message));
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "main"));
		menuKey = KeyBindingHelper.registerKeyBinding(
				new KeyMapping("key.feintcore.menu", dev.feintclient.core.client.compat.Input.KEYBOARD, InputConstants.KEY_RSHIFT, category));
		KeybindPoller poller = new KeybindPoller(modules);
		dev.feintclient.core.client.gui.PauseMenuButtons.register();

		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof GlassScreen) {
				return;
			}
			net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
				boolean menuScreen = mc.level == null || s instanceof net.minecraft.client.gui.screens.PauseScreen;
				if (!menuScreen || !isMenuKey(event) || mc.screen != s
						|| s.getFocused() instanceof net.minecraft.client.gui.components.EditBox
						|| s instanceof net.minecraft.client.gui.screens.options.controls.KeyBindsScreen) {
					return true;
				}
				openMenu(s);
				return false;
			});
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (menuKey.consumeClick()) {
				if (mc.screen == null) {
					openMenu(null);
				}
			}
			suggestions.tick();
			poller.tick(mc);
			dev.feintclient.core.client.util.Keys.tick();
			dev.feintclient.core.client.util.HitConfirm.tick(mc);
			modules.bus().post(TickEvent.INSTANCE, owner -> !dev.feintclient.core.client.util.DetachedCamera.freecam()
					|| !(owner instanceof dev.feintclient.core.module.Module m)
					|| m.category() == dev.feintclient.core.module.Category.RENDER || m.category() == dev.feintclient.core.module.Category.COSMETICS
					|| m.category() == dev.feintclient.core.module.Category.CLIENT);
			try {
				config.tick();
			} catch (RuntimeException e) {
				LOGGER.error("Could not save config", e);
			}
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			suggestions.flush();
			if (config.isDirty()) {
				config.save();
			}
		});
		LOGGER.info("{} loaded {} modules", FeintCore.NAME, modules.all().size());
	}
	private static LivingEntity combatTarget() {
		LivingEntity target = dev.feintclient.core.client.util.CombatTarget.current();
		if (target != null) {
			return target;
		}
		// <cheats>
		BowAimbot bow = modules.get(BowAimbot.class);
		target = bow == null ? null : bow.target();
		if (target != null) {
			return target;
		}
		// </cheats>
		return dev.feintclient.core.client.util.CombatTracker.recent(8000);
	}
	private static TargetInfo targetInfo() {
		LivingEntity target = combatTarget();
		Minecraft mc = Minecraft.getInstance();
		if (target == null || mc.player == null) {
			return null;
		}
		PlayerSkin skin = null;
		int ping = 0;
		if (target instanceof AbstractClientPlayer p) {
			skin = p.getSkin();
			if (mc.getConnection() != null) {
				PlayerInfo info = mc.getConnection().getPlayerInfo(p.getUUID());
				if (info != null) {
					ping = info.getLatency();
				}
			}
		}
		return new TargetInfo(target.getName().getString(), skin, target.getHealth(), target.getMaxHealth(),
				(float) mc.player.distanceTo(target), ping);
	}
}
