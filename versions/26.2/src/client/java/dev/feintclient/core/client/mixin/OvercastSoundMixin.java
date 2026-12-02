package dev.feintclient.core.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.render.snow.Overcast;

/** Overcast, not raining: no rain sounds or splash particles while the overcast sky is on. */
// 26.2 plays the rain's sounds and splashes from the client level.
@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
public abstract class OvercastSoundMixin {
	@Inject(method = "tickWeatherEffects", at = @At("HEAD"), cancellable = true)
	private void feint$quiet(CallbackInfo ci) {
		if (Overcast.active()) {
			ci.cancel();
		}
	}
}
