package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.client.MenuModule;
import dev.feintclient.core.client.render.GlassWidgets;

@Mixin(AbstractSliderButton.class)
public abstract class SliderStyleMixin {
	@Shadow
	protected double value;

	@Shadow
	protected boolean canChangeValue;

	@org.spongepowered.asm.mixin.Unique
	private float feint$grab;
	@org.spongepowered.asm.mixin.Unique
	private float feint$warm;
	@org.spongepowered.asm.mixin.Unique
	private double feint$shown = -1;
	@org.spongepowered.asm.mixin.Unique
	private long feint$last;

	@Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
	private void feint$glassSlider(GuiGraphics g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (!MenuModule.glassWidgets()) {
			return;
		}
		AbstractSliderButton slider = (AbstractSliderButton) (Object) this;
		long now = System.nanoTime();
		float dt = feint$last == 0 ? 0 : Math.min(0.1f, (now - feint$last) / 1e9f);
		feint$last = now;
		feint$grab += ((canChangeValue ? 1 : 0) - feint$grab) * (1 - (float) Math.exp(-11 * dt));
		boolean over = mouseX >= slider.getX() && mouseX < slider.getX() + slider.getWidth()
				&& mouseY >= slider.getY() && mouseY < slider.getY() + slider.getHeight();
		feint$warm += ((over ? 1 : 0) - feint$warm) * (1 - (float) Math.exp(-14 * dt));
		if (feint$shown < 0) {
			feint$shown = value;
		}
		feint$shown += (value - feint$shown) * (1 - Math.exp(-26 * dt));
		if (Math.abs(value - feint$shown) < 0.0005) {
			feint$shown = value;
		}
		if (GlassWidgets.slider(g, slider.getX(), slider.getY(), slider.getWidth(), slider.getHeight(), feint$shown,
				feint$warm, feint$grab, slider.isActive(),
				Math.max(0, Math.min(1, slider.getAlpha())), slider.getMessage())) {
			ci.cancel();
		}
	}
}
