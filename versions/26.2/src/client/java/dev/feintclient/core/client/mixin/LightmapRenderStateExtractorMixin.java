package dev.feintclient.core.client.mixin;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.FeintCoreClient;
import dev.feintclient.core.client.modules.render.Fullbright;
import dev.feintclient.core.client.render.WorldEffects;

/** Fullbright (full night vision), and a world effect's moonlight, sky light and torch colour, in the lightmap. */
// 26.x extracts the lightmap into a render state, and only when it needs updating.
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapRenderStateExtractorMixin {
	@Shadow
	private boolean needsUpdate;

	private static boolean feint$fullbright() {
		Fullbright fullbright = FeintCoreClient.modules() == null ? null : FeintCoreClient.modules().get(Fullbright.class);
		boolean on = fullbright != null && fullbright.isEnabled();
		// <cheats>
		on = on || dev.feintclient.core.client.modules.render.Xray.active();
		// </cheats>
		return on;
	}

	/** Fullbright and world effects change the lightmap without vanilla knowing: keep it updating while they are on. */
	@Inject(method = "extract", at = @At("HEAD"))
	private void feint$refresh(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (Fullbright.consumeRefresh() || feint$fullbright() || WorldEffects.intensity() > 0) {
			needsUpdate = true;
		}
	}

	@Inject(method = "extract", at = @At("TAIL"))
	private void feint$adjust(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (!state.needsUpdate) {
			return;
		}
		state.skyFactor = WorldEffects.skyFactor(state.skyFactor);
		state.skyLightColor = WorldEffects.skyLight(state.skyLightColor);
		state.ambientColor = WorldEffects.ambient(state.ambientColor);
		state.blockLightTint = WorldEffects.blockTint(state.blockLightTint);
		if (feint$fullbright()) {
			state.nightVisionEffectIntensity = 1f;
		}
	}
}