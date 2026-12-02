package dev.feintclient.core.client.modules.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import dev.feintclient.core.client.util.Inv;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.setting.BoolSetting;
import dev.feintclient.core.setting.NumberSetting;

public final class Refill extends Module {
	private final dev.feintclient.core.setting.BoolSetting legit;
	private final NumberSetting delay;
	private final BoolSetting pearls;
	private final BoolSetting potions;
	private final BoolSetting food;
	private int cooldown;

	public Refill() {
		super("Refill", Category.PLAYER, "Refills pearls, potions and food from your inventory into empty hotbar slots.");
		legit = add(new dev.feintclient.core.setting.BoolSetting("Legit", false)
				.describe("Only works with your inventory open, at roughly six uneven clicks per second."));
		delay = add(new NumberSetting("Delay", 5, 1, 40, 1, " t")
				.describe("Ticks between clicks."));
		group();
		pearls = add(new BoolSetting("Pearls", true).describe("Restock ender pearls."));
		potions = add(new BoolSetting("Potions", true).describe("Restock splash potions."));
		food = add(new BoolSetting("Food", true).describe("Restock golden apples and food."));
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
		if (tryRefill(player, "ender_pearl", pearls.get())) {
			return;
		}
		if (tryRefill(player, "splash_potion", potions.get())) {
			return;
		}
		if (food.get()) {
			tryRefill(player, "golden_apple", true);
		}
	}

	private boolean tryRefill(LocalPlayer player, String kind, boolean on) {
		if (!on) {
			return false;
		}
		if (Inv.findHotbar(s -> Inv.pathContains(s, kind)) >= 0) {
			return false;
		}
		int found = Inv.findMain(s -> Inv.pathContains(s, kind) && !s.isEmpty());
		if (found < 0) {
			return false;
		}
		ItemStack moving = player.containerMenu.slots.get(found).getItem();
		Inv.quickMove(found);
		dev.feintclient.core.client.util.LegitInv.clicked();
		cooldown = (int) Math.round(delay.get()) + (moving.getCount() > 1 ? 0 : 0);
		return true;
	}
}
