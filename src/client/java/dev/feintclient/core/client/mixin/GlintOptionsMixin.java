package dev.feintclient.core.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.GlintColor;

/**
 * Glint Color's speed and strength, applied on top of the player's own glint options each frame. (On 1.21.11 this is
 * the strength; the speed is read where the glint moves, see LegacyGlintSpeedMixin.)
 */
@Mixin(GameRenderer.class)
public abstract class GlintOptionsMixin {
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "render", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/client/Camera;Z)V"),
			index = 2)
	private double feint$glint(double strength) {
		GlintColor glint = GlintColor.active();
		return glint == null ? strength : Math.min(1.0, strength * glint.strengthFactor());
	}
}
