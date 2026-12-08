package dev.feintclient.core.client.modules.combat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Optional;
import java.util.Random;
import dev.feintclient.core.client.event.AttackStartEvent;
import dev.feintclient.core.client.event.AttackEvents;
import dev.feintclient.core.client.util.Friends;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.util.InventoryHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

public class HitSwap extends SchemaModule {
	private static final double DEFAULT_DYNAMIC_THRESHOLD = -0.25;
	private HitSwap.Phase phase = HitSwap.Phase.IDLE;
	private long phaseStart = 0L;
	private int originalSlot = -1;
	private int maceSlot = -1;
	private LivingEntity slamTarget = null;
	private int slamTick = -1;
	private final Random rng = new Random();

	public HitSwap() {
		super("Hit Swap", "Combat");
		AttackEvents.register(this::onAttack);
	}

	@Override
	public void onEnable() {
		resetState(Minecraft.getInstance());
	}

	@Override
	public void onDisable() {
		resetState(Minecraft.getInstance());
	}

	private void resetState(Minecraft mc) {
		if (mc.player != null && originalSlot >= 0) {
			InventoryHelper.setSelected(mc.player.getInventory(), originalSlot);
		}

		phase = HitSwap.Phase.IDLE;
		phaseStart = 0L;
		originalSlot = -1;
		maceSlot = -1;
		slamTarget = null;
	}

	private void onAttack(AttackStartEvent event) {
		if (isEnabled()) {
			if (phase == HitSwap.Phase.IDLE) {
				Entity target = event.getTarget();
				if (target != null) {
					if (isTargetTypeAllowed(target)) {
						if (target instanceof LivingEntity living) {
							if (!Friends.isProtected(living)) {
								Minecraft mc = Minecraft.getInstance();
								if (mc.player != null) {
									if (!getSetting("Only Weapon", false) || isWeapon(mc.player)) {
										boolean doStunSlam = getSetting("Stun Slam", false) && isEntityShielding(living);
										boolean checkShield = !doStunSlam && getSetting("Check Shield", false);
										if (!checkShield || !isEntityShielding(living)) {
											originalSlot = InventoryHelper.getSelected(mc.player.getInventory());
											boolean wantDensity = wantsDensityMace(mc.player);
											maceSlot = findMaceSlot(mc.player.getInventory(), wantDensity);
											if (maceSlot >= 0) {
												if (doStunSlam) {
													int axeSlot = findAxeSlot(mc.player.getInventory());
													if (axeSlot < 0) {
														return;
													}

													slamTarget = living;
													slamTick = mc.player.tickCount;
													if (axeSlot != originalSlot) {
														InventoryHelper.setSelected(mc.player.getInventory(), axeSlot);
													}

													setPhase(HitSwap.Phase.SLAM_WAIT_TO_FIRE);
												} else {
													InventoryHelper.setSelected(mc.player.getInventory(), maceSlot);
													int swapLo = getSetting("Swap Delay_lo", 0);
													int swapHi = getSetting("Swap Delay_hi", 0);
													if (swapLo == 0 && swapHi == 0) {
														scheduleRestore();
													} else {
														setPhase(HitSwap.Phase.WAIT_SWAP);
													}
												}
											}
										}
									}
								}
							}
						}
					}
				}
			}
		}
	}

