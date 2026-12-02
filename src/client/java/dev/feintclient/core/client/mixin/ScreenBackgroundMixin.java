package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.FeintCoreClient;
import dev.feintclient.core.client.render.GlassButtons;

@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {
	@Inject(method = "renderBackground", at = @At("RETURN"))
	private void feint$placeGlass(GuiGraphics g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (GlassButtons.enabled() && FeintCoreClient.glass() != null) {
			FeintCoreClient.glass().placeLayer(g);
		}
	}
}
