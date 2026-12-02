package dev.feintclient.core.client.modules.player;

import net.minecraft.client.Minecraft;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;

public final class AutoWalk extends Module {
	public AutoWalk() {
		super("Auto Walk", Category.PLAYER, "Walks forward automatically.");
		on(TickEvent.class, e -> {
			if (Minecraft.getInstance().player != null) {
				Minecraft.getInstance().options.keyUp.setDown(true);
			}
		});
	}

	@Override
	protected void onDisable() {
		Minecraft.getInstance().options.keyUp.setDown(false);
	}
}
