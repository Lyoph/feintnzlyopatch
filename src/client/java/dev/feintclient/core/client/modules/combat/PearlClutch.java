package dev.feintclient.core.client.modules.combat;

import java.util.Random;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.util.InventoryHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class PearlClutch extends SchemaModule {
	private final Minecraft mc = Minecraft.getInstance();
	private final Random rng = new Random();
	private PearlClutch.Phase phase = PearlClutch.Phase.IDLE;
	private long phaseStart = 0L;
	private int originalSlot = -1;

	public PearlClutch() {
		super("Pearl Clutch", "Combat");
	}

	@Override
	public void onEnable() {
		phase = PearlClutch.Phase.IDLE;
		if (mc.player != null && mc.level != null && mc.gameMode != null) {
			int pearlSlot = findPearlSlot(mc.player.getInventory());
			if (pearlSlot < 0) {
				disable();
			} else {
				originalSlot = InventoryHelper.getSelected(mc.player.getInventory());
				if (pearlSlot != originalSlot) {
					InventoryHelper.setSelected(mc.player.getInventory(), pearlSlot);
				}

				int swapLo = getSetting("Swap Delay_lo", 0);
				int swapHi = getSetting("Swap Delay_hi", 50);
				long delay = randomIn(swapLo, swapHi);
				if (delay <= 0L) {
					doThrow();
				} else {
					setPhase(PearlClutch.Phase.WAIT_THROW);
				}
			}
		} else {
			disable();
		}
	}

	@Override
	public void onDisable() {
		phase = PearlClutch.Phase.IDLE;
		originalSlot = -1;
	}

	@Override
	public void onTick() {
		if (isEnabled()) {
			if (mc.player == null) {
				disable();
			} else {
				long now = System.currentTimeMillis();
				switch (phase) {
					case WAIT_THROW:
						int lox = getSetting("Swap Delay_lo", 0);
						int hix = getSetting("Swap Delay_hi", 50);
						if (now - phaseStart >= randomIn(lox, hix)) {
							doThrow();
						}
						break;
					case WAIT_RESTORE:
						int lo = getSetting("Throw Delay_lo", 50);
						int hi = getSetting("Throw Delay_hi", 100);
						if (now - phaseStart >= randomIn(lo, hi)) {
							restoreSlot();
							disable();
						}
						break;
					case DONE:
						disable();
				}
			}
		}
	}

	private void doThrow() {
		if (mc.player != null && mc.gameMode != null) {
			mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
			if (getSetting("Anti Ghost", true)) {
				int sel = InventoryHelper.getSelected(mc.player.getInventory());
				mc.player.connection.send(new ServerboundSetCarriedItemPacket(sel));
			}

			boolean swapBack = getSetting("Swap Back", true);
			if (swapBack && originalSlot >= 0) {
				setPhase(PearlClutch.Phase.WAIT_RESTORE);
			} else if (getSetting("Auto Disable", true)) {
				phase = PearlClutch.Phase.DONE;
			}
		} else {
			disable();
		}
	}

	private void restoreSlot() {
		if (mc.player != null && originalSlot >= 0) {
			InventoryHelper.setSelected(mc.player.getInventory(), originalSlot);
		}

		originalSlot = -1;
	}

	private void disable() {
		if (getSetting("Auto Disable", true)) {
			setEnabled(false);
		}

		phase = PearlClutch.Phase.IDLE;
		originalSlot = -1;
	}

	private void setPhase(PearlClutch.Phase p) {
		phase = p;
		phaseStart = System.currentTimeMillis();
	}

	private int findPearlSlot(Inventory inv) {
		for (int slot = 0; slot < 9; slot++) {
			ItemStack stack = inv.getItem(slot);
			if (!stack.isEmpty() && stack.is(Items.ENDER_PEARL)) {
				return slot;
			}
		}

		return -1;
	}

	private int randomIn(int lo, int hi) {
		return hi <= lo ? lo : lo + rng.nextInt(hi - lo + 1);
	}

	private enum Phase {
		IDLE,
		WAIT_THROW,
		WAIT_RESTORE,
		DONE;
	}
}
