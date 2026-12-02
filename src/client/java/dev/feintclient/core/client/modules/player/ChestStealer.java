package dev.feintclient.core.client.modules.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import dev.feintclient.core.client.util.Inv;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.setting.NumberSetting;

public final class ChestStealer extends Module {
	private final dev.feintclient.core.setting.BoolSetting legit;
	private final NumberSetting delay;

	public ChestStealer() {
		super("Chest Stealer", Category.PLAYER, "Takes everything out of chests when you open them.");
		legit = add(new dev.feintclient.core.setting.BoolSetting("Legit", false)
				.describe("Waits a reaction delay after the chest opens, then takes items with uneven gaps, only while the chest is open."));
		delay = add(new NumberSetting("Click delay", 1, 0, 10, 1, " t")
				.describe("Ticks between clicks. 0 is instant; raise it if the server skips items."));
		hideWhenLegit(legit, delay);
		on(TickEvent.class, e -> tick());
	}

	private int cooldown;
	private int seenMenu = -1;

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || player.containerMenu == null || player.containerMenu instanceof InventoryMenu) {
			return;
		}
		if (cooldown-- > 0) {
			return;
		}
		if (legit.get()) {
			if (!dev.feintclient.core.client.util.LegitInv.containerOpen()) {
				return;
			}
			if (player.containerMenu.containerId != seenMenu) {
				seenMenu = player.containerMenu.containerId;
				dev.feintclient.core.client.util.LegitInv.clickedAfterLooking();
				return;
			}
			if (!dev.feintclient.core.client.util.LegitInv.ready()) {
				return;
			}
		}
		int containerSlots = player.containerMenu.slots.size() - 36;
		for (int i = 0; i < containerSlots; i++) {
			if (!player.containerMenu.slots.get(i).getItem().isEmpty()) {
				Inv.quickMove(i);
				dev.feintclient.core.client.util.LegitInv.clicked();
				cooldown = (int) Math.round(delay.get());
				return;
			}
		}
	}
}
