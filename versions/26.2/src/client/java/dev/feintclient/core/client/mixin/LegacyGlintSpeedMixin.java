package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import dev.feintclient.core.client.modules.render.GlintColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TextureTransform.class)
public abstract class LegacyGlintSpeedMixin {
	@ModifyExpressionValue(method = "setupGlintTexturing", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;glintSpeed:D"))
	private static double feint$speed(double speed) {
		GlintColor glint = GlintColor.active();
		return glint == null ? speed : speed * glint.speedFactor();
	}
}
