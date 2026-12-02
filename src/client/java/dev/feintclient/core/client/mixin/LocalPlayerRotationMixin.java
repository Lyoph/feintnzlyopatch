package dev.feintclient.core.client.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.util.Rotations;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerRotationMixin {
	@Unique private float feint$realYaw;
	@Unique private float feint$realPitch;
	@Unique private boolean feint$swapped;

	@Inject(method = "sendPosition", at = @At("HEAD"))
	private void feint$applyRotation(CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		feint$swapped = Rotations.consume();
		if (!feint$swapped) {
			float turns = Rotations.wholeTurns(self.getYRot());
			if (turns != 0) {
				self.setYRot(self.getYRot() + turns);
				self.yRotO += turns;
			}
		}
		if (feint$swapped) {
			feint$realYaw = self.getYRot();
			feint$realPitch = self.getXRot();
			self.setYRot(Rotations.requestedYaw());
			self.setXRot(Rotations.requestedPitch());
		}
	}

	@Inject(method = "sendPosition", at = @At("RETURN"))
	private void feint$restoreRotation(CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		Rotations.sent(self.getYRot(), self.getXRot());
		if (feint$swapped) {
			self.setYRot(feint$realYaw);
			self.setXRot(feint$realPitch);
			feint$swapped = false;
		}
	}
}
