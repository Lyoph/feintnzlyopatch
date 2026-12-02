package dev.feintclient.core.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.feintclient.core.client.modules.render.Zoom;

/** Zoom divides the camera's finished field of view, so it is not held to the FOV option's range. */
// 1.21.11 works the field of view out in the game renderer.
@Mixin(net.minecraft.client.renderer.GameRenderer.class)
public abstract class CameraFovMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void feint$zoom(net.minecraft.client.Camera camera, float partial, boolean useOption, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(Zoom.fov(cir.getReturnValue()));
	}
}
