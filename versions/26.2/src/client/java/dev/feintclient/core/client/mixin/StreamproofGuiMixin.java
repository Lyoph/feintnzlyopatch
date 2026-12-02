package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import dev.feintclient.core.client.render.streamproof.StreamproofRenderer;

/** Streamproof: when the frame is drawn twice, the GUI is extracted twice, the clean copy first (see StreamproofRenderer.extract). */
@Mixin(Gui.class)
public abstract class StreamproofGuiMixin {
	@WrapMethod(method = "extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V")
	private void feint$extractTwice(DeltaTracker delta, boolean shouldRenderLevel, boolean resourcesLoaded, Operation<Void> original) {
		StreamproofRenderer.extract((Gui) (Object) this, () -> original.call(delta, shouldRenderLevel, resourcesLoaded));
	}
}