package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int feint$leftPos();

	@Accessor("topPos")
	int feint$topPos();

	@Accessor("imageWidth")
	int feint$imageWidth();
}
