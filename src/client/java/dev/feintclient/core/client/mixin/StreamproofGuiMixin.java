package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import dev.feintclient.core.client.render.streamproof.StreamproofRenderer;

@Mixin(Gui.class)
public abstract class StreamproofGuiMixin {
	@WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;renderWithTooltipAndSubtitles(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	private boolean feint$screen(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		return !StreamproofRenderer.hiddenScreen(screen);
	}
}
