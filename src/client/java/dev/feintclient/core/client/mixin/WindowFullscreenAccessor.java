package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether the window was made with exclusive fullscreen (read once at startup; off means vanilla's borderless fullscreen). */
@Mixin(Window.class)
public interface WindowFullscreenAccessor {
	// 1.21.11 has only exclusive fullscreen: being fullscreen there is being exclusive.
	@Accessor("fullscreen")
	boolean feintcore$exclusiveFullscreen();

	/** Streamproof switches it off: its overlay cannot show over exclusive fullscreen, only over borderless. */
	@Mutable
	@Accessor("fullscreen")
	void feintcore$setExclusiveFullscreen(boolean exclusive);
}
