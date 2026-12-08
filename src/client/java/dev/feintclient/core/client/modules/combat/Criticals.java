package dev.feintclient.core.client.modules.combat;

import dev.feintclient.core.client.event.AttackStartEvent;
import dev.feintclient.core.client.event.AttackEvents;
import dev.feintclient.core.client.event.MovementInputEvents;
import dev.feintclient.core.client.util.Friends;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.modules.movement.MoveFix;
import dev.feintclient.core.client.util.AccessorCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

public class Criticals extends SchemaModule {
	private static final String NORMAL = "Normal";
	private static final String STOP_SPRINT = "Stop Sprint";
	private boolean suppressSprint = false;
	private LivingEntity pendingTarget = null;
	private boolean justAttacked = false;

	public Criticals() {
		super("Criticals", "Combat");
		AttackEvents.register(this::onAttack);
		MovementInputEvents.register(this::onMovement);
	}

	@Override
	public void onEnable() {
		suppressSprint = false;
		pendingTarget = null;
		justAttacked = false;
	}

	@Override
	public void onDisable() {
		suppressSprint = false;
		pendingTarget = null;
		justAttacked = false;
	}

	@Override
	public void onTick() {
		justAttacked = false;
		if (pendingTarget != null) {
			Minecraft mc = Minecraft.getInstance();
			LivingEntity t = pendingTarget;
			pendingTarget = null;
			LocalPlayer p = mc.player;
			if (p != null && mc.level != null && mc.gameMode != null && mc.screen == null) {
				if (t.isAlive() && !t.isRemoved()) {
					if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() == t) {
						mc.gameMode.attack(p, t);
						dev.feintclient.core.client.compat.Players.swing(p, InteractionHand.MAIN_HAND);
						justAttacked = true;
					}
				}
			}
		}
	}

	private void onMovement(MoveFix.EventMovementInput e) {
		if (suppressSprint) {
			suppressSprint = false;
			if (isEnabled()) {
				e.sprint = false;
			}
		}
	}

	private void onAttack(AttackStartEvent e) {
		if (isEnabled()) {
			Minecraft mc = Minecraft.getInstance();
			LocalPlayer p = mc.player;
			if (p != null && mc.level != null && mc.screen == null) {
				if (justAttacked) {
					e.cancel();
				} else if (pendingTarget != null) {
					e.cancel();
				} else if (e.getTarget() instanceof LivingEntity living && living.isAlive()) {
					if (!Friends.isProtected(living)) {
						if (canCritHere(p)) {
							String mode = getSetting("Mode", "Normal");
							if ("Stop Sprint".equals(mode)) {
								stopSprintMode(p, e, living);
							} else {
								normalMode(p);
							}
						}
					}
				}
			}
		}
	}

	private void stopSprintMode(LocalPlayer p, AttackStartEvent e, LivingEntity target) {
		if (!p.onGround() && !(p.fallDistance <= 0.0)) {
			if (p.isSprinting()) {
				e.cancel();
				pendingTarget = target;
				p.setSprinting(false);
				suppressSprint = true;
			}
		}
	}

	private void normalMode(LocalPlayer p) {
		dropSprint(p);
		if (p.onGround()) {
			double x = p.getX();
			double y = p.getY();
			double z = p.getZ();
			boolean hc = p.horizontalCollision;
			p.connection.send(new Pos(x, y + 0.0625, z, false, hc));
			p.connection.send(new Pos(x, y, z, false, hc));
		}
	}

	private void dropSprint(LocalPlayer p) {
		if (p.isSprinting()) {
			p.setSprinting(false);
			suppressSprint = true;
			p.connection.send(new ServerboundPlayerCommandPacket(p, Action.STOP_SPRINTING));
			AccessorCompat.setWasSprinting(p, false);
		}
	}

	private boolean canCritHere(LocalPlayer p) {
		if (p.getAbilities().flying || p.isFallFlying() || p.isPassenger()) {
			return false;
		} else {
			return p.isInWater() || p.isInLava() || p.onClimbable() ? false : !p.hasEffect(MobEffects.BLINDNESS);
		}
	}
}
