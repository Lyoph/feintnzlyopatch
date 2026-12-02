package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import dev.feintclient.core.FeintCore;
import dev.feintclient.core.client.render.Fonts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

@Mixin(FontTexture.class)
public abstract class FontTextureSmoothMixin extends AbstractTexture {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void feint$smooth(Supplier<String> label, GlyphRenderTypes renderTypes, boolean colored, CallbackInfo ci) {
		String name = label.get();
		if (name != null && name.startsWith(FeintCore.MOD_ID + ":")) {
			Fonts.smooth(textureView);
		}
	}
}
