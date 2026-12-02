package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.render.GlassButtons;

@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin {
	@Inject(method = "renderWidget", at = @At("HEAD"))
	private void feint$pointer(GuiGraphics g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		GlassButtons.mouse(mouseX, mouseY);
	}

	@Inject(method = "renderDefaultSprite", at = @At("HEAD"), cancellable = true)
	private void feint$glassSprite(GuiGraphics g, CallbackInfo ci) {
		if (GlassButtons.draw((AbstractButton) (Object) this, g)) {
			ci.cancel();
		}
	}

	@Inject(method = "onClick", at = @At("HEAD"))
	private void feint$splash(MouseButtonEvent event, boolean doubleClick, CallbackInfo ci) {
		GlassButtons.clicked((AbstractButton) (Object) this);
	}
}
