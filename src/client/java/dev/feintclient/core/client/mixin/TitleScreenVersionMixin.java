package dev.feintclient.core.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.FeintCoreClient;

/** The client's version, small and faint in the bottom right of Minecraft's own title screen, just above the credits. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenVersionMixin {
	// The GUI methods were render before 26.1.
	private static final String RENDER = "render";

	@Inject(method = RENDER, at = @At("TAIL"))
	private void feint$version(GuiGraphics g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		var font = Minecraft.getInstance().font;
		String label = FeintCoreClient.versionLabel();
		float scale = 0.5f;
		g.pose().pushMatrix();
		g.pose().translate(g.guiWidth() - 2 - font.width(label) * scale, g.guiHeight() - 10 - font.lineHeight * scale - 1);
		g.pose().scale(scale, scale);
		g.drawString(font, label, 0, 0, 0x80FFFFFF, false);
		g.pose().popMatrix();
	}
}
