package dev.feintclient.core.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Gui;
import dev.feintclient.core.client.hud.AzuraHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides vanilla's effect icons in the top-right corner while the HUD's own effects list shows them. */
@Mixin(Gui.class)
public abstract class GlassHotbarMixin {
	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void feint$hideEffects(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		if (AzuraHud.effectsActive()) {
			ci.cancel();
		}
	}
}
