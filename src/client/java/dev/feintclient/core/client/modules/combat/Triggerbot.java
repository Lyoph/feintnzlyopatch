package dev.feintclient.core.client.modules.combat;

import java.util.Random;
import dev.feintclient.core.client.event.AttackStartEvent;
import dev.feintclient.core.client.event.AttackEvents;
import dev.feintclient.core.client.util.Friends;
import dev.feintclient.core.client.modules.SchemaModule;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;

public class Triggerbot extends SchemaModule {
	private final Minecraft mc = Minecraft.getInstance();
	private final Random rng = new Random();
	private boolean waiting = false;
	private long fireAtMs = -1L;

	public Triggerbot() {
		super("Triggerbot", "Combat");
	}

	@Override
	public void onDisable() {
		waiting = false;
		fireAtMs = -1L;
		if (!AimAssist.isActive()) {
			AimAssist.clearCurrentTarget();
		}
	}

	@Override
	public void onTick() {
		if (mc.player != null && mc.level != null) {
			if (!getSetting("Not in GUI", true) || mc.screen == null) {
				if (!getSetting("Not While Using", true) || !mc.player.isUsingItem()) {
					if (getSetting("Require Mousedown", false)) {
						boolean mouseHeld = dev.feintclient.core.client.compat.Input.isMouseDown(mc.getWindow(), com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
						if (!mouseHeld) {
							resetWait();
							return;
						}
					}

					HitResult hit = mc.hitResult;
					if (hit != null && hit.getType() == Type.ENTITY) {
						if (((EntityHitResult)hit).getEntity() instanceof LivingEntity living) {
							if (living != mc.player && living.isAlive() && !Friends.isProtected(living)) {
								if (!AimAssist.isActive()) {
									AimAssist.setCurrentTarget(living);
								}

								if (getSetting("Only Weapon", false) && !isWeapon(mc.player.getMainHandItem())) {
									resetWait();
								} else if (getSetting("Check Shielding", true) && living.isBlocking()) {
									resetWait();
								} else {
									float coolLo = getSetting("Cooldown Threshold_lo", 0.9F);
									float coolHi = getSetting("Cooldown Threshold_hi", 1.0F);
									float needed = coolLo + rng.nextFloat() * Math.max(0.0F, coolHi - coolLo);
									if (mc.player.getAttackStrengthScale(0.0F) < needed) {
										resetWait();
									} else if (getSetting("Prioritize Criticals", true) && !canCrit()) {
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
											HitResult reHit = mc.hitResult;
											if (reHit != null && reHit.getType() == Type.ENTITY) {
												Entity e = ((EntityHitResult)reHit).getEntity();
												if (e instanceof LivingEntity && e.isAlive() && e != mc.player && !Friends.isProtected(e)) {
													attack(e);
												}
											}

											waiting = false;
											fireAtMs = -1L;
										}
									}
								}
							} else {
								resetWait();
								if (!AimAssist.isActive()) {
									AimAssist.clearCurrentTarget();
								}
							}
						} else {
							resetWait();
							if (!AimAssist.isActive()) {
								AimAssist.clearCurrentTarget();
							}
						}
					} else {
						resetWait();
						if (!AimAssist.isActive()) {
							AimAssist.clearCurrentTarget();
						}
					}
				}
			}
		}
	}

	private boolean canCrit() {
		if (mc.player == null) {
			return false;
		} else if (mc.player.onGround()) {
			return true;
		} else if (mc.player.isInWater() || mc.player.isInLava()) {
			return false;
		} else {
			return mc.player.isPassenger() ? false : mc.player.getDeltaMovement().y <= -0.1;
		}
	}

	private boolean isWeapon(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		} else {
			Item item = stack.getItem();
			if (item instanceof TridentItem) {
				return true;
			} else {
				String id = BuiltInRegistries.ITEM.getKey(item).toString();
				if (stack.is(ItemTags.SWORDS)) {
					return true;
				} else {
					return stack.is(ItemTags.AXES) ? true : stack.is(ItemTags.MACE_ENCHANTABLE);
				}
			}
		}
	}

	private void attack(Entity target) {
		if (mc.gameMode != null && mc.player != null) {
			AttackEvents.fire(new AttackStartEvent(mc.player, target));
			mc.gameMode.attack(mc.player, target);
			dev.feintclient.core.client.compat.Players.swing(mc.player, InteractionHand.MAIN_HAND);
		}
	}

	private void resetWait() {
		waiting = false;
		fireAtMs = -1L;
	}
}
