package dev.feintclient.core.client.modules.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.setting.NumberSetting;

public final class AutoRespawn extends Module {
	private final dev.feintclient.core.setting.BoolSetting legit;
	private final NumberSetting delay;
	private int deadTicks;

	public AutoRespawn() {
		super("Auto Respawn", Category.PLAYER, "Respawns automatically when you die.");
		legit = add(new dev.feintclient.core.setting.BoolSetting("Legit", false)
				.describe("Waits a random one to three seconds before respawning."));
		delay = add(new NumberSetting("Delay", 20, 0, 100, 1, " t")
				.describe("Ticks to wait before respawning."));
		on(TickEvent.class, e -> tick());
	}

	private int legitWait = -1;

	private void tick() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			deadTicks = 0;
			return;
		}
		if (!player.isDeadOrDying()) {
			deadTicks = 0;
			legitWait = -1;
			return;
		}
		if (legit.get() && legitWait < 0) {
			legitWait = Math.max((int) Math.round(delay.get()), dev.feintclient.core.client.util.Human.ticks(20, 60));
		}
		if (++deadTicks >= (legit.get() ? legitWait : delay.get())) {
			legitWait = -1;
			player.respawn();
			deadTicks = 0;
		}
	}
}
