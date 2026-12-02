package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.client.MenuModule;
import dev.feintclient.core.client.render.GoldPanel;

@Mixin(TooltipRenderUtil.class)
public abstract class TooltipStyleMixin {
	private static long feint$born;
	private static int feint$lastX = Integer.MIN_VALUE;
	private static int feint$lastY;
	private static long feint$lastFrame;

	@Inject(method = "renderTooltipBackground", at = @At("HEAD"), cancellable = true)
	private static void feint$goldTooltip(GuiGraphics g, int x, int y, int width, int height, Identifier sprite, CallbackInfo ci) {
		if (!MenuModule.styledTooltips()) {
			return;
		}
		long now = System.nanoTime();
		if (feint$lastX == Integer.MIN_VALUE || now - feint$lastFrame > 120_000_000L
				|| Math.abs(x - feint$lastX) > 120 || Math.abs(y - feint$lastY) > 90) {
			feint$born = now;
		}
		feint$lastFrame = now;
		feint$lastX = x;
		feint$lastY = y;
		float age = (float) ((System.nanoTime() - feint$born) / 1e9);
		float t = Math.min(1, age / 0.38f);
		float ease = 1 - (1 - t) * (1 - t) * (1 - t);
		float swell = t >= 1 ? 1
				: 1 - 0.18f * (1 - ease) + 0.10f * (float) Math.sin(ease * Math.PI * 1.6) * (1 - ease);
		float alpha = Math.min(1, 0.25f + ease);
		int cx = x + width / 2;
		int cy = y + height / 2;
		int hw = Math.round((width / 2f + 3) * swell);
		int hh = Math.round((height / 2f + 3) * swell);
		GoldPanel.draw(g, cx - hw, cy - hh, cx + hw, cy + hh, alpha);
		ci.cancel();
	}
}
