package dev.feintclient.core.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.render.streamproof.StreamproofRenderer;

/**
 * Streamproof's hooks into the frame: the world recording and the clean GUI. (The second GUI extraction is
 * StreamproofGuiMixin's, around Gui.extractRenderState.)
 */
@Mixin(GameRenderer.class)
public abstract class StreamproofGameRendererMixin {
	private static final String RENDER_LEVEL = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V";

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
	private void feint$beforeGui(CallbackInfo ci) {
		StreamproofRenderer.beforeGui((GameRenderer) (Object) this);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;endFrame()V",
			shift = At.Shift.AFTER))
	private void feint$afterGui(CallbackInfo ci) {
		StreamproofRenderer.afterGui((GameRenderer) (Object) this);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = RENDER_LEVEL))
	private void feint$beforeLevel(CallbackInfo ci) {
		StreamproofRenderer.beforeLevel((GameRenderer) (Object) this);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = RENDER_LEVEL, shift = At.Shift.AFTER))
	private void feint$afterLevel(CallbackInfo ci) {
		StreamproofRenderer.afterLevel();
	}
}