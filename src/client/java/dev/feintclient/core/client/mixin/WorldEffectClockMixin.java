package dev.feintclient.core.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.feintclient.core.client.render.WorldEffects;

/**
 * A world effect's time of day: the client's clocks report the effect's hour, so the sun, moon, sky, fog and light all
 * follow it. Only the client's clocks; a singleplayer server keeps the real time.
 */
// 26.3 hands out a clock instance per clock, which reports its own time.
// 1.21.11 has no clocks: the time of day is the client level's day time.
@Mixin(net.minecraft.client.multiplayer.ClientLevel.ClientLevelData.class)
public abstract class WorldEffectClockMixin {
	@Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true)
	private void feint$effectTime(CallbackInfoReturnable<Long> cir) {
		long real = cir.getReturnValueJ();
		long shown = WorldEffects.clock(real);
		if (shown != real) {
			cir.setReturnValue(shown);
		}
	}
}
