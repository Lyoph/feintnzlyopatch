package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Gui;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Gui.class)
public interface HudOverlayInvoker {
	@Invoker("renderTextureOverlay")
	void feintcore$renderTextureOverlay(GuiGraphics graphics, Identifier texture, float alpha);
}
