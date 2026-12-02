package dev.feintclient.core.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import dev.feintclient.core.client.FeintCoreClient;
import dev.feintclient.core.client.modules.render.Fullbright;

/** Fullbright (full night vision), and a world effect's moonlight, sky light and torch colour, in the lightmap. */
@Mixin(net.minecraft.client.renderer.LightTexture.class)
public abstract class LightmapRenderStateExtractorMixin {
	private static boolean feint$fullbright() {
		Fullbright fullbright = FeintCoreClient.modules() == null ? null : FeintCoreClient.modules().get(Fullbright.class);
		boolean on = fullbright != null && fullbright.isEnabled();
		// <cheats>
		on = on || dev.feintclient.core.client.modules.render.Xray.active();
		// </cheats>
		return on;
	}

	// 1.21.11 works the lightmap out inside updateLightTexture and writes it straight into its uniforms, in this order:
	// ambient light, sky, block, night vision, darkness, darken world, brightness (floats), then sky light colour and
	// ambient colour. It updates every frame, so there is nothing to refresh, and it has no torch colour to tint.
	private static final String PUT_FLOAT = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;";
	private static final String PUT_VEC3 = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;";

	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 1))
	private float feint$sky(float sky) {
		return dev.feintclient.core.client.render.WorldEffects.skyFactor(sky);
	}

	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 3))
	private float feint$nightVision(float nightVision) {
		Fullbright.consumeRefresh();
		return feint$fullbright() ? 1f : nightVision;
	}

	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = PUT_VEC3, ordinal = 0))
	private org.joml.Vector3fc feint$skyLight(org.joml.Vector3fc colour) {
		return dev.feintclient.core.client.render.WorldEffects.skyLight(colour);
	}

	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = PUT_VEC3, ordinal = 1))
	private org.joml.Vector3fc feint$ambient(org.joml.Vector3fc colour) {
		return dev.feintclient.core.client.render.WorldEffects.ambient(colour);
	}
}
