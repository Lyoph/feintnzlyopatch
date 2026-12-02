package dev.feintclient.core.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.gui.components.AbstractSelectionList$Entry")
public interface EntryGeometryAccessor {
	@Accessor("x")
	int feint$x();

	@Accessor("y")
	int feint$y();

	@Accessor("width")
	int feint$width();

	@Accessor("height")
	int feint$height();
}
