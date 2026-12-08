package dev.feintclient.core.client.modules.combat;

import java.lang.reflect.Field;
import java.util.SplittableRandom;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.modules.SchemaModules;
import dev.feintclient.core.client.util.AccessorCompat;
import dev.feintclient.core.client.util.InventoryHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public class AutoHitCrystal extends SchemaModule {
	private AutoHitCrystal.Stage stage = AutoHitCrystal.Stage.NONE;
	private long stageReadyAt = 0L;
	private long placeReadyAt = 0L;
	private long breakReadyAt = 0L;
	private boolean placedObsidian = false;
	private BlockPos expectedPlacementPos = null;
	private BlockPos clickTargetPos = null;
	private int savedSlot = -1;
	private int lastAttackedCrystalId = -1;
	private final SplittableRandom rng = new SplittableRandom();
	private static final Field RIGHT_CLICK_DELAY_FIELD = resolveRightClickDelayField();

	private static Field resolveRightClickDelayField() {
		try {
			Field f = dev.feintclient.core.client.util.AccessorCompat.noField();
			f.setAccessible(true);
			return f;
		} catch (NoSuchFieldException e) {
			return null;
		}
	}

	public AutoHitCrystal() {
		super("Auto Hit Crystal", "Combat");
	}

	@Override
	public void onDisable() {
		restoreSlotNow(Minecraft.getInstance());
		resetState();
	}

	@Override
	public void onTick() {
		Minecraft mc = Minecraft.getInstance();
		if (isEnabled()) {
			if (mc.player != null && mc.level != null && mc.gameMode != null) {
				if (mc.screen == null) {
					if (!mc.player.isUsingItem()) {
						long now = System.currentTimeMillis();
						boolean rmbDown = mc.options.keyUse.isDown();
						if (!rmbDown && stage != AutoHitCrystal.Stage.NONE) {
							restoreSlotNow(mc);
							resetState();
						} else if (rmbDown) {
							int guard = 0;

							AutoHitCrystal.Stage prev;
							do {
								prev = stage;
								switch (stage) {
									case NONE:
										tickNone(mc, now);
										break;
									case SWITCH_OBSIDIAN:
										tickSwitchObsidian(mc, now);
										break;
									case PLACE_OBSIDIAN:
										tickPlaceObsidian(mc, now);
										break;
									case SWITCH_CRYSTAL:
										tickSwitchCrystal(mc, now);
										break;
									case DONE:
										tickDone(mc, now);
								}
							} while (
								stage != prev
									&& stage != AutoHitCrystal.Stage.NONE
									&& stage != AutoHitCrystal.Stage.DONE
									&& now >= stageReadyAt
									&& ++guard < 10
							);
						}
					}
				}
			}
		}
	}

	private void tickNone(Minecraft mc, long now) {
		if (workWithAllows(mc)) {
			if (canActivate(mc)) {
				activate(mc, now);
			}
		}
	}

	private boolean canActivate(Minecraft mc) {
		if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof EndCrystal) {
			return hasCrystalInHotbar(mc);
		} else if (mc.hitResult instanceof BlockHitResult blockHit) {
			BlockPos pos = blockHit.getBlockPos();
			BlockState state = mc.level.getBlockState(pos);
			if (state.isAir()) {
				return false;
			} else if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK)) {
				return hasCrystalInHotbar(mc);
			} else if (hasObsidianInHotbar(mc) && hasCrystalInHotbar(mc)) {
				Direction hitFace = blockHit.getDirection();
				BlockPos placementPos = state.canBeReplaced() ? pos : pos.relative(hitFace);
				BlockState ps = mc.level.getBlockState(placementPos);
				return ps.isAir() || ps.canBeReplaced();
			} else {
				return false;
			}
		} else {
			return false;
		}
	}

	private void activate(Minecraft mc, long now) {
		if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof EndCrystal) {
			stageReadyAt = now;
			stage = AutoHitCrystal.Stage.SWITCH_CRYSTAL;
		} else if (mc.hitResult instanceof BlockHitResult blockHit) {
			BlockPos hitPos = blockHit.getBlockPos();
			BlockState hitState = mc.level.getBlockState(hitPos);
			if (hitState.is(Blocks.OBSIDIAN) || hitState.is(Blocks.BEDROCK)) {
				stageReadyAt = now;
				stage = AutoHitCrystal.Stage.SWITCH_CRYSTAL;
			} else if (!hitState.isAir()) {
				Direction hitFace = blockHit.getDirection();
				BlockPos placementPos = hitState.canBeReplaced() ? hitPos : hitPos.relative(hitFace);
				BlockState ps = mc.level.getBlockState(placementPos);
				if (ps.isAir() || ps.canBeReplaced()) {
					expectedPlacementPos = placementPos;
					clickTargetPos = placementPos.below();
					placedObsidian = false;
					stageReadyAt = now;
					stage = AutoHitCrystal.Stage.SWITCH_OBSIDIAN;
				}
			}
		}
	}

	private void tickSwitchObsidian(Minecraft mc, long now) {
		if (now >= stageReadyAt) {
			int slot = findSlot(mc, Items.OBSIDIAN);
			if (slot == -1) {
				slot = findSlot(mc, Items.BEDROCK);
			}

			if (slot == -1) {
				resetState();
			} else {
				swapTo(mc, slot);
				AccessorCompat.setClickCount(mc.options.keyUse, 0);
				setRightClickDelay(mc, 4);
				placedObsidian = false;
				stageReadyAt = now + placeObsidianDelayMs();
				stage = AutoHitCrystal.Stage.PLACE_OBSIDIAN;
			}
		}
	}

	private void tickPlaceObsidian(Minecraft mc, long now) {
		if (now >= stageReadyAt) {
			if (placedObsidian && expectedPlacementPos != null) {
				BlockState placed = mc.level.getBlockState(expectedPlacementPos);
				if (placed.is(Blocks.OBSIDIAN) || placed.is(Blocks.BEDROCK)) {
					placedObsidian = false;
					stageReadyAt = now;
					stage = AutoHitCrystal.Stage.SWITCH_CRYSTAL;
				}
			} else {
				if (expectedPlacementPos == null) {
					if (!(mc.hitResult instanceof BlockHitResult bhr)) {
						resetState();
						return;
					}

					expectedPlacementPos = resolvePlacementPos(mc, bhr);
					if (expectedPlacementPos == null) {
						resetState();
						return;
					}

					clickTargetPos = expectedPlacementPos.below();
				}

				BlockState ps = mc.level.getBlockState(expectedPlacementPos);
				if (ps.is(Blocks.OBSIDIAN) || ps.is(Blocks.BEDROCK)) {
					placedObsidian = false;
					expectedPlacementPos = null;
					clickTargetPos = null;
					stageReadyAt = now;
					stage = AutoHitCrystal.Stage.SWITCH_CRYSTAL;
				} else if (!ps.isAir() && !ps.canBeReplaced()) {
					resetState();
				} else {
					Vec3 hitVec = new Vec3(expectedPlacementPos.getX() + 0.5, expectedPlacementPos.getY(), expectedPlacementPos.getZ() + 0.5);
					BlockHitResult syntheticBhr = new BlockHitResult(hitVec, Direction.UP, clickTargetPos, false);
					InteractionResult result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, syntheticBhr);
					if (result.consumesAction()) {
						dev.feintclient.core.client.compat.Players.swing(mc.player, InteractionHand.MAIN_HAND);
						setRightClickDelay(mc, 4);
					}

					placedObsidian = true;
				}
			}
		}
	}

	private void tickSwitchCrystal(Minecraft mc, long now) {
		if (now >= stageReadyAt) {
			int slot = findSlot(mc, Items.END_CRYSTAL);
			if (slot == -1) {
				resetState();
			} else {
				swapTo(mc, slot);
				placeReadyAt = 0L;
				breakReadyAt = now + breakDelayMs();
				stageReadyAt = now;
				stage = AutoHitCrystal.Stage.DONE;
			}
		}
	}

	private void tickDone(Minecraft mc, long now) {
		if (!mc.player.getMainHandItem().is(Items.END_CRYSTAL)) {
			int slot = findSlot(mc, Items.END_CRYSTAL);
			if (slot == -1) {
				resetState();
			} else {
				swapTo(mc, slot);
			}
		} else {
			if (mc.hitResult instanceof BlockHitResult bhr) {
				BlockPos pos = bhr.getBlockPos();
				BlockState state = mc.level.getBlockState(pos);
				boolean validBase = state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK);
				if (validBase && now >= placeReadyAt) {
					if (lastAttackedCrystalId != -1) {
						if (crystalIsAlive(mc, lastAttackedCrystalId)) {
							return;
						}

						lastAttackedCrystalId = -1;
					}

					if (!hasCrystalOnBlock(mc, pos)) {
						simulateUse(mc);
						placeReadyAt = now + placeDelayMs();
					}
				}
			}

			if (mc.hitResult instanceof EntityHitResult ehr
				&& ehr.getEntity() instanceof EndCrystal crystal
				&& !crystal.isRemoved()
				&& crystal.isAlive()
				&& now >= breakReadyAt) {
				simulateAttack(mc);
				lastAttackedCrystalId = crystal.getId();
				breakReadyAt = now + breakDelayMs();
				handOffToAutoCrystal();
				resetState();
			}
		}
	}

	private void handOffToAutoCrystal() {
		AutoCrystal ac = (AutoCrystal)SchemaModules.get("Auto Crystal");
		if (ac != null && ac.isEnabled()) {
			ac.beginHandoff(savedSlot);
			savedSlot = -1;
		} else {
			restoreSlotNow(Minecraft.getInstance());
		}
	}

	private void resetState() {
		stage = AutoHitCrystal.Stage.NONE;
		stageReadyAt = 0L;
		placeReadyAt = 0L;
		breakReadyAt = 0L;
		placedObsidian = false;
		expectedPlacementPos = null;
		clickTargetPos = null;
		lastAttackedCrystalId = -1;
	}

	private void restoreSlotNow(Minecraft mc) {
		if (savedSlot >= 0 && mc.player != null) {
			setSelected(mc.player.getInventory(), savedSlot);
		}

		savedSlot = -1;
	}

	private void simulateUse(Minecraft mc) {
		AccessorCompat.addClick(mc.options.keyUse);
	}

	private void simulateAttack(Minecraft mc) {
		if (mc.hitResult instanceof EntityHitResult ehr) {
			mc.gameMode.attack(mc.player, ehr.getEntity());
			dev.feintclient.core.client.compat.Players.swing(mc.player, InteractionHand.MAIN_HAND);
		}
	}

	private BlockPos resolvePlacementPos(Minecraft mc, BlockHitResult bhr) {
		try {
			BlockPos pos = bhr.getBlockPos();
			BlockState hitState = mc.level.getBlockState(pos);
			if (hitState.isAir()) {
				return null;
			}

			Direction hitFace = bhr.getDirection();
			return hitState.canBeReplaced() ? pos : pos.relative(hitFace);
		} catch (Exception e) {
			return null;
		}
	}

	private EndCrystal findCrystalAbove(Minecraft mc, BlockPos pos) {
		AABB region = new AABB(pos.above()).inflate(0.2, 1.0, 0.2);

		for (EndCrystal ec : mc.level.getEntitiesOfClass(EndCrystal.class, region)) {
			if (!ec.isRemoved() && BlockPos.containing(ec.position()).below().equals(pos)) {
				return ec;
			}
		}

		return null;
	}

	private boolean hasCrystalOnBlock(Minecraft mc, BlockPos pos) {
		return findCrystalAbove(mc, pos) != null;
	}

	private boolean crystalIsAlive(Minecraft mc, int id) {
		return mc.level.getEntity(id) instanceof EndCrystal ec && !ec.isRemoved() && ec.isAlive();
	}

	private void setRightClickDelay(Minecraft mc, int value) {
		if (mc != null) {
			try {
				((dev.feintclient.core.client.mixin.MinecraftClickDelayAccessor) mc).feint$setRightClickDelay(value);
			} catch (RuntimeException ignored) {
			}
		}
	}

	private boolean workWithAllows(Minecraft mc) {
		boolean wCrystal = getSetting("Work with Crystal", true);
		boolean wObsidian = getSetting("Work with Obsidian", true);
		boolean wSword = getSetting("Work with Sword", true);
		boolean wTotem = getSetting("Work with Totem", true);
		boolean wFist = getSetting("Work with Fist", true);
		if (!wCrystal && !wObsidian && !wSword && !wTotem && !wFist) {
			return true;
		} else {
			ItemStack held = mc.player.getMainHandItem();
			if (wCrystal && held.is(Items.END_CRYSTAL)) {
				return true;
			} else if (wObsidian && held.is(Items.OBSIDIAN)) {
				return true;
			} else if (wSword && held.is(ItemTags.SWORDS)) {
				return true;
			} else {
				return wTotem && held.is(Items.TOTEM_OF_UNDYING) ? true : wFist && held.isEmpty();
			}
		}
	}

	private boolean hasCrystalInHotbar(Minecraft mc) {
		return findSlot(mc, Items.END_CRYSTAL) != -1;
	}

	private boolean hasObsidianInHotbar(Minecraft mc) {
		return findSlot(mc, Items.OBSIDIAN) != -1 || findSlot(mc, Items.BEDROCK) != -1;
	}

	private int findSlot(Minecraft mc, Item item) {
		for (int i = 0; i < 9; i++) {
			if (mc.player.getInventory().getItem(i).is(item)) {
				return i;
			}
		}

		return -1;
	}

	private void swapTo(Minecraft mc, int slot) {
		if (savedSlot == -1) {
			savedSlot = getSelected(mc.player.getInventory());
		}

		setSelected(mc.player.getInventory(), slot);
	}

	private static int getSelected(Inventory inv) {
		return InventoryHelper.getSelected(inv);
	}

	private static void setSelected(Inventory inv, int slot) {
		InventoryHelper.setSelected(inv, slot);
	}

	private long placeObsidianDelayMs() {
		return randomMs("Place Obsidian Delay", 0L, 25L);
	}

	private long placeDelayMs() {
		return randomMs("Place Delay", 0L, 25L);
	}

	private long breakDelayMs() {
		return randomMs("Break Delay", 0L, 25L);
	}

	private long randomMs(String key, long loDefault, long hiDefault) {
		long lo = toLong(getSetting(key + "_lo", loDefault));
		long hi = toLong(getSetting(key + "_hi", hiDefault));
		if (hi < lo) {
			hi = lo;
		}

		return lo == hi ? lo : lo + rng.nextLong(hi - lo + 1L);
	}

	private static long toLong(Object o) {
		if (o == null) {
			return 0L;
		} else if (o instanceof Number n) {
			return n.longValue();
		} else {
			try {
				return Long.parseLong(o.toString());
			} catch (NumberFormatException e) {
				return 0L;
			}
		}
	}

	private enum Stage {
		NONE,
		SWITCH_OBSIDIAN,
		PLACE_OBSIDIAN,
		SWITCH_CRYSTAL,
		DONE;
	}
}
