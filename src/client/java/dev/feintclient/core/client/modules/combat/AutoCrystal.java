package dev.feintclient.core.client.modules.combat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.Map.Entry;
import dev.feintclient.core.client.event.FrameEvents;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.modules.client.CustomRotations;
import dev.feintclient.core.client.util.AccessorCompat;
import dev.feintclient.core.client.util.CrystalDamage;
import dev.feintclient.core.client.util.InventoryHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class AutoCrystal extends SchemaModule {
	private AutoCrystal.Stage stage = AutoCrystal.Stage.IDLE;
	private long stageReadyAt = 0L;
	private long placeReadyAt = 0L;
	private long breakReadyAt = 0L;
	private long swapBackReadyAt = 0L;
	private int savedSlot = -1;
	private int lastAttackedCrystalId = -1;
	private final SplittableRandom rng = new SplittableRandom();
	private static AutoCrystal INSTANCE;
	private static final double KILL_RANGE = 24.0;
	private boolean killStopped = false;
	private final Map<Integer, Float> killWatch = new HashMap<>();
	private long killWatchUntil = 0L;
	private final Set<Integer> aliveSeen = new HashSet<>();
	private AutoCrystal.Bob bob = AutoCrystal.Bob.NONE;
	private BlockPos lastBase = null;
	private int bobCrystalId = -1;
	private long bobStartMs = 0L;
	private boolean aiming = false;
	private float aimYaw;
	private float aimPitch;
	private static final long BOB_TIMEOUT_MS = 750L;
	private static final float BACK_DONE_DEG = 0.5F;

	public AutoCrystal() {
		super("Auto Crystal", "Combat");
		INSTANCE = this;
		FrameEvents.register(this::onFrame);
	}

	@Override
	public void onDisable() {
		AimAssist.clearSilentRotation();
		swapBackReadyAt = 0L;
		restoreSlotNow(Minecraft.getInstance());
		resetState();
		clearKillState();
	}

	@Override
	public void onTick() {
		Minecraft mc = Minecraft.getInstance();
		if (isEnabled()) {
			if (mc.player != null && mc.level != null && mc.gameMode != null) {
				if (mc.screen == null) {
					if (!mc.options.keyUse.isDown()) {
						clearKillState();
					} else {
						pollKills(mc);
					}

					if (!mc.player.isUsingItem()) {
						long now = System.currentTimeMillis();
						if (swapBackReadyAt > 0L && now >= swapBackReadyAt) {
							restoreSlotNow(mc);
							swapBackReadyAt = 0L;
						}

						boolean rmbDown = mc.options.keyUse.isDown();
						if (!rmbDown && stage != AutoCrystal.Stage.IDLE) {
							AimAssist.clearSilentRotation();
							beginRestoreSlot(mc, now);
							resetState();
						} else if (rmbDown) {
							switch (stage) {
								case IDLE:
									tickIdle(mc, now);
									break;
								case SWITCH_CRYSTAL:
									tickSwitchCrystal(mc, now);
									break;
								case NORMAL:
									tickNormal(mc, now);
							}
						}
					}
				}
			}
		}
	}

	private void tickIdle(Minecraft mc, long now) {
		if (canActivateHitCrystal(mc)) {
			if (workWithAllows(mc)) {
				activateHitCrystal(mc, now);
			}
		}
	}

	private boolean canActivateHitCrystal(Minecraft mc) {
		if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof EndCrystal) {
			return hasCrystalInHotbar(mc);
		} else if (mc.hitResult instanceof BlockHitResult blockHit) {
			BlockPos pos = blockHit.getBlockPos();
			BlockState state = mc.level.getBlockState(pos);
			if (state.isAir()) {
				return false;
			} else {
				return !state.is(Blocks.OBSIDIAN) && !state.is(Blocks.BEDROCK) ? false : hasCrystalInHotbar(mc);
			}
		} else {
			return false;
		}
	}

	private void activateHitCrystal(Minecraft mc, long now) {
		if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof EndCrystal) {
			stageReadyAt = now + switchDelayMs();
			stage = AutoCrystal.Stage.SWITCH_CRYSTAL;
		} else if (mc.hitResult instanceof BlockHitResult blockHit) {
			BlockPos hitPos = blockHit.getBlockPos();
			BlockState hitState = mc.level.getBlockState(hitPos);
			if (hitState.is(Blocks.OBSIDIAN) || hitState.is(Blocks.BEDROCK)) {
				stageReadyAt = now + switchDelayMs();
				stage = AutoCrystal.Stage.SWITCH_CRYSTAL;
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
				stage = AutoCrystal.Stage.NORMAL;
			}
		}
	}

	private void tickNormal(Minecraft mc, long now) {
		if (!mc.player.getMainHandItem().is(Items.END_CRYSTAL)) {
			int slot = findSlot(mc, Items.END_CRYSTAL);
			if (slot == -1) {
				resetState();
			} else {
				swapTo(mc, slot);
			}
		} else if (actionsBlocked(mc, now)) {
			if (aiming) {
				AimAssist.clearSilentRotation();
				aiming = false;
				bob = AutoCrystal.Bob.NONE;
				lastBase = null;
			}
		} else {
			if (getSetting("Head Bob", false)) {
				updateHeadBob(mc, now);
			}

			HitResult hit = mc.hitResult;
			if (hit instanceof BlockHitResult bhr) {
				BlockPos pos = bhr.getBlockPos();
				BlockState state = mc.level.getBlockState(pos);
				boolean validBase = state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK);
				if (validBase && now >= placeReadyAt && bob == AutoCrystal.Bob.NONE) {
					if (lastAttackedCrystalId != -1) {
						if (crystalIsAlive(mc, lastAttackedCrystalId)) {
							return;
						}

						lastAttackedCrystalId = -1;
					}

					if (!hasCrystalOnBlock(mc, pos)) {
						simulateUse(mc);
						placeReadyAt = now + placeDelayMs();
						lastBase = pos.immutable();
					}
				}
			}

			if (hit instanceof EntityHitResult ehr
				&& ehr.getEntity() instanceof EndCrystal crystal
				&& !crystal.isRemoved()
				&& crystal.isAlive()
				&& now >= breakReadyAt) {
				watchIfLethal(mc, crystal, now);
				simulateAttack(mc);
				lastAttackedCrystalId = crystal.getId();
				breakReadyAt = now + breakDelayMs();
			}
		}
	}

	private void updateHeadBob(Minecraft mc, long now) {
		switch (bob) {
			case NONE:
				if (lastBase == null) {
					return;
				}

				EndCrystal c = findCrystalAbove(mc, lastBase);
				if (c == null || !c.isAlive() || crosshairOn(mc, c) || !inReach(mc, c)) {
					return;
				}

				bob = AutoCrystal.Bob.TO_CRYSTAL;
				bobCrystalId = c.getId();
				bobStartMs = now;
				aiming = false;
				tickToCrystal(mc, now, c);
				break;
			case TO_CRYSTAL:
				EndCrystal bobCrystal = crystalById(mc, bobCrystalId);
				if (bobCrystal == null || bobCrystal.isRemoved() || !bobCrystal.isAlive() || now - bobStartMs > 750L) {
					bob = AutoCrystal.Bob.BACK;
					tickBack(mc);
					return;
				}

				tickToCrystal(mc, now, bobCrystal);
				break;
			case BACK:
				tickBack(mc);
		}
	}

	private void tickToCrystal(Minecraft mc, long now, EndCrystal c) {
		float[] sent = aiming ? new float[]{aimYaw, aimPitch} : null;
		float[] target = crystalAim(mc, c);
		stepAim(mc, target[0], target[1]);
		if (sent != null && now >= breakReadyAt) {
			if (rayHitsEntity(mc, sent[0], sent[1], c)) {
				watchIfLethal(mc, c, now);
				mc.gameMode.attack(mc.player, c);
				dev.feintclient.core.client.compat.Players.swing(mc.player, InteractionHand.MAIN_HAND);
				lastAttackedCrystalId = c.getId();
				breakReadyAt = now + breakDelayMs();
			}
		}
	}

	private void tickBack(Minecraft mc) {
		if (!aiming) {
			finishBob();
		} else {
			float camYaw = mc.player.getYRot();
			float camPitch = mc.player.getXRot();
			stepAim(mc, camYaw, camPitch);
			float dy = Mth.wrapDegrees(camYaw - aimYaw);
			if (Math.abs(dy) < 0.5F && Math.abs(camPitch - aimPitch) < 0.5F) {
				finishBob();
			}
		}
	}

	private void finishBob() {
		if (aiming) {
			AimAssist.clearSilentRotation();
		}

		aiming = false;
		bob = AutoCrystal.Bob.NONE;
		lastBase = null;
	}

	private void stepAim(Minecraft mc, float tYaw, float tPitch) {
		float fromYaw = aiming ? aimYaw : mc.player.getYRot();
		float fromPitch = aiming ? aimPitch : mc.player.getXRot();
		float speed = Math.max(1.0F, getSetting("Rotation Speed", 180.0F));
		float nYaw = stepAngle(fromYaw, tYaw, speed);
		float nPitch = Mth.clamp(stepAngle(fromPitch, tPitch, speed), -90.0F, 90.0F);
		float[] cr = CustomRotations.shape(this, fromYaw, fromPitch, tYaw, tPitch, nYaw, nPitch);
		aimYaw = cr[0];
		aimPitch = Mth.clamp(cr[1], -90.0F, 90.0F);
		aiming = true;
		AimAssist.setSilentRotation(aimYaw, aimPitch);
	}

	private static float stepAngle(float from, float to, float maxStep) {
		float d = Mth.wrapDegrees(to - from);
		return Math.abs(d) <= maxStep ? from + d : from + Math.signum(d) * maxStep;
	}

	private void onFrame() {
		if (isEnabled()) {
			if (aiming && !killStopped) {
				AimAssist.setSilentRotation(aimYaw, aimPitch);
			}
		}
	}

	private static boolean rayHitsEntity(Minecraft mc, float yaw, float pitch, EndCrystal c) {
		Vec3 eyes = mc.player.getEyePosition();
		double range = mc.player.entityInteractionRange();
		Vec3 end = eyes.add(AimAssist.getRotationVector(pitch, yaw).scale(range));
		Optional<Vec3> hit = c.getBoundingBox().inflate(c.getPickRadius()).clip(eyes, end);
		if (hit.isEmpty()) {
			return false;
		}

		double entDist = eyes.distanceToSqr(hit.get());
		BlockHitResult block = mc.level.clip(new ClipContext(eyes, hit.get(), Block.COLLIDER, Fluid.NONE, mc.player));
		return block.getType() == Type.MISS || eyes.distanceToSqr(block.getLocation()) >= entDist;
	}

	private static float[] crystalAim(Minecraft mc, EndCrystal c) {
		Vec3 eyes = mc.player.getEyePosition();
		AABB box = c.getBoundingBox().deflate(0.25);
		Vec3 centre = box.getCenter();
		double d = eyes.distanceTo(centre);
		Vec3 along = eyes.add(mc.player.getViewVector(1.0F).scale(d));
		Vec3 p = new Vec3(Mth.clamp(along.x, box.minX, box.maxX), Mth.clamp(along.y, box.minY, box.maxY), Mth.clamp(along.z, box.minZ, box.maxZ));
		Vec3 v = p.subtract(eyes);
		double h = Math.sqrt(v.x * v.x + v.z * v.z);
		return new float[]{(float)(Math.atan2(-v.x, v.z) * 180.0 / Math.PI), (float)(Math.atan2(v.y, h) * -180.0 / Math.PI)};
	}

	private static boolean crosshairOn(Minecraft mc, EndCrystal c) {
		return mc.hitResult instanceof EntityHitResult e && e.getEntity() == c;
	}

	private static boolean inReach(Minecraft mc, EndCrystal c) {
		double r = mc.player.entityInteractionRange();
		Vec3 eyes = mc.player.getEyePosition();
		AABB b = c.getBoundingBox();
		double x = Mth.clamp(eyes.x, b.minX, b.maxX);
		double y = Mth.clamp(eyes.y, b.minY, b.maxY);
		double z = Mth.clamp(eyes.z, b.minZ, b.maxZ);
		return eyes.distanceToSqr(x, y, z) <= r * r;
	}

	private static EndCrystal crystalById(Minecraft mc, int id) {
		return mc.level.getEntity(id) instanceof EndCrystal ec ? ec : null;
	}

	private boolean stopOnKill() {
		return getSetting("Stop On Kill", true);
	}

	private void clearKillState() {
		killStopped = false;
		killWatch.clear();
		killWatchUntil = 0L;
		aliveSeen.clear();
	}

	public static void onEntityDeath(Entity e) {
		AutoCrystal self = INSTANCE;
		Minecraft mc = Minecraft.getInstance();
		if (self != null && self.isEnabled() && self.stopOnKill()) {
			if (e instanceof Player p && mc.player != null) {
				if (!AimAssist.isSelfLike(p)) {
					if (mc.options.keyUse.isDown()) {
						if (!(p.distanceToSqr(mc.player) > 576.0)) {
							self.killStopped = true;
							self.killWatch.clear();
						}
					}
				}
			}
		}
	}

	private void pollKills(Minecraft mc) {
		if (stopOnKill() && !killStopped && mc.level != null && mc.player != null) {
			for (Player p : mc.level.players()) {
				if (p != mc.player && !(p.distanceToSqr(mc.player) > 576.0)) {
					if (!p.isDeadOrDying() && !(p.getHealth() <= 0.0F)) {
						aliveSeen.add(p.getId());
					} else if (aliveSeen.contains(p.getId())) {
						killStopped = true;
						killWatch.clear();
						return;
					}
				}
			}
		}
	}

	private void watchIfLethal(Minecraft mc, EndCrystal crystal, long now) {
		if (stopOnKill() && !killStopped && mc.level != null && mc.player != null) {
			Vec3 center = crystal.position();
			boolean any = false;

			for (Player p : mc.level.players()) {
				if (p != mc.player && !p.isDeadOrDying() && !p.isSpectator() && !(p.distanceToSqr(center) > 144.0)) {
					float hp = p.getHealth() + p.getAbsorptionAmount();
					float dmg = CrystalDamage.worstCase(mc, center, p);
					if (dmg > 0.0F && dmg * 1.15F + 0.5F >= hp) {
						killWatch.put(p.getId(), hp);
						any = true;
					}
				}
			}

			if (any) {
				int ping = 0;

				try {
					PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
					if (info != null) {
						ping = info.getLatency();
					}
				} catch (Throwable ignored) {
				}

				killWatchUntil = now + Math.max(600L, ping * 2L + 350L);
			}
		}
	}

	private boolean actionsBlocked(Minecraft mc, long now) {
		if (!stopOnKill()) {
			return false;
		}

		if (killStopped) {
			return true;
		}

		if (killWatch.isEmpty()) {
			return false;
		}

		if (now >= killWatchUntil) {
			killWatch.clear();
			return false;
		}

		Iterator<Entry<Integer, Float>> it = killWatch.entrySet().iterator();

		while (it.hasNext()) {
			Entry<Integer, Float> en = it.next();
			if ((mc.level == null ? null : mc.level.getEntity(en.getKey())) instanceof Player p && !p.isRemoved()) {
				if (p.isDeadOrDying() || p.getHealth() <= 0.0F) {
					killStopped = true;
					killWatch.clear();
					return true;
				}

				float curr = p.getHealth() + p.getAbsorptionAmount();
				if (curr < en.getValue() - 0.01F) {
					it.remove();
				}
			} else {
				it.remove();
			}
		}

		return !killWatch.isEmpty();
	}

	public void beginHandoff(int inheritedSavedSlot) {
		if (isEnabled()) {
			if (stage == AutoCrystal.Stage.IDLE) {
				long now = System.currentTimeMillis();
				savedSlot = inheritedSavedSlot;
				lastAttackedCrystalId = -1;
				placeReadyAt = 0L;
				breakReadyAt = now + breakDelayMs();
				stage = AutoCrystal.Stage.NORMAL;
			}
		}
	}

	private void resetState() {
		if (aiming) {
			AimAssist.clearSilentRotation();
		}

		aiming = false;
		bob = AutoCrystal.Bob.NONE;
		lastBase = null;
		bobCrystalId = -1;
		stage = AutoCrystal.Stage.IDLE;
		stageReadyAt = 0L;
		lastAttackedCrystalId = -1;
		placeReadyAt = 0L;
		breakReadyAt = 0L;
	}

	private void beginRestoreSlot(Minecraft mc, long now) {
		if (savedSlot >= 0 && mc.player != null) {
			if (!getSetting("Swap Back", true)) {
				savedSlot = -1;
			} else {
				long delay = swapBackDelayMs();
				if (delay <= 0L) {
					restoreSlotNow(mc);
				} else {
					swapBackReadyAt = now + delay;
				}
			}
		}
	}

	private void restoreSlotNow(Minecraft mc) {
		if (savedSlot >= 0 && mc.player != null) {
			setSelected(mc.player.getInventory(), savedSlot);
		}

		savedSlot = -1;
		swapBackReadyAt = 0L;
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

	private boolean workWithAllows(Minecraft mc) {
		boolean wCrystal = getSetting("Work with Crystal", true);
		boolean wSword = getSetting("Work with Sword", true);
		boolean wTotem = getSetting("Work with Totem", true);
		boolean wFist = getSetting("Work with Fist", true);
		if (!wCrystal && !wSword && !wTotem && !wFist) {
			return true;
		} else {
			ItemStack held = mc.player.getMainHandItem();
			if (wCrystal && held.is(Items.END_CRYSTAL)) {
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

	private long switchDelayMs() {
		return randomMs("Switch Delay", 1L, 50L);
	}

	private long placeDelayMs() {
		return randomMs("Place Delay", 50L, 100L);
	}

	private long breakDelayMs() {
		return randomMs("Break Delay", 50L, 100L);
	}

	private long swapBackDelayMs() {
		return randomMs("Swap Back Delay", 50L, 100L);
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

	private enum Bob {
		NONE,
		TO_CRYSTAL,
		BACK;
	}

	private enum Stage {
		IDLE,
		SWITCH_CRYSTAL,
		NORMAL;
	}
}
