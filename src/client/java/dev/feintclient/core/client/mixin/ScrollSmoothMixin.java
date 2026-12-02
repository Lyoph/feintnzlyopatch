package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractScrollArea;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.feintclient.core.client.modules.client.MenuModule;

@Mixin(AbstractScrollArea.class)
public abstract class ScrollSmoothMixin {
	@Shadow
	private boolean scrolling;
	@Shadow
	protected abstract double scrollRate();
	@Unique
	private double feint$target;
	@Unique
	private boolean feint$hasTarget;
	@Unique
	private long feint$last;
	@Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
	private void feint$scroll(double mouseX, double mouseY, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir) {
		if (!MenuModule.smoothScrolling()) {
			return;
		}
		AbstractScrollArea area = (AbstractScrollArea) (Object) this;
		int max = area.maxScrollAmount();
		if (max <= 0) {
			return;
		}
		if (!feint$hasTarget) {
			feint$target = area.scrollAmount();
			feint$hasTarget = true;
		}
		feint$target = Math.max(0, Math.min(max, feint$target - scrollY * scrollRate()));
		feint$last = System.nanoTime();
		cir.setReturnValue(true);
	}
	@Inject(method = "renderScrollbar", at = @At("HEAD"))
	private void feint$glide(GuiGraphics g, int mouseX, int mouseY, CallbackInfo ci) {
		AbstractScrollArea area = (AbstractScrollArea) (Object) this;
		if (!MenuModule.smoothScrolling() || !feint$hasTarget) {
			return;
		}
		double current = area.scrollAmount();
		if (scrolling) {
			feint$target = current;
			return;
		}
		feint$target = Math.max(0, Math.min(area.maxScrollAmount(), feint$target));
		long now = System.nanoTime();
		float dt = feint$last == 0 ? 0 : Math.min(0.1f, (now - feint$last) / 1e9f);
		feint$last = now;
		double remaining = feint$target - current;
		if (Math.abs(remaining) < 0.25) {
			area.setScrollAmount(feint$target);
			return;
		}
		area.setScrollAmount(current + remaining * (1 - Math.exp(-18 * dt)));
	}
}
