package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.client.MenuModule;
import dev.feintclient.core.client.render.GlassWidgets;

@Mixin(AbstractSelectionList.class)
public abstract class ListStyleMixin {
	@Inject(method = "renderListBackground", at = @At("HEAD"), cancellable = true)
	private void feint$listBackground(GuiGraphics g, CallbackInfo ci) {
		if (!MenuModule.glassWidgets()) {
			return;
		}
		AbstractSelectionList<?> list = (AbstractSelectionList<?>) (Object) this;
		GlassWidgets.listBackground(g, list.getX(), list.getY(), list.getRight(), list.getBottom());
		ci.cancel();
	}
}