	@Override
	public void onTick() {
		if (isEnabled()) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) {
				long now = System.currentTimeMillis();
				switch (phase) {
					case WAIT_SWAP:
						int loxx = getSetting("Swap Delay_lo", 0);
						int hixx = getSetting("Swap Delay_hi", 0);
						if (now - phaseStart >= randomIn(loxx, hixx)) {
							scheduleRestore();
						}
						break;
					case WAIT_RESTORE:
						int lox = getSetting("Swap Back Delay_lo", 100);
						int hix = getSetting("Swap Back Delay_hi", 150);
						if (now - phaseStart >= randomIn(lox, hix)) {
							restoreSlot(mc);
						}
						break;
					case SLAM_WAIT_TO_FIRE:
						if (mc.player.tickCount > slamTick) {
							if (maceSlot >= 0) {
								InventoryHelper.setSelected(mc.player.getInventory(), maceSlot);
							}

							if (slamTarget != null && slamTarget.isAlive()) {
								fireAttack(mc, slamTarget);
							}

							slamTarget = null;
							boolean swapBack = getSetting("Swap Back", true);
							if (swapBack && originalSlot >= 0) {
								setPhase(HitSwap.Phase.SLAM_WAIT_RESTORE);
							} else {
								originalSlot = -1;
								phase = HitSwap.Phase.IDLE;
							}
						}
						break;
					case SLAM_WAIT_RESTORE:
						int lo = getSetting("Swap Back Delay_lo", 100);
						int hi = getSetting("Swap Back Delay_hi", 150);
						if (now - phaseStart >= randomIn(lo, hi)) {
							restoreSlot(mc);
						}
				}
			}
		}
	}

	private void setPhase(HitSwap.Phase p) {
		phase = p;
		phaseStart = System.currentTimeMillis();
	}

	private void scheduleRestore() {
		boolean swapBack = getSetting("Swap Back", true);
		if (swapBack && originalSlot >= 0) {
			setPhase(HitSwap.Phase.WAIT_RESTORE);
		} else {
			originalSlot = -1;
			phase = HitSwap.Phase.IDLE;
		}
	}

	private void restoreSlot(Minecraft mc) {
		if (originalSlot >= 0 && mc.player != null) {
			InventoryHelper.setSelected(mc.player.getInventory(), originalSlot);
			originalSlot = -1;
		}

		phase = HitSwap.Phase.IDLE;
	}

	private static void fireAttack(Minecraft mc, LivingEntity target) {
		if (mc.player != null) {
			mc.gameMode.attack(mc.player, target);
			dev.feintclient.core.client.compat.Players.swing(mc.player, InteractionHand.MAIN_HAND);
			mc.player.resetAttackStrengthTicker();
		}
	}

	private static boolean isEntityShielding(LivingEntity living) {
		if (living.isBlocking()) {
			return true;
		}

		if (!living.isUsingItem()) {
			return false;
		}

		ItemStack useItem = living.getUseItem();
		return !useItem.isEmpty() && useItem.is(Items.SHIELD) ? living.getTicksUsingItem() >= 5 : false;
	}

	private boolean wantsDensityMace(LocalPlayer player) {
		String mode = getSetting("Mode", "Breach");

		return switch (mode) {
			case "Density" -> true;
			case "Dynamic" -> {
				double velY = player.getDeltaMovement().y;
				double threshold = getSetting("Dynamic Threshold", -0.25);
				yield velY < threshold;
			}
			default -> false;
		};
	}

	private int findMaceSlot(Inventory inv, boolean wantDensity) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return -1;
		}

		String mode = getSetting("Mode", "Breach");
		if ("Any".equals(mode)) {
			for (int slot = 0; slot < 9; slot++) {
				ItemStack stack = inv.getItem(slot);
				if (!stack.isEmpty() && stack.is(Items.MACE)) {
					return slot;
				}
			}

			return -1;
		} else {
			Registry<Enchantment> registry;
			try {
				registry = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			} catch (Exception e) {
				return -1;
			}

			Holder<Enchantment> targetEnchant = resolveEnchant(registry, wantDensity);
			int fallback = -1;

			for (int slot = 0; slot < 9; slot++) {
				ItemStack stack = inv.getItem(slot);
				if (!stack.isEmpty() && stack.is(Items.MACE)) {
					if (targetEnchant != null && EnchantmentHelper.getItemEnchantmentLevel(targetEnchant, stack) > 0) {
						return slot;
					}

					if (fallback < 0) {
						fallback = slot;
					}
				}
			}

			return fallback;
		}
	}

	private static int findAxeSlot(Inventory inv) {
		for (int slot = 0; slot < 9; slot++) {
			ItemStack stack = inv.getItem(slot);
			if (!stack.isEmpty() && stack.is(ItemTags.AXES)) {
				return slot;
			}
		}

		return -1;
	}

	private static Holder<Enchantment> resolveEnchant(Registry<Enchantment> registry, boolean density) {
		try {
			Optional<? extends Holder<Enchantment>> opt = density ? registry.get(Enchantments.DENSITY) : registry.get(Enchantments.BREACH);
			return (Holder<Enchantment>)opt.orElse(null);
		} catch (Exception e) {
			return null;
		}
	}

	private static boolean isWeapon(LocalPlayer player) {
		ItemStack stack = player.getMainHandItem();
		return stack.isEmpty()
			? false
			: stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.MACE_ENCHANTABLE) || stack.getItem() instanceof TridentItem;
	}

	private boolean isTargetTypeAllowed(Entity entity) {
		boolean players = isTargeting("Players");
		boolean mobs = isTargeting("Mobs");
		boolean entities = isTargeting("Entities");
		if (entity instanceof Player) {
			return players;
		} else if (entity instanceof Mob) {
			return mobs;
		} else {
			return entity instanceof LivingEntity ? entities : entities;
		}
	}

	private boolean isTargeting(String category) {
		java.util.List<?> on = getSetting("Targets", java.util.List.of("Players", "Mobs", "Entities"));
		return on.contains(category);
	}


	private int randomIn(int lo, int hi) {
		return hi <= lo ? lo : lo + rng.nextInt(hi - lo + 1);
	}

	private enum Phase {
		IDLE,
		WAIT_SWAP,
		WAIT_RESTORE,
		SLAM_WAIT_TO_FIRE,
		SLAM_WAIT_RESTORE;
	}
}
