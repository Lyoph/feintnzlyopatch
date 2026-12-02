package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import dev.feintclient.core.client.modules.client.MenuModule;
import dev.feintclient.core.client.render.GlassWidgets;

/**
 * Tabs get the glass treatment, and the selection eases in rather than snapping, so switching tabs reads as the
 * highlight flowing across the bar. Only the background sprite is replaced; the label and underline stay vanilla.
 */
@Mixin(net.minecraft.client.gui.components.TabButton.class)
public abstract class TabStyleMixin {
	private static final String RENDER = "renderWidget";

	@Unique
	private float feint$selected;
	@Unique
	private float feint$hover;
	@Unique
	private long feint$last;

	@Redirect(method = RENDER,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void feint$glassTab(GuiGraphics g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		var tab = (net.minecraft.client.gui.components.TabButton) (Object) this;
		if (!MenuModule.glassWidgets()) {
			g.blitSprite(pipeline, sprite, x, y, w, h);
			return;
		}
		long now = System.nanoTime();
		float dt = feint$last == 0 ? 0 : Math.min(0.1f, (now - feint$last) / 1e9f);
		feint$last = now;
		feint$selected += ((tab.isSelected() ? 1 : 0) - feint$selected) * Math.min(1, dt * 4.5f);
		feint$hover += ((tab.isHoveredOrFocused() ? 1 : 0) - feint$hover) * Math.min(1, dt * 9);
		if (!GlassWidgets.tab(g, x, y, w, h, feint$selected, feint$hover, Math.max(0, Math.min(1, tab.getAlpha())))) {
			g.blitSprite(pipeline, sprite, x, y, w, h);
		}
	}
}
