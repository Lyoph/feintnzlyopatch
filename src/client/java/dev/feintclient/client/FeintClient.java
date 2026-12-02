package dev.feintclient.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/**
 * Feint's own visuals (block avatar, skins, sigil cape, sky and fog tints, spark effects). The module menu, keybinds,
 * HUD and title screen belong to the module engine (dev.feintclient.core.client.FeintCoreClient), which lists these
 * modules through {@link FeintModules}.
 */
public final class FeintClient implements ClientModInitializer {
	public static final String MOD_ID = "feintclient";
	private static final long STARTED_AT = System.nanoTime();

	@Override
	public void onInitializeClient() {
		ClientSettings.ensureLoaded();
		Appearance.init();

		ClientTickEvents.END_CLIENT_TICK.register(FeintVisuals::tick);

		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
				(type, renderer, helper, context) -> {
					if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
						helper.register(new dev.feintclient.aura.client.cosmetic.AnchorLayer(avatar));
					}
				});
		WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
			FeintAuraRenderer.renderWorld(ctx);
			dev.feintclient.aura.client.cosmetic.Anchor.nextFrame();
		});
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "feint_hud"),
				(graphics, delta) -> FeintVisuals.renderHud(graphics));
	}

	/** Seconds since the client started, for the session clock. */
	public static long sessionSeconds() {
		return (System.nanoTime() - STARTED_AT) / 1_000_000_000L;
	}

	public static String versionLabel() {
		return FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(container -> "Feint Client v" + container.getMetadata().getVersion().getFriendlyString().replaceFirst("^(\\d+\\.\\d+)\\.0$", "$1"))
				.orElse("Feint Client");
	}
}
