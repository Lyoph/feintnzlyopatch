package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.Spoof;

@Mixin(Gui.class)
public abstract class SidebarSpoofMixin {
	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"))
	private void feint$enter(GuiGraphics graphics, Objective objective, CallbackInfo ci) {
		Spoof.enterSidebar();
	}

	@Inject(method = "displayScoreboardSidebar", at = @At("RETURN"))
	private void feint$leave(GuiGraphics graphics, Objective objective, CallbackInfo ci) {
		Spoof.leaveSidebar();
	}
}
