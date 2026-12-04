package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.FeintCoreClient;

@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void feintcore$renderGlassLayer(CallbackInfo ci) {
		if (!dev.feintclient.core.client.render.streamproof.StreamproofRenderer.cleanPass()) {
			dev.feintclient.core.client.render.ScreenFilter.beforeGui();
			dev.feintclient.core.client.render.title.WorldScene.render();
			dev.feintclient.core.client.render.title.SongBackdrop.render();
			FeintCoreClient.glass().render();
		}
	}
}
