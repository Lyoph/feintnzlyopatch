package dev.feintclient.core.client.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.feintclient.core.client.util.UseSlowdown;

@Mixin(LocalPlayer.class)
public abstract class NoSlowMixin {
	@Inject(method = "itemUseSpeedMultiplier", at = @At("HEAD"), cancellable = true)
	private void feint$noSlow(CallbackInfoReturnable<Float> cir) {
		Float kept = UseSlowdown.multiplier((LocalPlayer) (Object) this);
		if (kept != null) {
			cir.setReturnValue(kept);
		}
	}
}
