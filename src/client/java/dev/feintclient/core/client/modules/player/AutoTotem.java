package dev.feintclient.core.client.modules.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ClickType;
import dev.feintclient.core.client.util.Inv;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.setting.NumberSetting;

public final class AutoTotem extends Module {
	private final dev.feintclient.core.setting.BoolSetting legit;
	private static final int OFFHAND = 45;
	private final NumberSetting delay;
	private int step = -1;
	private int slot = -1;
	private int cooldown;

	public AutoTotem() {
		super("Auto Totem", Category.PLAYER, "Moves a totem into your offhand when the current one pops.");
		legit = add(new dev.feintclient.core.setting.BoolSetting("Legit", false)
				.describe("Only works with your inventory open, at roughly six uneven clicks per second."));
		delay = add(new NumberSetting("Click delay", 2, 1, 10, 1, " t")
				.describe("Ticks between clicks."));
		hideWhenLegit(legit, delay);
		on(TickEvent.class, e -> tick());
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || !(player.containerMenu instanceof InventoryMenu) || cooldown-- > 0) {
			return;
		}
		if (legit.get() && (!dev.feintclient.core.client.util.LegitInv.inventoryOpen() || !dev.feintclient.core.client.util.LegitInv.ready())) {
			return;
		}
		if (step < 0) {
			if (!player.getOffhandItem().isEmpty() && Inv.pathContains(player.getOffhandItem(), "totem")) {
				return;
			}
			slot = Inv.findMain(s -> Inv.pathContains(s, "totem"));
			if (slot < 0) {
				slot = Inv.findHotbar(s -> Inv.pathContains(s, "totem"));
			}
			if (slot >= 0) {
				step = 0;
			}
			return;
		}
		if (step == 0) {
			Inv.click(slot, 0, ClickType.PICKUP);
			step = 1;
		} else if (step == 1) {
			Inv.click(OFFHAND, 0, ClickType.PICKUP);
			step = 2;
		} else {
			Inv.click(slot, 0, ClickType.PICKUP);
			step = -1;
			slot = -1;
		}
		dev.feintclient.core.client.util.LegitInv.clicked();
		cooldown = (int) Math.round(delay.get());
	}

	@Override
	protected void onDisable() {
		step = -1;
		slot = -1;
	}
}
