package dev.feintclient.core.client.modules.combat;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import dev.feintclient.core.client.event.FrameEvents;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.modules.client.CustomRotations;
import dev.feintclient.core.client.modules.player.Targets;
import dev.feintclient.core.client.util.AccessorCompat;
import dev.feintclient.core.client.util.InventoryHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class AutoAnchor extends SchemaModule {
	private static final int VANILLA_RMB_COOLDOWN = 4;
	private static final double FACE_MARGIN = 0.05;
	private static final int STAGE_TIMEOUT_TICKS = 20;
	private static final float ANCHOR_EXPLOSION_POWER = 5.0F;
	private static final Field RIGHT_CLICK_DELAY_FIELD = resolveRightClickDelayField();
	private AutoAnchor.Stage stage = AutoAnchor.Stage.IDLE;
	private boolean silentSeq = false;
	private BlockPos anchorPos = null;
	private BlockPos shieldPos = null;
	private int savedSlot = -1;
	private int ticks = 0;
	private int stageStart = 0;
	private int chargedAt = -1;
	private boolean bindWasDown = false;
	private boolean aiming = false;
	private boolean aimSilent = true;
	private float aimYaw;
	private float aimPitch;

	private static Field resolveRightClickDelayField() {
		try {
			Field f = dev.feintclient.core.client.util.AccessorCompat.noField();
			f.setAccessible(true);
			return f;
		} catch (NoSuchFieldException e) {
			return null;
		}
	}

	public AutoAnchor() {
		super("Auto Anchor", "Combat");
		FrameEvents.register(this::onFrame);
	}

	private void onFrame() {
		if (isEnabled() && aiming && aimSilent) {
			AimAssist.setSilentRotation(aimYaw, aimPitch);
		}
	}

	@Override
	public void onDisable() {
		restoreSlotNow(Minecraft.getInstance());
		stopAim();
		resetState();
	}

	@Override
	public void onTick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.level != null && mc.gameMode != null) {
			ticks++;
			if (mc.screen == null) {
				if ("Silent".equals(getSetting("Aim Mode", "None"))) {
					tickSilentMode(mc);
				} else {
					tickManualMode(mc);
				}
			}
		}
	}

	private void tickManualMode(Minecraft mc) {
		boolean rmb = mc.options.keyUse.isDown();
		if (stage == AutoAnchor.Stage.DONE) {
			suppressVanillaRmb(mc);
			if (!rmb) {
				stopAim();
				resetState();
			}
		} else if (!rmb) {
			if (stage != AutoAnchor.Stage.IDLE) {
				abort(mc);
			}
		} else {
			if (stage == AutoAnchor.Stage.IDLE) {
				BlockHitResult hit = crosshairBlock(mc);
				if (hit == null || !isAnchor(mc, hit.getBlockPos()) || charge(mc, hit.getBlockPos()) != 0) {
					return;
				}

				if (findSlot(mc, Items.GLOWSTONE) == -1) {
					return;
				}

				silentSeq = false;
				anchorPos = hit.getBlockPos();
				setStage(AutoAnchor.Stage.CHARGE);
			}

			suppressVanillaRmb(mc);
			runStage(mc);
		}
	}

	private void tickSilentMode(Minecraft mc) {
		boolean bindDown = isBindPressed(mc, getSetting("Silent Bind", "None"));
		boolean pressed = bindDown && !bindWasDown;
		bindWasDown = bindDown;
		if (stage == AutoAnchor.Stage.DONE) {
			stopAim();
			resetState();
		} else if (stage != AutoAnchor.Stage.IDLE || pressed && startSilentSequence(mc)) {
			runStage(mc);
		}
	}

	private boolean startSilentSequence(Minecraft mc) {
		LivingEntity target = findTarget(mc);
		if (target == null) {
			return false;
		}

		BlockPos best = findBestAnchorPos(mc, target);
		if (best == null) {
			return false;
		}

		silentSeq = true;
		anchorPos = best;
		setStage(isAnchor(mc, best) ? AutoAnchor.Stage.CHARGE : AutoAnchor.Stage.PLACE_ANCHOR);
		return true;
	}

	private void runStage(Minecraft mc) {
		if (anchorPos == null) {
			abort(mc);
		} else {
			int timeout = 20 + (stage == AutoAnchor.Stage.EXPLODE ? Math.max(0, getSetting("Explode Delay", 0)) : 0);
			if (ticks - stageStart > timeout) {
				abort(mc);
			} else {
				switch (stage) {
					case PLACE_ANCHOR:
						tickPlaceAnchor(mc);
						break;
					case CHARGE:
						tickCharge(mc);
						break;
					case SHIELD:
						tickShield(mc);
						break;
					case EXPLODE:
						tickExplode(mc);
				}
			}
		}
	}

	private void tickPlaceAnchor(Minecraft mc) {
		if (isAnchor(mc, anchorPos)) {
			setStage(AutoAnchor.Stage.CHARGE);
		} else if (!mc.level.getBlockState(anchorPos).canBeReplaced()) {
			abort(mc);
		} else {
			int slot = findSlot(mc, Items.RESPAWN_ANCHOR);
			if (slot == -1) {
				abort(mc);
			} else {
				AutoAnchor.Click c = findPlacement(mc, anchorPos, null);
				if (c == null) {
					abort(mc);
				} else {
					swapTo(mc, slot);
					BlockHitResult hit = aimAndRay(mc, c, true);
					if (hit != null && matches(hit, c.hit())) {
						if (useItemOn(mc, hit).consumesAction()) {
							setStage(AutoAnchor.Stage.CHARGE);
						}
					}
				}
			}
		}
	}

	private void tickCharge(Minecraft mc) {
		if (!isAnchor(mc, anchorPos)) {
			abort(mc);
		} else if (charge(mc, anchorPos) > 0) {
			onCharged(mc);
		} else {
			int slot = findSlot(mc, Items.GLOWSTONE);
			if (slot == -1) {
				abort(mc);
			} else {
				swapTo(mc, slot);
				if (mc.player.getMainHandItem().is(Items.GLOWSTONE)) {
					BlockHitResult hit;
					if (!silentSeq && !aiming) {
						hit = crosshairBlock(mc);
						if (hit == null || !hit.getBlockPos().equals(anchorPos)) {
							return;
						}
					} else {
						AutoAnchor.Click c = findAnchorClick(mc, anchorPos);
						if (c == null) {
							abort(mc);
							return;
						}

						hit = aimAndRay(mc, c, true);
						if (hit == null || !hit.getBlockPos().equals(anchorPos)) {
							return;
						}
					}

					if (useItemOn(mc, hit).consumesAction()) {
						onCharged(mc);
					}
				}
			}
		}
	}

	private void onCharged(Minecraft mc) {
		chargedAt = ticks;
		if ("Safe".equals(getSetting("Anchor Mode", "Normal")) && pickShield(mc)) {
			setStage(AutoAnchor.Stage.SHIELD);
		} else {
			setStage(AutoAnchor.Stage.EXPLODE);
		}
	}

	private void tickShield(Minecraft mc) {
		if (shieldPos != null && mc.level.getBlockState(shieldPos).canBeReplaced()) {
			int slot = findSlot(mc, Items.GLOWSTONE);
			if (slot == -1) {
				setStage(AutoAnchor.Stage.EXPLODE);
			} else {
				AutoAnchor.Click c = findPlacement(mc, shieldPos, anchorPos);
				if (c == null) {
					setStage(AutoAnchor.Stage.EXPLODE);
				} else {
					swapTo(mc, slot);
					BlockHitResult hit = aimAndRay(mc, c, shieldSilent());
					if (hit != null && matches(hit, c.hit())) {
						if (useItemOn(mc, hit).consumesAction()) {
							setStage(AutoAnchor.Stage.EXPLODE);
						}
					}
				}
			}
		} else {
			setStage(AutoAnchor.Stage.EXPLODE);
		}
	}

	private void tickExplode(Minecraft mc) {
		if (isAnchor(mc, anchorPos) && charge(mc, anchorPos) != 0) {
			if (ticks - chargedAt < Math.max(0, getSetting("Explode Delay", 0))) {
				if (aiming) {
					aimAndRay(mc, findAnchorClickOrKeep(mc), aimSilent);
				}
			} else {
				restoreSlotNow(mc);
				if (mc.player.getMainHandItem().is(Items.GLOWSTONE)) {
					int other = findNonGlowstoneSlot(mc);
					if (other == -1) {
						abort(mc);
						return;
					}

					swapTo(mc, other);
				}

				BlockHitResult hit;
				if (!silentSeq && !aiming) {
					hit = crosshairBlock(mc);
					if (hit == null || !hit.getBlockPos().equals(anchorPos)) {
						return;
					}
				} else {
					AutoAnchor.Click c = findAnchorClick(mc, anchorPos);
					if (c == null) {
						abort(mc);
						return;
					}

					hit = aimAndRay(mc, c, silentSeq || aimSilent);
					if (hit == null || !hit.getBlockPos().equals(anchorPos)) {
						return;
					}
				}

				if (useItemOn(mc, hit).consumesAction()) {
					finish(mc);
				}
			}
		} else {
			finish(mc);
		}
	}

	private AutoAnchor.Click findAnchorClickOrKeep(Minecraft mc) {
		AutoAnchor.Click c = findAnchorClick(mc, anchorPos);
		return c != null ? c : new AutoAnchor.Click(null, aimYaw, aimPitch);
	}

	private void finish(Minecraft mc) {
		restoreSlotNow(mc);
		stopAim();
		stage = AutoAnchor.Stage.DONE;
	}

	private void abort(Minecraft mc) {
		restoreSlotNow(mc);
		stopAim();
		resetState();
	}

	private void setStage(AutoAnchor.Stage s) {
		stage = s;
		stageStart = ticks;
	}

	private BlockHitResult aimAndRay(Minecraft mc, AutoAnchor.Click c, boolean silent) {
		float[] sent = null;
		if (aiming && aimSilent == silent) {
			sent = silent ? new float[]{aimYaw, aimPitch} : new float[]{mc.player.getYRot(), mc.player.getXRot()};
		}

		float fromYaw;
		float fromPitch;
		if (aiming && aimSilent == silent) {
			fromYaw = aimYaw;
			fromPitch = aimPitch;
		} else if (silent && KillAura.isActive()) {
			fromYaw = AimAssist.getSilentServerYaw();
			fromPitch = AimAssist.getSilentServerPitch();
		} else {
			fromYaw = mc.player.getYRot();
			fromPitch = mc.player.getXRot();
		}

		float speed = Math.max(1.0F, getSetting("Rotation Speed", 180.0F));
		float newYaw = step(fromYaw, c.yaw(), speed);
		float newPitch = Math.max(-90.0F, Math.min(90.0F, step(fromPitch, c.pitch(), speed)));
		float[] cr = CustomRotations.shape(this, fromYaw, fromPitch, c.yaw(), c.pitch(), newYaw, newPitch);
		newYaw = cr[0];
		newPitch = Math.max(-90.0F, Math.min(90.0F, cr[1]));
		if (aiming && aimSilent && !silent) {
			AimAssist.clearSilentRotation();
		}

		aiming = true;
		aimSilent = silent;
		aimYaw = newYaw;
		aimPitch = newPitch;
		if (silent) {
			AimAssist.setSilentRotation(newYaw, newPitch);
		} else {
			mc.player.setYRot(newYaw);
			mc.player.setXRot(newPitch);
		}

		return sent == null ? null : rayFrom(mc, sent[0], sent[1]);
	}

	private void stopAim() {
		if (aiming && aimSilent) {
			AimAssist.clearSilentRotation();
		}

		aiming = false;
	}

	private boolean shieldSilent() {
		return silentSeq || "Silent".equals(getSetting("Safe Aim Mode", "Silent"));
	}

	private static float step(float from, float to, float maxStep) {
		float d = wrapDegrees(to - from);
		return Math.abs(d) <= maxStep ? from + d : from + Math.signum(d) * maxStep;
	}

	private static boolean matches(BlockHitResult a, BlockHitResult want) {
		return a.getBlockPos().equals(want.getBlockPos()) && a.getDirection() == want.getDirection();
	}

	private static BlockHitResult rayFrom(Minecraft mc, float yaw, float pitch) {
		Vec3 eyes = mc.player.getEyePosition();
		Vec3 end = eyes.add(AimAssist.getRotationVector(pitch, yaw).scale(Reach.vanillaBlockReach(mc.player)));
		BlockHitResult r = mc.level.clip(new ClipContext(eyes, end, Block.OUTLINE, Fluid.NONE, mc.player));
		return r.getType() == Type.BLOCK ? r : null;
	}

	private AutoAnchor.Click findPlacement(Minecraft mc, BlockPos pos, BlockPos avoidSupport) {
		Vec3 eyes = mc.player.getEyePosition();
		double reachSq = sq(Reach.vanillaBlockReach(mc.player));
		AutoAnchor.Click best = null;
		double bestScore = Double.MAX_VALUE;

		for (Direction dir : Direction.values()) {
			BlockPos support = pos.relative(dir);
			if (!support.equals(avoidSupport)) {
				BlockState s = mc.level.getBlockState(support);
				if (s.isSolid() && !s.canBeReplaced() && !s.hasBlockEntity() && !s.is(Blocks.RESPAWN_ANCHOR) && s.isCollisionShapeFullBlock(mc.level, support)) {
					Direction face = dir.getOpposite();
					AutoAnchor.Click c = bestVisiblePoint(mc, eyes, reachSq, support, face);
					if (c != null) {
						double score = eyes.distanceToSqr(c.hit().getLocation()) + angleCost(mc, c) * 0.01;
						if (score < bestScore) {
							bestScore = score;
							best = c;
						}
					}
				}
			}
		}

		return best;
	}

	private AutoAnchor.Click findAnchorClick(Minecraft mc, BlockPos anchor) {
		Vec3 eyes = mc.player.getEyePosition();
		double reachSq = sq(Reach.vanillaBlockReach(mc.player));
		AutoAnchor.Click best = null;
		double bestScore = Double.MAX_VALUE;

		for (Direction face : Direction.values()) {
			AutoAnchor.Click c = bestVisiblePoint(mc, eyes, reachSq, anchor, face);
			if (c != null) {
				double score = angleCost(mc, c);
				if (score < bestScore) {
					bestScore = score;
					best = c;
				}
			}
		}

		return best;
	}

	private static AutoAnchor.Click bestVisiblePoint(Minecraft mc, Vec3 eyes, double reachSq, BlockPos block, Direction face) {
		Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
		Vec3 centre = Vec3.atCenterOf(block).add(n.scale(0.5));
		if (eyes.subtract(centre).dot(n) < 0.05) {
			return null;
		}

		for (Vec3 p : facePoints(centre, face)) {
			if (!(eyes.distanceToSqr(p) > reachSq)) {
				Vec3 end = p.add(p.subtract(eyes).normalize().scale(0.05));
				BlockHitResult r = mc.level.clip(new ClipContext(eyes, end, Block.OUTLINE, Fluid.NONE, mc.player));
				if (r.getType() == Type.BLOCK && r.getBlockPos().equals(block) && r.getDirection() == face) {
					float[] rot = lookAngles(eyes, p);
					return new AutoAnchor.Click(new BlockHitResult(p, face, block, false), rot[0], rot[1]);
				}
			}
		}

		return null;
	}

	private static List<Vec3> facePoints(Vec3 c, Direction face) {
		List<Vec3> pts = new ArrayList<>(9);
		pts.add(c);
		double[] o = new double[]{-0.35, 0.0, 0.35};

		for (double a : o) {
			for (double b : o) {
				if (a != 0.0 || b != 0.0) {
					pts.add(switch (face.getAxis()) {
						case X -> c.add(0.0, a, b);
						case Y -> c.add(a, 0.0, b);
						case Z -> c.add(a, b, 0.0);
						default -> throw new MatchException(null, null);
					});
				}
			}
		}

		return pts;
	}

	private float angleCost(Minecraft mc, AutoAnchor.Click c) {
		float y = aiming ? aimYaw : mc.player.getYRot();
		float p = aiming ? aimPitch : mc.player.getXRot();
		return Math.abs(wrapDegrees(c.yaw() - y)) + Math.abs(c.pitch() - p);
	}

	private boolean pickShield(Minecraft mc) {
		shieldPos = null;
		Vec3 eyes = mc.player.getEyePosition();
		Vec3 centre = Vec3.atCenterOf(anchorPos);
		AABB me = mc.player.getBoundingBox();
		double best = Double.MAX_VALUE;

		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx != 0 || dy != 0 || dz != 0) {
						BlockPos cand = anchorPos.offset(dx, dy, dz);
						if (mc.level.getBlockState(cand).canBeReplaced() && !me.intersects(new AABB(cand)) && !new AABB(cand).clip(centre, eyes).isEmpty()) {
							AutoAnchor.Click c = findPlacement(mc, cand, anchorPos);
							if (c != null) {
								double score = angleCost(mc, c);
								if (score < best) {
									best = score;
									shieldPos = cand;
								}
							}
						}
					}
				}
			}
		}

		return shieldPos != null;
	}

	private LivingEntity findTarget(Minecraft mc) {
		LivingEntity ka = KillAura.isActive() ? KillAura.getTarget() : null;
		if (ka != null && ka.isAlive() && mc.player.distanceToSqr(ka) < 64.0) {
			return ka;
		}

		List<LivingEntity> c = new ArrayList<>();

		for (Player p : mc.level.players()) {
			if (Targets.isTargetAllowed(p, mc.player) && mc.player.distanceToSqr(p) < 64.0) {
				c.add(p);
			}
		}

		return c.isEmpty() ? null : Targets.getTarget(c, mc.player);
	}

	private BlockPos findBestAnchorPos(Minecraft mc, LivingEntity target) {
		BlockPos origin = mc.player.blockPosition();
		int range = 5;
		BlockPos bestPos = null;
		double bestScore = -1.0;

		for (int dx = -range; dx <= range; dx++) {
			for (int dy = -range; dy <= range; dy++) {
				for (int dz = -range; dz <= range; dz++) {
					BlockPos cand = origin.offset(dx, dy, dz);
					BlockState st = mc.level.getBlockState(cand);
					if (st.canBeReplaced() && mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(cand), e -> true).isEmpty()) {
						Vec3 centre = Vec3.atCenterOf(cand);
						double dist = centre.distanceTo(target.getEyePosition());
						if (!(dist >= 10.0)) {
							double distToBody = centre.distanceTo(new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ()));
							if (!(distToBody > 3.0)) {
								double exposure = computeExposure(mc, centre, target);
								if (!(exposure <= 0.0)) {
									double score = 5.0 * (1.0 - dist / 10.0) * exposure / Math.max(0.5, distToBody);
									if (!(score <= bestScore) && findPlacement(mc, cand, null) != null) {
										bestScore = score;
										bestPos = cand;
									}
								}
							}
						}
					}
				}
			}
		}

		return bestPos;
	}

	private double computeExposure(Minecraft mc, Vec3 centre, LivingEntity target) {
		AABB box = target.getBoundingBox();
		int hits = 0;
		int total = 0;

		for (double fx : new double[]{box.minX, box.maxX}) {
			for (double fy : new double[]{box.minY, box.maxY}) {
				for (double fz : new double[]{box.minZ, box.maxZ}) {
					HitResult r = mc.level.clip(new ClipContext(centre, new Vec3(fx, fy, fz), Block.COLLIDER, Fluid.NONE, target));
					if (r.getType() == Type.MISS) {
						hits++;
					}

					total++;
				}
			}
		}

		return total == 0 ? 0.0 : (double)hits / total;
	}

	private static boolean isBindPressed(Minecraft mc, String name) {
		return dev.feintclient.core.client.input.BindStrings.isDown(name);
	}

	private InteractionResult useItemOn(Minecraft mc, BlockHitResult hit) {
		InteractionResult result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
		if (result.consumesAction()) {
			dev.feintclient.core.client.compat.Players.swing(mc.player, InteractionHand.MAIN_HAND);
			setRightClickDelay(mc, 4);
		}

		return result;
	}

	private void suppressVanillaRmb(Minecraft mc) {
		AccessorCompat.setClickCount(mc.options.keyUse, 0);
		setRightClickDelay(mc, 4);
	}

	private void setRightClickDelay(Minecraft mc, int value) {
		if (mc != null) {
			try {
				((dev.feintclient.core.client.mixin.MinecraftClickDelayAccessor) mc).feint$setRightClickDelay(value);
			} catch (RuntimeException ignored) {
			}
		}
	}

	private static BlockHitResult crosshairBlock(Minecraft mc) {
		return mc.hitResult instanceof BlockHitResult b && b.getType() == Type.BLOCK ? b : null;
	}

	private static boolean isAnchor(Minecraft mc, BlockPos pos) {
		return pos != null && mc.level.getBlockState(pos).is(Blocks.RESPAWN_ANCHOR);
	}

	private static int charge(Minecraft mc, BlockPos pos) {
		return !isAnchor(mc, pos) ? 0 : (Integer)mc.level.getBlockState(pos).getValue(RespawnAnchorBlock.CHARGE);
	}

	private void resetState() {
		stage = AutoAnchor.Stage.IDLE;
		silentSeq = false;
		anchorPos = null;
		shieldPos = null;
		chargedAt = -1;
		stageStart = ticks;
	}

	private void restoreSlotNow(Minecraft mc) {
		if (savedSlot >= 0 && mc.player != null) {
			InventoryHelper.setSelected(mc.player.getInventory(), savedSlot);
		}

		savedSlot = -1;
	}

	private static int findSlot(Minecraft mc, Item item) {
		Inventory inv = mc.player.getInventory();
		int held = InventoryHelper.getSelected(inv);
		if (inv.getItem(held).is(item)) {
			return held;
		}

		for (int i = 0; i < 9; i++) {
			if (inv.getItem(i).is(item)) {
				return i;
			}
		}

		return -1;
	}

	private static int findNonGlowstoneSlot(Minecraft mc) {
		Inventory inv = mc.player.getInventory();

		for (int i = 0; i < 9; i++) {
			if (!inv.getItem(i).is(Items.GLOWSTONE)) {
				return i;
			}
		}

		return -1;
	}

	private void swapTo(Minecraft mc, int slot) {
		Inventory inv = mc.player.getInventory();
		int cur = InventoryHelper.getSelected(inv);
		if (cur != slot) {
			if (savedSlot == -1) {
				savedSlot = cur;
			}

			InventoryHelper.setSelected(inv, slot);
		}
	}

	private static float[] lookAngles(Vec3 eyes, Vec3 target) {
		Vec3 d = target.subtract(eyes);
		double h = Math.sqrt(d.x * d.x + d.z * d.z);
		return new float[]{(float)(Math.atan2(d.x * -1.0, d.z) * 180.0 / Math.PI), (float)(Math.atan2(d.y, h) * -1.0 * 180.0 / Math.PI)};
	}

	private static float wrapDegrees(float a) {
		a %= 360.0F;
		if (a >= 180.0F) {
			a -= 360.0F;
		}

		if (a < -180.0F) {
			a += 360.0F;
		}

		return a;
	}

	private static double sq(double v) {
		return v * v;
	}

	private record Click(BlockHitResult hit, float yaw, float pitch) {
	}

	private enum Stage {
		IDLE,
		PLACE_ANCHOR,
		CHARGE,
		SHIELD,
		EXPLODE,
		DONE;
	}
}
