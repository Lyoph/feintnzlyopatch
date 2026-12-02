package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Gui.class)
public interface GuiStateAccessor {
	@Accessor("guiRenderState")
	GuiRenderState feintcore$state();

	@Mutable
	@Accessor("guiRenderState")
	void feintcore$setState(GuiRenderState state);
}
