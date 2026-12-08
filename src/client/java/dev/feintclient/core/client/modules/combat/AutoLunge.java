package dev.feintclient.core.client.modules.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import dev.feintclient.core.client.event.FrameEvents;
import dev.feintclient.core.client.input.BindStrings;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.util.AccessorCompat;
import dev.feintclient.core.client.util.InventoryHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public class AutoLunge extends SchemaModule {
	private static final ResourceKey<Enchantment> LUNGE_KEY = ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace("lunge"));
	private AutoLunge.Phase phase = AutoLunge.Phase.IDLE;
	private long phaseStart = 0L;
	private long phaseDelay = 0L;
	private int originalSlot = -1;
	private boolean bindWasDown = false;
	private boolean looping = false;
	private int grimRestoreSlot = -1;
	private int grimSpearSlot = -1;
	private boolean grimPending = false;
	private boolean grimHeld = false;
	private long lastGrimFire = 0L;
	private long grimInterval = 50L;
	private final Random random = new Random();
	private int grimPresses = 0;
	private int normalPresses = 0;
	private float grimTicker = 100.0F;
	private float lastScale = 1.0F;
	private final Map<Item, Float> spearDelay = new HashMap<>();
	private int heldSlotLast = -1;
	private int heldSlotTicks = 0;
	private long grimQueuedAt = 0L;
	private static final long GRIM_QUEUE_TIMEOUT_MS = 2500L;
	private static final float UNKNOWN_SPEAR_DELAY = 20.0F;

	public AutoLunge() {
		super("Auto Lunge", "combat");
		FrameEvents.register(this::onFrame);
	}

	@Override
	public void onEnable() {
		phase = AutoLunge.Phase.IDLE;
		phaseStart = 0L;
		originalSlot = -1;
		bindWasDown = false;
		looping = false;
	}

	@Override
	public void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		restoreGrimSlot(mc);
		if (mc.player != null && originalSlot != -1) {
			InventoryHelper.setSelected(mc.player.getInventory(), originalSlot);
		}

		phase = AutoLunge.Phase.IDLE;
		originalSlot = -1;
		bindWasDown = false;
		looping = false;
	}

	private void onFrame() {
		Minecraft mc = Minecraft.getInstance();
		if (isEnabled()) {
			if (mc.player != null && mc.level != null) {
				if (mc.screen == null) {
					LocalPlayer player = mc.player;
					long now = System.currentTimeMillis();
					if (phase == AutoLunge.Phase.IDLE && "Grim".equals(getSetting("Mode", "Normal"))) {
						pollGrimBind(mc);
					} else {
						if (phase != AutoLunge.Phase.IDLE && !getSetting("Bind Hold Loop", false)) {
							boolean down = isBindDown(mc, getSetting("Lunge Bind", "NONE"));
							if (down && !bindWasDown) {
								normalPresses = Math.min(normalPresses + 1, 8);
							}

							bindWasDown = down;
						}

						if (phase == AutoLunge.Phase.SWAP_BACK_WAITING) {
							boolean clickConsumed = AccessorCompat.getClickCount(mc.options.keyAttack) == 0;
							boolean elapsed = now - phaseStart >= phaseDelay;
							boolean timedOut = now - phaseStart >= phaseDelay + 500L;
							if (clickConsumed && elapsed || timedOut) {
								if (originalSlot != -1) {
									InventoryHelper.setSelected(player.getInventory(), originalSlot);
									originalSlot = -1;
								}

								phase = AutoLunge.Phase.IDLE;
								looping = true;
								phaseStart = now;
							}
						} else if (phase == AutoLunge.Phase.HOLD_LOOP_WAITING) {
							String hlBind = getSetting("Lunge Bind", "NONE");
							if (!isBindDown(mc, hlBind)) {
								phase = AutoLunge.Phase.IDLE;
								looping = false;
							} else {
								if (now - phaseStart >= phaseDelay) {
									if (player.getAttackStrengthScale(0.0F) >= cooldownThreshold()) {
										executeLunge(mc, player);
									} else {
										phase = AutoLunge.Phase.IDLE;
										looping = false;
									}
								}
							}
						} else if (phase == AutoLunge.Phase.SWAP_WAITING) {
							if (now - phaseStart >= phaseDelay) {
								executeLunge(mc, player);
							}
						} else {
							String bind = getSetting("Lunge Bind", "NONE");
							boolean bindDown = isBindDown(mc, bind);
							boolean holdLoop = getSetting("Bind Hold Loop", false);
							if (holdLoop) {
								if (!bindDown) {
									bindWasDown = false;
									looping = false;
									return;
								}

								looping = true;
								triggerLunge(mc, player, now);
							} else {
								boolean risingEdge = bindDown && !bindWasDown;
								bindWasDown = bindDown;
								if (!risingEdge) {
									if (normalPresses <= 0) {
										return;
									}

									normalPresses--;
								}

								triggerLunge(mc, player, now);
							}
						}
					}
				}
			}
		}
	}

	private void pollGrimBind(Minecraft mc) {
		boolean bindDown = isBindDown(mc, getSetting("Lunge Bind", "NONE"));
		boolean holdLoop = getSetting("Bind Hold Loop", false);
		if (holdLoop) {
			grimHeld = bindDown;
			if (!bindDown) {
				bindWasDown = false;
			}
		} else {
			if (bindDown && !bindWasDown) {
				grimPresses = Math.min(grimPresses + 1, 8);
			}

			bindWasDown = bindDown;
		}
	}

	@Override
	public void onTick() {
		Minecraft mc = Minecraft.getInstance();
		boolean grim = isEnabled() && "Grim".equals(getSetting("Mode", "Normal"));
		LocalPlayer player = mc.player;
		if (player != null) {
			trackCharge(player);
		}

		boolean fired = false;
		if (grim && player != null && mc.level != null && mc.screen == null) {
			long now = System.currentTimeMillis();
			boolean holdLoop = getSetting("Bind Hold Loop", false);
			if (holdLoop) {
				if (grimHeld && grimQueuedAt == 0L && now - lastGrimFire >= grimInterval) {
					grimQueuedAt = now;
				}

				if (!grimHeld) {
					grimQueuedAt = 0L;
				}
			} else if (grimPresses > 0 && grimQueuedAt == 0L) {
				grimPresses--;
				grimQueuedAt = now;
			}

			if (grimQueuedAt != 0L) {
				if (now - grimQueuedAt > 2500L) {
					grimQueuedAt = 0L;
				} else if (grimReady(player)) {
					grimQueuedAt = 0L;
					lastGrimFire = now;
					grimInterval = Math.max(50, randomDelay(getSetting("Hold Loop Delay_lo", 0), getSetting("Hold Loop Delay_hi", 100)));
					fired = sendGrimLunge(mc, player);
				}
			}
		} else {
			grimPending = false;
			grimPresses = 0;
			grimQueuedAt = 0L;
			if (!grim) {
				grimHeld = false;
			}
		}

		if (grimRestoreSlot != -1 && !fired) {
			restoreGrimSlot(mc);
		}
	}

	private void trackCharge(LocalPlayer player) {
		float scale = player.getAttackStrengthScale(0.0F);
		float delayNow = Math.max(1.0F, player.getCurrentItemAttackStrengthDelay());
		if (scale + 1.0E-4F < lastScale) {
			grimTicker = scale * delayNow;
		} else if (scale < 0.999F) {
			grimTicker = scale * delayNow;
		} else {
			grimTicker++;
		}

		lastScale = scale;
		int sel = InventoryHelper.getSelected(player.getInventory());
		heldSlotTicks = sel == heldSlotLast ? heldSlotTicks + 1 : 0;
		heldSlotLast = sel;
		ItemStack held = player.getInventory().getItem(sel);
		if (heldSlotTicks >= 1 && !held.isEmpty() && getLungeLevel(held, player) > 0) {
			spearDelay.put(held.getItem(), delayNow);
		}
	}

	private boolean grimReady(LocalPlayer player) {
		if (!player.isInWater() && !player.isFallFlying() && !player.isPassenger()) {
			int slot = findBestSpearSlot(player);
			if (slot < 0) {
				return false;
			}

			Float d = spearDelay.get(player.getInventory().getItem(slot).getItem());
			float delay = d != null ? d : 20.0F;
			float charge = Math.clamp(getSetting("Charge %", 95).intValue(), 1, 100) / 100.0F;
			return grimTicker >= delay * charge + 1.0F;
		} else {
			return false;
		}
	}

	private boolean sendGrimLunge(Minecraft mc, LocalPlayer player) {
		int spearSlot = findBestSpearSlot(player);
		if (spearSlot < 0) {
			return false;
		}

		Inventory inv = player.getInventory();
		int selected = InventoryHelper.getSelected(inv);
		int home = grimRestoreSlot != -1 ? grimRestoreSlot : selected;
		boolean swapBack = getSetting("Swap Back", true);
		if (spearSlot != selected) {
			InventoryHelper.setSelected(inv, spearSlot);
			syncCarriedItem(mc, spearSlot);
		}

		int stabs = Math.clamp(getSetting("Stabs Per Swap", 1).intValue(), 1, 100);

		for (int i = 0; i < stabs; i++) {
			player.connection.send(new ServerboundPlayerActionPacket(Action.STAB, BlockPos.ZERO, Direction.DOWN));
			dev.feintclient.core.client.compat.Players.swing(player, InteractionHand.MAIN_HAND);
		}

		player.resetAttackStrengthTicker();
		grimTicker = 0.0F;
		lastScale = 0.0F;
		if (spearSlot != home && swapBack) {
			grimRestoreSlot = home;
			grimSpearSlot = spearSlot;
		} else {
			grimRestoreSlot = -1;
		}

		return true;
	}

	private void syncCarriedItem(Minecraft mc, int slot) {
		if (mc.gameMode != null) {
			try {
				AccessorCompat.ensureHasSentCarriedItem(mc.gameMode);
				return;
			} catch (Throwable ignored) {
			}
		}

		mc.player.connection.send(new ServerboundSetCarriedItemPacket(slot));
	}

	private void restoreGrimSlot(Minecraft mc) {
		int slot = grimRestoreSlot;
		grimRestoreSlot = -1;
		if (slot >= 0 && mc.player != null) {
			Inventory inv = mc.player.getInventory();
			int selected = InventoryHelper.getSelected(inv);
			if (selected == grimSpearSlot && selected != slot) {
				InventoryHelper.setSelected(inv, slot);
				syncCarriedItem(mc, slot);
			}
		}
	}

	private float cooldownThreshold() {
		int pct = getSetting("Cooldown %", 85);
		return Math.clamp(pct, 0, 100) / 100.0F;
	}

	private void triggerLunge(Minecraft mc, LocalPlayer player, long now) {
		int spearSlot = findBestSpearSlot(player);
		if (spearSlot >= 0) {
			boolean holdLoop = getSetting("Bind Hold Loop", false);
			if (holdLoop && looping) {
				if (player.getAttackStrengthScale(0.0F) >= cooldownThreshold() && phase == AutoLunge.Phase.IDLE) {
					originalSlot = InventoryHelper.getSelected(player.getInventory());
					phase = AutoLunge.Phase.HOLD_LOOP_WAITING;
					phaseStart = now;
					phaseDelay = randomDelay(getSetting("Hold Loop Delay_lo", 0), getSetting("Hold Loop Delay_hi", 100));
				}
			} else if (!(player.getAttackStrengthScale(0.0F) < cooldownThreshold())) {
				originalSlot = InventoryHelper.getSelected(player.getInventory());
				long sd = randomDelay(getSetting("Swap Delay_lo", 0), getSetting("Swap Delay_hi", 0));
				if (sd == 0L) {
					executeLunge(mc, player);
				} else {
					phase = AutoLunge.Phase.SWAP_WAITING;
					phaseStart = now;
					phaseDelay = sd;
				}
			}
		}
	}

	private void executeLunge(Minecraft mc, LocalPlayer player) {
		Inventory inv = player.getInventory();
		boolean swapBack = getSetting("Swap Back", true);
		int spearSlot = findBestSpearSlot(player);
		if (spearSlot < 0) {
			if (originalSlot != -1) {
				InventoryHelper.setSelected(inv, originalSlot);
				originalSlot = -1;
			}

			phase = AutoLunge.Phase.IDLE;
			looping = false;
		} else {
			InventoryHelper.setSelected(inv, spearSlot);
			AccessorCompat.addClick(mc.options.keyAttack);
			if (swapBack && originalSlot != -1 && originalSlot != spearSlot) {
				phase = AutoLunge.Phase.SWAP_BACK_WAITING;
				phaseStart = System.currentTimeMillis();
				phaseDelay = randomDelay(getSetting("Swap Back Delay_lo", 100), getSetting("Swap Back Delay_hi", 100));
			} else {
				originalSlot = -1;
				phase = AutoLunge.Phase.IDLE;
				looping = true;
				phaseStart = System.currentTimeMillis();
			}
		}
	}

	private int findBestSpearSlot(LocalPlayer player) {
		Inventory inv = player.getInventory();
		int bestSlot = -1;
		int bestLevel = 0;

		for (int slot = 0; slot < 9; slot++) {
			ItemStack stack = inv.getItem(slot);
			if (!stack.isEmpty()) {
				int level = getLungeLevel(stack, player);
				if (level > bestLevel) {
					bestLevel = level;
					bestSlot = slot;
				}
			}
		}

		return bestSlot;
	}

	private int getLungeLevel(ItemStack stack, LocalPlayer player) {
		try {
			RegistryAccess registryAccess = player.level().registryAccess();
			Registry<Enchantment> enchantRegistry = registryAccess.lookupOrThrow(Registries.ENCHANTMENT);
			Optional<Reference<Enchantment>> holderOpt = enchantRegistry.get(LUNGE_KEY);
			if (holderOpt.isEmpty()) {
				return 0;
			}

			Holder<Enchantment> holder = (Holder<Enchantment>)holderOpt.get();
			ItemEnchantments enchantments = (ItemEnchantments)stack.get(DataComponents.ENCHANTMENTS);
			return enchantments == null ? 0 : enchantments.getLevel(holder);
		} catch (Exception e) {
			return 0;
		}
	}

	private static boolean isBindDown(Minecraft mc, String name) {
		return dev.feintclient.core.client.input.BindStrings.isDown(name);
	}

	private int randomDelay(int low, int high) {
		return high <= low ? low : low + random.nextInt(high - low + 1);
	}

	private enum Phase {
		IDLE,
		HOLD_LOOP_WAITING,
		SWAP_WAITING,
		SWAP_BACK_WAITING;
	}
}
