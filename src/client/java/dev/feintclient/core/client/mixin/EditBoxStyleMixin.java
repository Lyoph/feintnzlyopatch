package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import dev.feintclient.core.client.modules.client.MenuModule;
import dev.feintclient.core.client.render.GlassWidgets;

@Mixin(EditBox.class)
public abstract class EditBoxStyleMixin {
	@Redirect(method = "renderWidget",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void feint$glassField(GuiGraphics g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		EditBox box = (EditBox) (Object) this;
		if (!MenuModule.glassWidgets()
				|| !GlassWidgets.textField(g, x, y, w, h, box.isFocused(), box.isActive(), Math.max(0, Math.min(1, box.getAlpha())))) {
			g.blitSprite(pipeline, sprite, x, y, w, h);
		}
	}
}
