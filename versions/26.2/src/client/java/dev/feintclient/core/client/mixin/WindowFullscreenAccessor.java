package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Streamproof: whether fullscreen is exclusive (which takes the screen from the overlay), and switching it off. */
@Mixin(Window.class)
public interface WindowFullscreenAccessor {
	@Accessor("exclusiveFullscreen")
	boolean feintcore$exclusiveFullscreen();

	@Mutable
	@Accessor("exclusiveFullscreen")
	void feintcore$setExclusiveFullscreen(boolean exclusive);
}