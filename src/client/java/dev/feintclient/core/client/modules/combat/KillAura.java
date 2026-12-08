package dev.feintclient.core.client.modules.combat;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import dev.feintclient.core.client.event.AttackStartEvent;
import dev.feintclient.core.client.event.AttackEvents;
import dev.feintclient.core.client.event.FrameEvents;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.modules.client.CustomRotations;
import dev.feintclient.core.client.modules.player.Targets;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class KillAura extends SchemaModule {
	private static volatile KillAura INSTANCE;
	private final Random rng = new Random();
	private long lastFrameTime = -1L;
	private boolean rotating = false;
	private LivingEntity humanTarget = null;
	private final double[] goal = new double[]{0.5, 0.65, 0.5};
	private final double[] point = new double[]{0.5, 0.65, 0.5};
	private final double[] pointVel = new double[]{0.0, 0.0, 0.0};
	private long nextPointAtMs = 0L;
	private long reactUntilMs = -1L;
	private float yawVel = 0.0F;
	private float pitchVel = 0.0F;
	/** How fast the wanted aim angle itself is turning (deg/s), smoothed; fed forward so the aim keeps up with it. */
	private double yawRate = 0.0;
	private double pitchRate = 0.0;
	private float lastTargetYaw = Float.NaN;
	private float lastTargetPitch = Float.NaN;
	private double speedMul = 1.0;
	private double speedMulGoal = 1.0;
	private long nextSpeedAtMs = 0L;
	private final double[] phases = new double[24];
	private volatile LivingEntity target = null;
	private boolean waiting = false;
	private long fireAtMs = -1L;

	public KillAura() {
		super("Kill Aura", "Combat");
		INSTANCE = this;

		for (int i = 0; i < phases.length; i++) {
			phases[i] = rng.nextDouble() * Math.PI * 2.0;
		}

		FrameEvents.register(this::onRenderFrame);
	}

	public static boolean isActive() {
		KillAura i = INSTANCE;
		return i != null && i.isEnabled();
	}

	public static LivingEntity getTarget() {
		KillAura i = INSTANCE;
		return i == null ? null : i.target;
	}

	@Override
	public void onEnable() {
		lastFrameTime = -1L;
		resetWait();
	}

	@Override
	public void onDisable() {
		target = null;
		resetWait();
		AimAssist.releaseSharedTarget();
	}

	private void onRenderFrame() {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		long deltaMs = lastFrameTime < 0L ? 1L : Math.min(now - lastFrameTime, 100L);
		lastFrameTime = now;
		if (mc.player == null || mc.level == null) {
			rotating = false;
			target = null;
			AimAssist.releaseSharedTarget();
		} else if (!isEnabled()) {
			target = null;
			humanTarget = null;
			AimAssist.releaseSharedTarget();
			if (rotating) {
				returnToCamera(mc, deltaMs);
			}
		} else if (!canRun(mc)) {
			target = null;
			humanTarget = null;
			AimAssist.releaseSharedTarget();
			if (rotating) {
				returnToCamera(mc, deltaMs);
			}
		} else {
			LivingEntity t = findTarget(mc);
			target = t;
			if (t == null) {
				humanTarget = null;
				AimAssist.releaseSharedTarget();
				if (rotating) {
					returnToCamera(mc, deltaMs);
				}
			} else {
				AimAssist.setCurrentTarget(t);
				boolean human = getSetting("Humanize", true);
				String aimMode = getSetting("Aim At", "Dynamic");
				double dt = Math.min(deltaMs, 50L) / 1000.0;
				double tSec = System.nanoTime() / 1.0E9;
				if (t != humanTarget) {
					boolean wasLocked = humanTarget != null && rotating;
					humanTarget = t;
					pickGoal(aimMode);
					nextPointAtMs = now + randRange("Point Change", 500, 1400);
					if (human) {
						long react = randRange("Reaction Delay", 60, 180);
						reactUntilMs = now + (wasLocked ? react / 2L : react);
					} else {
						reactUntilMs = -1L;
					}

					if (!wasLocked) {
						yawVel = 0.0F;
						pitchVel = 0.0F;
					}

					this.yawRate = 0.0;
					pitchRate = 0.0;
					lastTargetYaw = Float.NaN;
				}

				if (human && now < reactUntilMs) {
					if (rotating) {
						AimAssist.setSilentRotation(AimAssist.getSilentServerYaw(), AimAssist.getSilentServerPitch());
					}
				} else {
					Vec3 eyes = mc.player.getEyePosition();
					Vec3 aimPos = human ? humanPoint(t, eyes, aimMode, now, dt, tSec) : aimPoint(t, eyes);
					// The rotation goes to the server with the next movement packet, after both of you have moved another
					// tick; aim there. Matters most with Speed, where you cover a lot of ground every tick.
					Vec3 rel = leadOffset(mc, t);
					Vec3 delta = aimPos.add(rel).subtract(eyes);
					if (!(delta.lengthSqr() < 1.0E-6)) {
						double hDist = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
						float currentYaw;
						float currentPitch;
						if (rotating) {
							currentYaw = AimAssist.getSilentServerYaw();
							currentPitch = AimAssist.getSilentServerPitch();
						} else {
							currentYaw = mc.player.getYRot();
							currentPitch = mc.player.getXRot();
						}

						float maxPitch = getSetting("Max Pitch", 90.0F);
						float targetYaw = hDist < 0.05 ? currentYaw : (float)(Math.atan2(delta.x * -1.0, delta.z) * 180.0 / Math.PI);
						float targetPitch = (float)(Math.atan2(delta.y, Math.max(hDist, 1.0E-4)) * -1.0 * 180.0 / Math.PI);
						float negMaxPitch = maxPitch * -1.0F;
						targetPitch = Math.max(negMaxPitch, Math.min(maxPitch, targetPitch));
						if (Float.isFinite(targetPitch)) {
							if (dt > 1.0E-4 && Float.isFinite(lastTargetYaw)) {
								double ry = wrapDegrees(targetYaw - lastTargetYaw) / dt;
								double rp = (targetPitch - lastTargetPitch) / dt;
								// ignore jumps (a new aim point, teleports); smooth the rest so jitter does not get fed forward
								if (Math.abs(ry) > 2000.0 || Math.abs(rp) > 2000.0) {
									ry = this.yawRate;
									rp = pitchRate;
								}
								double k = Math.min(1.0, dt * 20.0);
								this.yawRate += (ry - this.yawRate) * k;
								pitchRate += (rp - pitchRate) * k;
							}

							lastTargetYaw = targetYaw;
							lastTargetPitch = targetPitch;

							int hSpeed = getSetting("Horizontal Speed", 15);
							int vSpeed = getSetting("Vertical Speed", 15);
							boolean aimH = getSetting("Aim Horizontally", true);
							boolean aimV = getSetting("Aim Vertically", true);
							float newYaw;
							float newPitch;
							if (human) {
								int jit = getSetting("Jitter", 30);
								float jitAmp = jit / 100.0F * 0.8F;
								targetYaw += (float)(noise(tSec, 0) * jitAmp);
								targetPitch += (float)(noise(tSec, 1) * jitAmp * 0.6F);
								int speedVar = getSetting("Speed Variation", 30);
								if (now >= nextSpeedAtMs) {
									nextSpeedAtMs = now + 250L + (long)(rng.nextFloat() * 700.0F);
									speedMulGoal = 1.0 + (rng.nextDouble() * 2.0 - 1.0) * (speedVar / 100.0) * 0.5;
								}

								speedMul = speedMul + (speedMulGoal - speedMul) * Math.min(1.0, dt * 3.0);
								float yawDiff = wrapDegrees(targetYaw - currentYaw);
								float pitchDiff = targetPitch - currentPitch;
								double dist = Math.sqrt((double)yawDiff * yawDiff + (double)pitchDiff * pitchDiff);
								int over = getSetting("Overshoot", 25);
								double zeta = 1.0 - over / 100.0 * 0.45;
								if (dist < 1.5) {
									zeta = 1.0;
								} else if (dist > 35.0) {
									zeta = Math.max(0.5, zeta - 0.08);
								}

								int maxTurnSetting = getSetting("Max Turn Speed", 800);
								double maxTurn = maxTurnSetting * (0.85 + 0.3 * Math.abs(noise(tSec * 0.35, 2)));
								double omegaH = hSpeed * 1.1 * speedMul;
								double omegaV = vSpeed * 1.1 * speedMul;
								int steps = Math.max(1, (int)Math.ceil(dt / 0.008));
								double h = dt / steps;
								double yd = yawDiff;
								double pd = pitchDiff;
								double yv = yawVel;
								double pv = pitchVel;
								double negMaxTurn = maxTurn * -1.0;
								// the error is measured against an angle that keeps moving at yawRate: damp the velocity
								// toward that rate, not toward zero, so a steadily turning target is tracked with no lag
								double fy = this.yawRate;
								double fp = pitchRate;
								double movedY = 0.0;
								double movedP = 0.0;

								for (int i = 0; i < steps; i++) {
									if (aimH) {
										double yvNext = yv + (omegaH * omegaH * yd + 2.0 * zeta * omegaH * (fy - yv)) * h;
										yv = Math.max(negMaxTurn, Math.min(maxTurn, yvNext));
										yd += (fy - yv) * h;
										movedY += yv * h;
									} else {
										yv = 0.0;
									}

									if (aimV) {
										double pvNext = pv + (omegaV * omegaV * pd + 2.0 * zeta * omegaV * (fp - pv)) * h;
										pv = Math.max(negMaxTurn, Math.min(maxTurn, pvNext));
										pd += (fp - pv) * h;
										movedP += pv * h;
									} else {
										pv = 0.0;
									}
								}

								yawVel = (float)yv;
								pitchVel = (float)pv;
								newYaw = aimH ? (float)(currentYaw + movedY) : currentYaw;
								newPitch = aimV ? (float)(currentPitch + movedP) : currentPitch;
							} else {
								float yawDiff = wrapDegrees(targetYaw - currentYaw);
								float pitchDiff = wrapDegrees(targetPitch - currentPitch);
								float yawStep = clampAbs(yawDiff * (hSpeed / 20.0F) * ((float)deltaMs / 50.0F), Math.abs(yawDiff))
									+ (float)(this.yawRate * dt);
								float pitchStep = clampAbs(pitchDiff * (vSpeed / 20.0F) * ((float)deltaMs / 50.0F), Math.abs(pitchDiff))
									+ (float)(pitchRate * dt);
								newYaw = aimH ? currentYaw + yawStep : currentYaw;
								newPitch = aimV ? currentPitch + pitchStep : currentPitch;
							}

							newPitch = Math.max(-90.0F, Math.min(90.0F, newPitch));
							if (Float.isFinite(newYaw) && Float.isFinite(newPitch)) {
								float[] cr = CustomRotations.shapeAim(
									this, currentYaw, currentPitch, aimH ? targetYaw : currentYaw, aimV ? targetPitch : currentPitch, newYaw, newPitch
								);
								newYaw = cr[0];
								newPitch = Math.max(-90.0F, Math.min(90.0F, cr[1]));
								AimAssist.setSilentRotation(newYaw, newPitch);
								rotating = true;
							}
						}
					}
				}
			}
		}
	}

	private long randRange(String name, int defLo, int defHi) {
		int lo = getSetting(name + "_lo", defLo);
		int hi = getSetting(name + "_hi", defHi);
		return hi <= lo ? Math.max(0, lo) : lo + (long)(rng.nextFloat() * (hi - lo));
	}

	private double noise(double t, int ch) {
		int b = ch * 3 % (phases.length - 2);
		return 0.5 * Math.sin(1.7 * t + phases[b]) + 0.3 * Math.sin(3.1 * t + phases[b + 1]) + 0.2 * Math.sin(7.3 * t + phases[b + 2]);
	}

	private static double clamp(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private void pickGoal(String mode) {
		int rnd = getSetting("Randomization", 40);
		int mg = getSetting("Hitbox Margin", 15);
		double margin = Math.max(0.03, mg / 100.0);
		double vMargin = Math.max(0.04, margin * 0.4);
		double spread = 0.1 + 0.14 * (rnd / 100.0);
		double u = 0.5;
		double w = 0.5;
		double v;
		if ("Center".equals(mode)) {
			v = 0.5;
		} else {
			u = 0.5 + rng.nextGaussian() * spread;
			w = 0.5 + rng.nextGaussian() * spread;
			if ("Head".equals(mode)) {
				v = 0.8 + rng.nextDouble() * 0.17;
			} else if ("Chest".equals(mode)) {
				v = 0.55 + rng.nextDouble() * 0.25;
			} else if ("Legs".equals(mode)) {
				v = 0.08 + rng.nextDouble() * 0.37;
			} else if ("Random".equals(mode)) {
				v = 0.08 + rng.nextDouble() * 0.87;
			} else {
				int wh = Math.max(0, getSetting("Head Weight", 30));
				int wb = Math.max(0, getSetting("Body Weight", 50));
				int wl = Math.max(0, getSetting("Legs Weight", 20));
				int total = wh + wb + wl;
				int r = total <= 0 ? 0 : rng.nextInt(total);
				if (total <= 0) {
					v = 0.55 + rng.nextDouble() * 0.25;
				} else if (r < wh) {
					v = 0.8 + rng.nextDouble() * 0.17;
				} else if (r < wh + wb) {
					v = 0.5 + rng.nextDouble() * 0.3;
				} else {
					v = 0.08 + rng.nextDouble() * 0.4;
				}
			}
		}

		goal[0] = clamp(u, margin, 1.0 - margin);
		goal[1] = clamp(v, vMargin, 1.0 - vMargin);
		goal[2] = clamp(w, margin, 1.0 - margin);
	}

	private Vec3 humanPoint(LivingEntity t, Vec3 eyes, String mode, long nowMs, double dt, double tSec) {
		AABB box = t.getBoundingBox();
		if (nowMs >= nextPointAtMs) {
			pickGoal(mode);
			nextPointAtMs = nowMs + randRange("Point Change", 500, 1400);
		}

		int drift = getSetting("Point Drift", 40);
		double omega = 1.5 + drift / 100.0 * 9.0;
		int steps = Math.max(1, (int)Math.ceil(dt / 0.008));
		double h = dt / steps;

		for (int a = 0; a < 3; a++) {
			for (int i = 0; i < steps; i++) {
				pointVel[a] = pointVel[a] + (omega * omega * (goal[a] - this.point[a]) - 2.0 * omega * pointVel[a]) * h;
				this.point[a] = this.point[a] + pointVel[a] * h;
			}
		}

		int rnd = getSetting("Randomization", 40);
		double sway = 0.035 * (rnd / 100.0);
		double fx = this.point[0] + noise(tSec * 0.6, 2) * sway;
		double fy = this.point[1] + noise(tSec * 0.6, 3) * sway;
		double fz = this.point[2] + noise(tSec * 0.6, 4) * sway;
		fx = clamp(fx, 0.02, 0.98);
		fy = clamp(fy, 0.02, 0.98);
		fz = clamp(fz, 0.02, 0.98);
		if ("Closest".equals(mode)) {
			Vec3 c = aimPoint(t, eyes);
			double dx = (fx - 0.5) * (box.maxX - box.minX) * 0.5;
			double dy = (fy - 0.5) * (box.maxY - box.minY) * 0.25;
			double dz = (fz - 0.5) * (box.maxZ - box.minZ) * 0.5;
			return new Vec3(clamp(c.x + dx, box.minX, box.maxX), clamp(c.y + dy, box.minY, box.maxY), clamp(c.z + dz, box.minZ, box.maxZ));
		} else {
			return new Vec3(box.minX + fx * (box.maxX - box.minX), box.minY + fy * (box.maxY - box.minY), box.minZ + fz * (box.maxZ - box.minZ));
		}
	}

	private void returnToCamera(Minecraft mc, long deltaMs) {
		float visualYaw = mc.player.getYRot();
		float visualPitch = mc.player.getXRot();
		float curYaw = AimAssist.getSilentServerYaw();
		float curPitch = AimAssist.getSilentServerPitch();
		float yawDiff = wrapDegrees(visualYaw - curYaw);
		float pitchDiff = wrapDegrees(visualPitch - curPitch);
		if (Math.abs(yawDiff) < 0.5F && Math.abs(pitchDiff) < 0.5F) {
			rotating = false;
			yawVel = 0.0F;
			pitchVel = 0.0F;
			AimAssist.clearSilentRotation();
		} else {
			int hSpeed = getSetting("Horizontal Speed", 15);
			int vSpeed = getSetting("Vertical Speed", 15);
			float yawStep = clampAbs(yawDiff * (hSpeed / 20.0F) * ((float)deltaMs / 50.0F), Math.abs(yawDiff));
			float pitchStep = clampAbs(pitchDiff * (vSpeed / 20.0F) * ((float)deltaMs / 50.0F), Math.abs(pitchDiff));
			float[] cr = CustomRotations.shape(this, curYaw, curPitch, visualYaw, visualPitch, curYaw + yawStep, curPitch + pitchStep);
			AimAssist.setSilentRotation(cr[0], cr[1]);
			AimAssist.clearSilentRotation();
		}
	}

	@Override
	public void onTick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.gameMode == null) {
			resetWait();
		} else if (!canRun(mc)) {
			resetWait();
		} else {
			LivingEntity t = target;
			if (t == null || !t.isAlive() || t.isRemoved()) {
				resetWait();
			} else if (AutoMace.isEngaged()) {
				// Auto Mace is about to slam: a sword swing now would reset the attack charge and waste the fall
				resetWait();
			} else if (getSetting("Check Shielding", true) && t.isBlocking()) {
				resetWait();
			} else {
				float coolLo = getSetting("Cooldown Threshold_lo", 0.85F);
				float coolHi = getSetting("Cooldown Threshold_hi", 1.0F);
				float needed = coolLo + rng.nextFloat() * Math.max(0.0F, coolHi - coolLo);
				if (mc.player.getAttackStrengthScale(0.0F) < needed) {
					resetWait();
				} else if (getSetting("Prioritize Criticals", true) && !canCrit(mc)) {
					resetWait();
				} else if (!canHit(mc, t)) {
					resetWait();
				} else {
					int delayLo = getSetting("Extra Delay_lo", 0);
					int delayHi = getSetting("Extra Delay_hi", 0);
					long now = System.currentTimeMillis();
					if (!waiting) {
						long extra = delayHi > delayLo ? (long)(rng.nextFloat() * (delayHi - delayLo)) + delayLo : delayLo;
						fireAtMs = now + extra;
						waiting = true;
					}

					if (now >= fireAtMs) {
						attack(mc, t);
						resetWait();
					}
				}
			}
		}
	}

	private boolean canHit(Minecraft mc, LivingEntity t) {
		float attackRangeF = getSetting("Attack Range", 3.0F);
		double attackRange = attackRangeF;
		Vec3 eyes = mc.player.getEyePosition();
		AABB box = t.getBoundingBox();
		Vec3 hitPoint;
		if (getSetting("Only When Aimed", true)) {
			if (!rotating) {
				return false;
			}

			Vec3 dir = AimAssist.getRotationVector(AimAssist.getSilentServerPitch(), AimAssist.getSilentServerYaw());
			Vec3 end = eyes.add(dir.scale(attackRange + 1.0));
			Optional<Vec3> clip = box.clip(eyes, end);
			if (clip.isEmpty()) {
				// the aim leads by a tick of movement, so it may be on where the target is going
				clip = box.move(leadOffset(mc, t)).inflate(0.1).clip(eyes, end).flatMap(p -> Optional.of(closestPoint(box, p)));
			}

			if (clip.isEmpty()) {
				return false;
			}

			hitPoint = clip.get();
		} else {
			hitPoint = closestPoint(box, eyes);
		}

		if (eyes.distanceToSqr(hitPoint) > attackRange * attackRange) {
			return false;
		}

		if (getSetting("Attack Through Walls", false)) {
			return true;
		}

		BlockHitResult block = mc.level.clip(new ClipContext(eyes, hitPoint, Block.OUTLINE, Fluid.NONE, mc.player));
		return block.getType() == Type.MISS;
	}

	private void attack(Minecraft mc, LivingEntity t) {
		AttackEvents.fire(new AttackStartEvent(mc.player, t));
		mc.gameMode.attack(mc.player, t);
		dev.feintclient.core.client.compat.Players.swing(mc.player, InteractionHand.MAIN_HAND);
	}

	private boolean canRun(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			return false;
		} else if (getSetting("Not in GUI", true) && mc.screen != null) {
			return false;
		} else {
			return getSetting("Not While Using", true) && mc.player.isUsingItem()
				? false
				: !getSetting("Only Weapon", false) || isWeapon(mc.player.getMainHandItem());
		}
	}

	private LivingEntity findTarget(Minecraft mc) {
		int range = getSetting("Range", 6);
		double rangeSq = (double)range * range;
		int fov = getSetting("FOV", 360);
		float visualYaw = mc.player.getYRot();
		float visualPitch = mc.player.getXRot();
		Vec3 eyes = mc.player.getEyePosition();
		boolean throughWalls = getSetting("Attack Through Walls", false);
		List<LivingEntity> candidates = StreamSupport.<Entity>stream(mc.level.entitiesForRendering().spliterator(), false)
			.filter(
				e -> e instanceof Player
					&& !AimAssist.isSelfLike(e)
					&& e.isAlive()
					&& !e.isSpectator()
					&& e.distanceToSqr(mc.player) <= rangeSq
					&& !AntiBot.isBot((LivingEntity)e)
					&& (fov >= 360 || withinFov((LivingEntity)e, eyes, visualYaw, visualPitch, fov))
					&& (throughWalls || isVisible(mc, eyes, (LivingEntity)e))
			)
			.map(e -> (LivingEntity)e)
			.collect(Collectors.toList());
		return candidates.isEmpty() ? null : Targets.getTarget(candidates, mc.player);
	}

	private static boolean isVisible(Minecraft mc, Vec3 eyes, LivingEntity e) {
		AABB b = e.getBoundingBox();
		double cx = (b.minX + b.maxX) * 0.5;
		double cz = (b.minZ + b.maxZ) * 0.5;
		double[] ys = new double[]{b.maxY - 0.15, (b.minY + b.maxY) * 0.5, b.minY + 0.25};

		for (double y : ys) {
			BlockHitResult hit = mc.level.clip(new ClipContext(eyes, new Vec3(cx, y, cz), Block.OUTLINE, Fluid.NONE, mc.player));
			if (hit.getType() == Type.MISS) {
				return true;
			}
		}

		return false;
	}

	private boolean withinFov(LivingEntity e, Vec3 eyes, float visualYaw, float visualPitch, int fov) {
		Vec3 aimPos = aimPoint(e, eyes);
		Vec3 d = aimPos.subtract(eyes);
		double h = Math.sqrt(d.x * d.x + d.z * d.z);
		float yaw = (float)(Math.atan2(d.x * -1.0, d.z) * 180.0 / Math.PI);
		float pitch = (float)(Math.atan2(d.y, h) * -1.0 * 180.0 / Math.PI);
		float dy = wrapDegrees(yaw - visualYaw);
		float dp = wrapDegrees(pitch - visualPitch);
		return Math.sqrt(dy * dy + dp * dp) <= fov / 2.0F;
	}

	private Vec3 aimPoint(LivingEntity t, Vec3 eyes) {
		AABB box = t.getBoundingBox();
		if ("Center".equals(getSetting("Aim At", "Closest"))) {
			return new Vec3((box.minX + box.maxX) / 2.0, (box.minY + box.maxY) / 2.0, (box.minZ + box.maxZ) / 2.0);
		}

		if (eyes.x > box.minX - 0.25 && eyes.x < box.maxX + 0.25 && eyes.z > box.minZ - 0.25 && eyes.z < box.maxZ + 0.25) {
			return new Vec3((box.minX + box.maxX) / 2.0, box.minY + (box.maxY - box.minY) * 0.6, (box.minZ + box.maxZ) / 2.0);
		}

		double mx = Math.min(0.08, (box.maxX - box.minX) * 0.25);
		double my = Math.min(0.08, (box.maxY - box.minY) * 0.25);
		double mz = Math.min(0.08, (box.maxZ - box.minZ) * 0.25);
		return new Vec3(
			Math.max(box.minX + mx, Math.min(eyes.x, box.maxX - mx)),
			Math.max(box.minY + my, Math.min(eyes.y, box.maxY - my)),
			Math.max(box.minZ + mz, Math.min(eyes.z, box.maxZ - mz))
		);
	}

	/** One tick of the target's movement relative to yours, from how far each moved last tick. */
	private static Vec3 leadOffset(Minecraft mc, LivingEntity t) {
		double rx = (t.getX() - t.xo) - (mc.player.getX() - mc.player.xo);
		double ry = (t.getY() - t.yo) - (mc.player.getY() - mc.player.yo);
		double rz = (t.getZ() - t.zo) - (mc.player.getZ() - mc.player.zo);
		// a teleport or respawn is not movement to lead
		return rx * rx + ry * ry + rz * rz > 16.0 ? Vec3.ZERO : new Vec3(rx, ry, rz);
	}

	private static Vec3 closestPoint(AABB box, Vec3 p) {
		return new Vec3(Math.max(box.minX, Math.min(p.x, box.maxX)), Math.max(box.minY, Math.min(p.y, box.maxY)), Math.max(box.minZ, Math.min(p.z, box.maxZ)));
	}

	private boolean canCrit(Minecraft mc) {
		if (mc.player.onGround()) {
			return true;
		} else if (mc.player.isInWater() || mc.player.isInLava()) {
			return false;
		} else {
			return mc.player.isPassenger() ? false : mc.player.getDeltaMovement().y <= -0.1;
		}
	}

	private static boolean isWeapon(ItemStack stack) {
		return stack.isEmpty()
			? false
			: stack.getItem() instanceof TridentItem || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.MACE_ENCHANTABLE);
	}

	private void resetWait() {
		waiting = false;
		fireAtMs = -1L;
	}

	private static float wrapDegrees(float angle) {
		angle %= 360.0F;
		if (angle >= 180.0F) {
			angle -= 360.0F;
		}

		if (angle < -180.0F) {
			angle += 360.0F;
		}

		return angle;
	}

	private static float clampAbs(float value, float maxAbs) {
		if (value > maxAbs) {
			return maxAbs;
		}

		float negMax = maxAbs * -1.0F;
		return value < negMax ? negMax : value;
	}
}
