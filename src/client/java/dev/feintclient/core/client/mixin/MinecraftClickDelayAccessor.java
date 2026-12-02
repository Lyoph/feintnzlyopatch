package dev.feintclient.core.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Click cooldown fields the ported combat modules reset. Remapped on every version (reflection by name is not). */
@Mixin(Minecraft.class)
public interface MinecraftClickDelayAccessor {
	@Accessor("rightClickDelay")
	void feint$setRightClickDelay(int ticks);

	@Accessor("missTime")
	void feint$setMissTime(int ticks);
}
