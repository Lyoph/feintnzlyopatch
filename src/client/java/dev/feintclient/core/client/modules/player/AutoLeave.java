package dev.feintclient.core.client.modules.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.setting.NumberSetting;

public final class AutoLeave extends Module {
	private final NumberSetting health;

	public AutoLeave() {
		super("Auto Leave", Category.PLAYER, "Disconnects when your health is critically low.");
		health = add(new NumberSetting("Health", 4, 1, 19, 1, " hp")
				.describe("Disconnect at or below this health."));
		on(TickEvent.class, e -> tick());
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player != null && player.getHealth() <= health.get()) {
			AutoReconnect.leftOnPurpose();
			mc.disconnectFromWorld(Component.literal("Feint Client Auto Leave"));
		}
	}
}
