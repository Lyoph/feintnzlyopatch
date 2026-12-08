package dev.feintclient.core.client.modules.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import dev.feintclient.core.client.event.FrameEvents;
import dev.feintclient.core.client.event.WorldRenderEvent;
import dev.feintclient.core.client.util.Friends;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.modules.client.CustomRotations;
import dev.feintclient.core.client.render.WorldDraw;
import dev.feintclient.core.client.util.InventoryHelper;
import dev.feintclient.core.client.util.ColorStrings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class CartAssist extends SchemaModule {
	private static final double FACE_MARGIN = 0.05;
	private static final int MAX_SIM_TICKS = 200;
	private static final int STAGE_TIMEOUT = 30;
	private static final Item[] RAILS = new Item[]{Items.RAIL, Items.POWERED_RAIL, Items.DETECTOR_RAIL, Items.ACTIVATOR_RAIL};
	private static final Field RIGHT_CLICK_DELAY_FIELD;
	private final Random rng = new Random();
	private final Set<Integer> seenArrows = new HashSet<>();
	private final Map<Integer, Integer> arrowFirstSeen = new HashMap<>();
	private static final int FIRE_WAIT_TICKS = 6;
	private boolean wasUsingBow = false;
	private int bowTicks = 0;
	private boolean bowFlame = false;
	private CartAssist.Stage stage = CartAssist.Stage.IDLE;
	private BlockPos railPos = null;
	private int arrowId = -1;
	private int landTicks = 0;
	private int jobStart = 0;
	private int ticks = 0;
	private int stageStart = 0;
	private long actAfterMs = 0L;
	private CartAssist.Click click = null;
	private int savedSlot = -1;
	private int lastSetSlot = -1;
	private long swapBackAt = 0L;
	private boolean aiming = false;
	private boolean aimSilent = true;
	private float aimYaw;
	private float aimPitch;

	public CartAssist() {
		super("Cart Assist", "Combat");
		FrameEvents.register(this::onFrame);
		WorldRenderEvent.register(this::onWorldRender);
	}

	@Override
	public void onEnable() {
		reset();
		seenArrows.clear();
		arrowFirstSeen.clear();
		wasUsingBow = false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (isArrow(e)) {
					seenArrows.add(e.getId());
				}
			}
		}
	}

	@Override
	public void onDisable() {
		restoreSlot(Minecraft.getInstance());
		stopAim();
		reset();
	}

	private void reset() {
		stage = CartAssist.Stage.IDLE;
		railPos = null;
		arrowId = -1;
		click = null;
		swapBackAt = 0L;
	}

	private void onFrame() {
		if (isEnabled() && aiming && aimSilent) {
			AimAssist.setSilentRotation(aimYaw, aimPitch);
		}
	}

	@Override
	public void onTick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.level != null && mc.gameMode != null) {
			this.ticks++;
			long now = System.currentTimeMillis();
			if (savedSlot != -1 && lastSetSlot != -1 && InventoryHelper.getSelected(mc.player.getInventory()) != lastSetSlot) {
				savedSlot = -1;
				swapBackAt = 0L;
			}

			boolean usingBow = mc.player.isUsingItem() && mc.player.getUseItem().is(Items.BOW);
			boolean released = !usingBow && wasUsingBow;
			if (usingBow) {
				bowTicks = mc.player.getTicksUsingItem();
				bowFlame = hasFlame(mc, mc.player.getUseItem());
			}

			wasUsingBow = usingBow;
			if (stage != CartAssist.Stage.IDLE && stage != CartAssist.Stage.DONE) {
				scanArrows(mc, now);
			} else {
				if (swapBackAt > 0L && now >= swapBackAt) {
					restoreSlot(mc);
				}

				if (stage == CartAssist.Stage.DONE) {
					stopAim();
					stage = CartAssist.Stage.IDLE;
				}

				if (released && bowFlame) {
					onBowRelease(mc, now);
				}

				scanArrows(mc, now);
				if (stage == CartAssist.Stage.IDLE) {
					return;
				}
			}

			if (mc.screen == null) {
				if (this.ticks - stageStart > 30 || this.ticks - jobStart > landTicks + 3) {
					finish();
				} else if (now >= actAfterMs) {
					switch (stage) {
						case RAIL:
							tickRail(mc, now);
							break;
						case CART:
							tickCart(mc, now);
					}
				}
			}
		} else {
			seenArrows.clear();
		}
	}

	private void scanArrows(Minecraft mc, long now) {
		Set<Integer> alive = new HashSet<>();

		for (Entity e : mc.level.entitiesForRendering()) {
			if (isArrow(e)) {
				int id = e.getId();
				alive.add(id);
				if (!seenArrows.contains(id)) {
					arrowFirstSeen.putIfAbsent(id, this.ticks);
					if (!(e instanceof TraceableEntity te && te.getOwner() == mc.player)) {
						seenArrows.add(id);
					} else if (!e.isOnFire()) {
						if (this.ticks - arrowFirstSeen.get(id) > 6) {
							seenArrows.add(id);
						}
					} else {
						seenArrows.add(id);
						if (stage == CartAssist.Stage.IDLE) {
							tryStart(mc, now, predict(mc, e.position(), e.getDeltaMovement(), e), 0);
						}
					}
				}
			}
		}

		seenArrows.retainAll(alive);
		arrowFirstSeen.keySet().retainAll(alive);
	}

	private void onBowRelease(Minecraft mc, long now) {
		float f = bowTicks / 20.0F;
		f = (f * f + f * 2.0F) / 3.0F;
		if (f > 1.0F) {
			f = 1.0F;
		}

		if (!(f < 0.1F)) {
			LocalPlayer p = mc.player;
			Vec3 start = new Vec3(p.getX(), p.getEyeY() - 0.1, p.getZ());
			Vec3 dir = AimAssist.getRotationVector(p.getXRot(), p.getYRot());
			Vec3 mv = p.getDeltaMovement();
			Vec3 vel = dir.scale(f * 3.0).add(mv.x, p.onGround() ? 0.0 : mv.y, mv.z);
			int pingTicks = 0;

			try {
				if (mc.getConnection() != null) {
					PlayerInfo info = mc.getConnection().getPlayerInfo(p.getUUID());
					if (info != null) {
						pingTicks = Math.max(0, info.getLatency() / 50);
					}
				}
			} catch (Throwable ignored) {
			}

			tryStart(mc, now, predict(mc, start, vel, p), pingTicks);
		}
	}

	private void tryStart(Minecraft mc, long now, CartAssist.Landing land, int extraTicks) {
		if (land != null && land.ticks >= 1) {
			if (validRailSpot(mc, land.pos)) {
				if (findSlot(mc, Items.TNT_MINECART) >= 0) {
					if (!hasTntCart(mc, land.pos)) {
						boolean hasRail = isRail(mc, land.pos);
						if (hasRail || findRailSlot(mc) >= 0) {
							if (hasRail || findPlacement(mc, land.pos) != null) {
								if (!hasRail || railClick(mc, land.pos) != null) {
									railPos = land.pos;
									landTicks = land.ticks + extraTicks;
									jobStart = this.ticks;
									click = null;
									setStage(hasRail ? CartAssist.Stage.CART : CartAssist.Stage.RAIL);
									actAfterMs = now + (getSetting("Humanize", true) ? randomMs("Reaction Delay", 0, 30) : 0L);
								}
							}
						}
					}
				}
			}
		}
	}

	private static boolean hasFlame(Minecraft mc, ItemStack bow) {
		try {
			Registry<Enchantment> reg = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			Reference<Enchantment> flame = (Reference<Enchantment>)reg.get(Enchantments.FLAME).orElse(null);
			return flame != null && EnchantmentHelper.getItemEnchantmentLevel(flame, bow) > 0;
		} catch (Throwable t) {
			return false;
		}
	}

	private void tickRail(Minecraft mc, long now) {
		if (isRail(mc, railPos)) {
			setStage(CartAssist.Stage.CART);
			click = null;
		} else if (!mc.level.getBlockState(railPos).canBeReplaced()) {
			finish();
		} else {
			int slot = findRailSlot(mc);
			if (slot < 0) {
				finish();
			} else {
				if (click == null) {
					click = findPlacement(mc, railPos);
				}

				if (click == null) {
					finish();
				} else {
					select(mc, slot);
					BlockHitResult hit = aimAndRay(mc, click);
					if (hit != null) {
						if (hit.getBlockPos().equals(click.hit().getBlockPos()) && hit.getDirection() == click.hit().getDirection()) {
							if (use(mc, hit)) {
								setStage(CartAssist.Stage.CART);
								click = null;
								actAfterMs = now + (getSetting("Humanize", true) ? randomMs("Place Delay", 0, 40) : randomMs("Place Delay", 0, 0));
							}
						}
					}
				}
			}
		}
	}

	private void tickCart(Minecraft mc, long now) {
		if (!isRail(mc, railPos)) {
			finish();
		} else if (hasTntCart(mc, railPos)) {
			finish();
		} else {
			int slot = findSlot(mc, Items.TNT_MINECART);
			if (slot < 0) {
				finish();
			} else {
				if (click == null) {
					click = railClick(mc, railPos);
				}

				if (click == null) {
					finish();
				} else {
					select(mc, slot);
					BlockHitResult hit = aimAndRay(mc, click);
					if (hit != null && hit.getBlockPos().equals(railPos)) {
						if (use(mc, hit)) {
							finish();
						}
					}
				}
			}
		}
	}

	private void finish() {
		stage = CartAssist.Stage.DONE;
		click = null;
		if (savedSlot != -1 && getSetting("Swap Back", true)) {
			swapBackAt = System.currentTimeMillis() + randomMs("Swap Back Delay", 50, 150);
		} else if (!getSetting("Swap Back", true)) {
			savedSlot = -1;
		}
	}

	private void setStage(CartAssist.Stage s) {
		stage = s;
		stageStart = this.ticks;
	}

	private CartAssist.Landing predict(Minecraft mc, Vec3 start, Vec3 vel, Entity self) {
		Vec3 pos = start;
		Vec3 v = vel;

		for (int t = 1; t <= 200; t++) {
			Vec3 next = pos.add(v);
			BlockHitResult bh = mc.level.clip(new ClipContext(pos, next, Block.COLLIDER, Fluid.NONE, self));
			Vec3 end = bh.getType() == Type.BLOCK ? bh.getLocation() : next;
			LivingEntity hitEntity = null;
			double best = Double.MAX_VALUE;
			AABB sweep = new AABB(pos, end).inflate(1.0);

			for (Entity e : mc.level.getEntities(self, sweep, en -> en instanceof LivingEntity && en != mc.player && en.isAlive() && !Friends.isProtected(en))) {
				Optional<Vec3> c = e.getBoundingBox().inflate(0.3).clip(pos, end);
				if (!c.isEmpty()) {
					double d = pos.distanceToSqr(c.get());
					if (d < best) {
						best = d;
						hitEntity = (LivingEntity)e;
					}
				}
			}

			if (hitEntity != null) {
				BlockPos feet = BlockPos.containing(hitEntity.getX(), hitEntity.getY() + 0.01, hitEntity.getZ());
				return new CartAssist.Landing(feet, t);
			}

			if (bh.getType() == Type.BLOCK) {
				BlockPos at = spotFromHit(mc, bh);
				return at == null ? null : new CartAssist.Landing(at, t);
			}

			pos = next;
			boolean water = !mc.level.getFluidState(BlockPos.containing(pos)).isEmpty();
			v = v.scale(water ? 0.6 : 0.99).add(0.0, -0.05, 0.0);
			if (pos.y < mc.level.getMinY() - 8) {
				return null;
			}
		}

		return null;
	}

	private static BlockPos spotFromHit(Minecraft mc, BlockHitResult bh) {
		Direction face = bh.getDirection();
		if (face == Direction.DOWN) {
			return null;
		}

		if (face == Direction.UP) {
			return bh.getBlockPos().above();
		}

		BlockPos p = bh.getBlockPos().relative(face);

		for (int i = 0; i < 4; i++) {
			if (sturdyTop(mc, p.below())) {
				return p;
			}

			p = p.below();
		}

		return null;
	}

	private static boolean sturdyTop(Minecraft mc, BlockPos pos) {
		return mc.level.getBlockState(pos).isFaceSturdy(mc.level, pos, Direction.UP);
	}

	private static boolean isArrow(Entity e) {
		return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().endsWith("arrow");
	}

	private static boolean isRail(Minecraft mc, BlockPos pos) {
		return mc.level.getBlockState(pos).getBlock() instanceof BaseRailBlock;
	}

	private boolean validRailSpot(Minecraft mc, BlockPos pos) {
		BlockState st = mc.level.getBlockState(pos);
		if (!(st.getBlock() instanceof BaseRailBlock)) {
			if (!st.canBeReplaced() || !st.getFluidState().isEmpty()) {
				return false;
			}

			if (!sturdyTop(mc, pos.below())) {
				return false;
			}
		}

		double reach = Reach.vanillaBlockReach(mc.player);
		return mc.player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= (reach + 0.5) * (reach + 0.5);
	}

	private static boolean hasTntCart(Minecraft mc, BlockPos pos) {
		return !mc.level.getEntities((Entity)null, new AABB(pos).inflate(0.2), e -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals("tnt_minecart") && e.isAlive()).isEmpty();
	}

	private CartAssist.Click findPlacement(Minecraft mc, BlockPos pos) {
		Vec3 eyes = mc.player.getEyePosition();
		double reachSq = sq(Reach.vanillaBlockReach(mc.player));
		CartAssist.Click best = null;
		double bestScore = Double.MAX_VALUE;

		for (Direction dir : Direction.values()) {
			BlockPos support = pos.relative(dir);
			BlockState s = mc.level.getBlockState(support);
			if (s.isSolid() && !s.canBeReplaced() && !s.hasBlockEntity() && s.isCollisionShapeFullBlock(mc.level, support)) {
				CartAssist.Click c = visiblePoint(
					mc,
					eyes,
					reachSq,
					support,
					dir.getOpposite(),
					Vec3.atCenterOf(support).add(dir.getOpposite().getStepX() * 0.5, dir.getOpposite().getStepY() * 0.5, dir.getOpposite().getStepZ() * 0.5)
				);
				if (c != null) {
					double score = angleCost(mc, c) + (dir == Direction.DOWN ? 0 : 5);
					if (score < bestScore) {
						bestScore = score;
						best = c;
					}
				}
			}
		}

		return best;
	}

	private CartAssist.Click railClick(Minecraft mc, BlockPos rail) {
		Vec3 eyes = mc.player.getEyePosition();
		double reachSq = sq(Reach.vanillaBlockReach(mc.player));
		Vec3 top = new Vec3(rail.getX() + 0.5, rail.getY() + 0.0625, rail.getZ() + 0.5);
		return eyes.y <= top.y + 0.05 ? null : visiblePoint(mc, eyes, reachSq, rail, Direction.UP, top);
	}

	private CartAssist.Click visiblePoint(Minecraft mc, Vec3 eyes, double reachSq, BlockPos block, Direction face, Vec3 centre) {
		Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
		if (eyes.subtract(centre).dot(n) < 0.05) {
			return null;
		}

		double jitter = getSetting("Humanize", true) ? Math.max(0, Math.min(100, getSetting("Aim Jitter", 40))) / 100.0 * 0.35 : 0.0;
		List<Vec3> pts = new ArrayList<>();
		if (jitter > 0.0) {
			pts.add(offsetOnFace(centre, face, (rng.nextDouble() * 2.0 - 1.0) * jitter, (rng.nextDouble() * 2.0 - 1.0) * jitter));
		}

		pts.add(centre);
		double[] o = new double[]{-0.3, 0.0, 0.3};

		for (double a : o) {
			for (double b : o) {
				if (a != 0.0 || b != 0.0) {
					pts.add(offsetOnFace(centre, face, a, b));
				}
			}
		}

		for (Vec3 p : pts) {
			if (!(eyes.distanceToSqr(p) > reachSq)) {
				Vec3 end = p.add(p.subtract(eyes).normalize().scale(0.05));
				BlockHitResult r = mc.level.clip(new ClipContext(eyes, end, Block.OUTLINE, Fluid.NONE, mc.player));
				if (r.getType() == Type.BLOCK
					&& r.getBlockPos().equals(block)
					&& (face == Direction.UP && mc.level.getBlockState(block).getBlock() instanceof BaseRailBlock || r.getDirection() == face)) {
					float[] rot = lookAt(eyes, p);
					return new CartAssist.Click(new BlockHitResult(p, face, block, false), rot[0], rot[1]);
				}
			}
		}

		return null;
	}

	private static Vec3 offsetOnFace(Vec3 c, Direction face, double a, double b) {
		return switch (face.getAxis()) {
			case X -> c.add(0.0, a, b);
			case Y -> c.add(a, 0.0, b);
			case Z -> c.add(a, b, 0.0);
			default -> throw new MatchException(null, null);
		};
	}

	private BlockHitResult aimAndRay(Minecraft mc, CartAssist.Click c) {
		boolean silent = getSetting("Silent Rotations", true);
		float[] sent = null;
		if (aiming && aimSilent == silent) {
			sent = silent ? new float[]{aimYaw, aimPitch} : new float[]{mc.player.getYRot(), mc.player.getXRot()};
		}

		float fromYaw;
		float fromPitch;
		if (aiming && aimSilent == silent) {
			fromYaw = aimYaw;
			fromPitch = aimPitch;
		} else {
			fromYaw = mc.player.getYRot();
			fromPitch = mc.player.getXRot();
		}

		float speed = Math.max(1.0F, getSetting("Rotation Speed", 180.0F));
		if (getSetting("Humanize", true)) {
			float var = Math.max(0, Math.min(100, getSetting("Speed Variation", 20))) / 100.0F;
			speed *= 1.0F + (rng.nextFloat() * 2.0F - 1.0F) * var;
		}

		float newYaw = step(fromYaw, c.yaw(), speed);
		float newPitch = Mth.clamp(step(fromPitch, c.pitch(), speed), -90.0F, 90.0F);
		float[] cr = CustomRotations.shape(this, fromYaw, fromPitch, c.yaw(), c.pitch(), newYaw, newPitch);
		newYaw = cr[0];
		newPitch = Mth.clamp(cr[1], -90.0F, 90.0F);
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

	private static BlockHitResult rayFrom(Minecraft mc, float yaw, float pitch) {
		Vec3 eyes = mc.player.getEyePosition();
		Vec3 end = eyes.add(AimAssist.getRotationVector(pitch, yaw).scale(Reach.vanillaBlockReach(mc.player)));
		BlockHitResult r = mc.level.clip(new ClipContext(eyes, end, Block.OUTLINE, Fluid.NONE, mc.player));
		return r.getType() == Type.BLOCK ? r : null;
	}

	private boolean use(Minecraft mc, BlockHitResult hit) {
		setRightClickDelay(mc, 0);
		InteractionResult res = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
		setRightClickDelay(mc, 4);
		if (!res.consumesAction()) {
			return false;
		}

		dev.feintclient.core.client.compat.Players.swing(mc.player, InteractionHand.MAIN_HAND);
		return true;
	}

	private void select(Minecraft mc, int slot) {
		Inventory inv = mc.player.getInventory();
		int cur = InventoryHelper.getSelected(inv);
		if (cur != slot) {
			if (savedSlot == -1) {
				savedSlot = cur;
			}

			InventoryHelper.setSelected(inv, slot);
		}

		lastSetSlot = slot;
		swapBackAt = 0L;
	}

	private void restoreSlot(Minecraft mc) {
		if (savedSlot >= 0 && mc.player != null) {
			InventoryHelper.setSelected(mc.player.getInventory(), savedSlot);
		}

		savedSlot = -1;
		lastSetSlot = -1;
		swapBackAt = 0L;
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

	private static int findRailSlot(Minecraft mc) {
		Inventory inv = mc.player.getInventory();
		int held = InventoryHelper.getSelected(inv);

		for (Item r : RAILS) {
			if (inv.getItem(held).is(r)) {
				return held;
			}
		}

		for (int i = 0; i < 9; i++) {
			ItemStack s = inv.getItem(i);

			for (Item r : RAILS) {
				if (s.is(r)) {
					return i;
				}
			}
		}

		return -1;
	}

	private void onWorldRender(PoseStack ps, float partialTick) {
		if (isEnabled() && getSetting("Render", true)) {
			if (railPos != null && (stage == CartAssist.Stage.RAIL || stage == CartAssist.Stage.CART)) {
				int rgb = ColorStrings.resolveRgb(getSetting("Render Color", "#ff5533"), 16733491, false);
				AABB box = new AABB(
					railPos.getX(), railPos.getY(), railPos.getZ(), railPos.getX() + 1, railPos.getY() + 0.125, railPos.getZ() + 1
				);
				WorldDraw.drawBoxes(ps, List.of(box), 1426063360 | rgb & 16777215, -587202560 | rgb & 16777215, true, true);
			}
		}
	}

	private float angleCost(Minecraft mc, CartAssist.Click c) {
		float y = aiming ? aimYaw : mc.player.getYRot();
		float p = aiming ? aimPitch : mc.player.getXRot();
		return Math.abs(Mth.wrapDegrees(c.yaw() - y)) + Math.abs(c.pitch() - p);
	}

	private static float step(float from, float to, float max) {
		float d = Mth.wrapDegrees(to - from);
		return Math.abs(d) <= max ? from + d : from + Math.signum(d) * max;
	}

	private static float[] lookAt(Vec3 eyes, Vec3 p) {
		Vec3 d = p.subtract(eyes);
		double h = Math.sqrt(d.x * d.x + d.z * d.z);
		return new float[]{(float)(Math.atan2(-d.x, d.z) * 180.0 / Math.PI), (float)(Math.atan2(d.y, h) * -180.0 / Math.PI)};
	}

	private long randomMs(String key, int loDef, int hiDef) {
		int lo = getSetting(key + "_lo", loDef);
		int hi = getSetting(key + "_hi", hiDef);
		return hi <= lo ? Math.max(0, lo) : lo + rng.nextInt(hi - lo + 1);
	}

	private static void setRightClickDelay(Minecraft mc, int v) {
		if (mc != null) {
			try {
				((dev.feintclient.core.client.mixin.MinecraftClickDelayAccessor) mc).feint$setRightClickDelay(v);
			} catch (RuntimeException ignored) {
			}
		}
	}

	private static double sq(double v) {
		return v * v;
	}

	static {
		Field f = null;

		try {
			f = dev.feintclient.core.client.util.AccessorCompat.noField();
			f.setAccessible(true);
		} catch (NoSuchFieldException ignored) {
		}

		RIGHT_CLICK_DELAY_FIELD = f;
	}

	private record Click(BlockHitResult hit, float yaw, float pitch) {
	}

	private record Landing(BlockPos pos, int ticks) {
	}

	private enum Stage {
		IDLE,
		RAIL,
		CART,
		DONE;
	}
}
