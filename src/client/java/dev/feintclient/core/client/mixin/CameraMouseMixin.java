package dev.feintclient.core.client.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
// <cheats>
import dev.feintclient.core.client.util.AimSmoother;
// </cheats>
import dev.feintclient.core.client.util.DetachedCamera;
import dev.feintclient.core.client.modules.render.Zoom;

@Mixin(MouseHandler.class)
public class CameraMouseMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void feint$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
		if (dev.feintclient.core.client.modules.cosmetic.Emotes.wheelScroll(vertical != 0 ? vertical : -horizontal)
				|| Zoom.scroll(vertical != 0 ? vertical : -horizontal)) {
			ci.cancel();
		}
	}

	@Redirect(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void feint$turn(LocalPlayer player, double dx, double dy) {
		double zoom = Zoom.mouseScale();
		dx *= zoom;
		dy *= zoom;
		if (dev.feintclient.core.client.modules.cosmetic.Emotes.wheelTurn(dx, dy)) return;
		if (DetachedCamera.followsPlayer()) {
			player.turn(dx, dy);
			DetachedCamera.followPlayer();
		} else if (DetachedCamera.ownerActive()) DetachedCamera.turn(dx, dy);
		else player.turn(dx, dy);
	}

	// <cheats>
	@Inject(method = "handleAccumulatedMovement", at = @At("TAIL"))
	private void feint$smoothAim(CallbackInfo ci) {
		AimSmoother.frame();
	}
	// </cheats>
}
