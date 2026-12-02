package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.Animations;
import dev.feintclient.core.client.util.DetachedCamera;

/** Hides the first-person hand (Freecam, Freelook, Animations), cancels the hurt camera shake, and shakes for Jump Circles' Earthquake. */
@Mixin(GameRenderer.class)
public abstract class GameRendererHandMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void feint$hideHand(CallbackInfo ci) {
		Animations animations = Animations.active();
		if (DetachedCamera.handHidden() || animations != null && animations.hideHand()) {
			ci.cancel();
		}
	}

	/** Jump Circles' Earthquake camera shake rides on the hurt bob, ahead of anything that cancels it. */
	@Inject(method = "bobHurt", at = @At("HEAD"))
	private void feint$quakeShake(net.minecraft.client.renderer.state.level.CameraRenderState camera, PoseStack pose, CallbackInfo ci) {
		dev.feintclient.core.client.render.GroundQuake.shake(pose);
	}

	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void feint$noHurtShake(net.minecraft.client.renderer.state.level.CameraRenderState camera, PoseStack pose, CallbackInfo ci) {
		Animations animations = Animations.active();
		if (animations != null && animations.noHurtShake()) {
			ci.cancel();
		}
	}
}
