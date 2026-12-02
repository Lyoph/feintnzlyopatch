package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.hud.HudOverlay;

/** Lifts the chat above Feint's widgets in the bottom-left corner (coordinates, speed graph) so they never overlap. */
@Mixin(ChatComponent.class)
public class ChatLiftMixin {
	private static final String RENDER = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;IIIZZ)V";

	// The target's own arguments are taken in full rather than with MixinExtras @Local: the parameter-annotation
	// attribute @Local leaves crashes ZKM's saver (see FoliageVertexMixin).
	@Inject(method = RENDER, at = @At("HEAD"))
	private void feint$lift(GuiGraphics g, net.minecraft.client.gui.Font font, int a, int b, int c, boolean d,
			boolean e, CallbackInfo ci) {
		feint$lift(g);
	}

	@Inject(method = RENDER, at = @At("RETURN"))
	private void feint$drop(GuiGraphics g, net.minecraft.client.gui.Font font, int a, int b, int c, boolean d,
			boolean e, CallbackInfo ci) {
		g.pose().popMatrix();
	}

	private static void feint$lift(GuiGraphics g) {
		g.pose().pushMatrix();
		g.pose().translate(0, -HudOverlay.chatLift(g.guiHeight()));
	}
}
