package dev.feintclient.core.client.modules.combat;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import dev.feintclient.core.client.event.AttackStartEvent;
import dev.feintclient.core.client.event.AttackEvents;
import dev.feintclient.core.client.event.PacketReceiveEvents;
import dev.feintclient.core.client.event.PacketSendEvents;
import dev.feintclient.core.client.event.WorldRenderEvent;
import dev.feintclient.core.client.event.PacketReceiveEvent;
import dev.feintclient.core.client.event.PacketSendEvent;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.render.WorldDraw;
import dev.feintclient.core.client.util.ColorStrings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.StatusOnly;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class FakeLag extends SchemaModule {
	private static final int GHOST_ID = -1337900;
	private static final UUID GHOST_UUID = UUID.fromString("fa4e1a90-0000-4000-8000-000000000001");
	private static FakeLag INSTANCE;
	private final Random rng = new Random();
	private final Deque<Packet<?>> queue = new ArrayDeque<>();
	private FakeLag.Phase phase = FakeLag.Phase.HOLDING;
	private long phaseStart = 0L;
	private float holdDur = 0.0F;
	private float lastHealth = -1.0F;
	private volatile boolean releasing = false;
	private Vec3 serverPos = null;
	private float serverYaw = 0.0F;
	private float serverPitch = 0.0F;
	private RemotePlayer ghost;
	private ClientLevel ghostLevel;

	public FakeLag() {
		super("Fake Lag", "Combat");
		INSTANCE = this;
		PacketSendEvents.register(this::onPacketSend);
		PacketReceiveEvents.register(this::onPacketReceive);
		AttackEvents.register(this::onAttack);
		WorldRenderEvent.register(this::onWorldRender);
	}

	public static boolean isGhost(Entity e) {
		FakeLag f = INSTANCE;
		return f != null && f.ghost != null && e == f.ghost;
	}

	public static int ghostColor() {
		FakeLag f = INSTANCE;
		if (f == null) {
			return 3833804;
		}

		int rgb = ColorStrings.resolveRgb(f.getSetting("Render Color", "#3a7fcc"), 3833804, false);
		return rgb & 16777215;
	}

	@Override
	public void onEnable() {
		queue.clear();
		lastHealth = -1.0F;
		startHolding();
	}

	@Override
	public void onDisable() {
		flushAll();
		serverPos = null;
		despawnGhost();
	}

	@Override
	public void onTick() {
		if (isEnabled()) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && mc.level != null && !mc.hasSingleplayerServer()) {
				float hp = mc.player.getHealth();
				if (lastHealth < 0.0F) {
					lastHealth = hp;
				}

				if (getSetting("Flush On Damage", true) && hp < lastHealth && !queue.isEmpty()) {
					flushAll();
					startHolding();
				}

				lastHealth = hp;
				if (getSetting("Flush On Eat", false) && mc.player.isUsingItem() && !queue.isEmpty()) {
					flushAll();
					startHolding();
				}

				long now = System.currentTimeMillis();
				switch (phase) {
					case HOLDING:
						if ((float)(now - phaseStart) >= holdDur) {
							phase = FakeLag.Phase.RELEASING;
							releaseOneTick(mc);
						} else {
							updateGhost(mc);
						}
						break;
					case RELEASING:
						releaseOneTick(mc);
						break;
					case GAP:
						float gapDur = getSetting("Pulse Mode", false) ? randomBetween("Pulse Duration") : 0.0F;
						if ((float)(now - phaseStart) >= gapDur) {
							startHolding();
						}
				}
			}
		}
	}

	private void onPacketSend(PacketSendEvent event) {
		if (isEnabled() && !releasing) {
			if (phase != FakeLag.Phase.GAP) {
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null && !mc.hasSingleplayerServer()) {
					Packet<?> packet = event.getPacket();
					if (packet != null) {
						if (!(packet instanceof ServerboundKeepAlivePacket)) {
							queue.addLast(packet);
							event.cancel();
						}
					}
				}
			}
		}
	}

	private void onPacketReceive(PacketReceiveEvent event) {
		if (isEnabled() && !queue.isEmpty()) {
			Packet<?> packet = event.getPacket();
			if (getSetting("Flush On Knockback", true)) {
				if (packet instanceof ClientboundSetEntityMotionPacket velPkt) {
					Minecraft mc = Minecraft.getInstance();
					if (mc.player != null && dev.feintclient.core.client.util.PacketCompat.motionEntityId(velPkt) == mc.player.getId()) {
						flushAll();
						startHolding();
						return;
					}
				}

				if (packet instanceof ClientboundExplodePacket) {
					flushAll();
					startHolding();
					return;
				}
			}

			if (packet instanceof ClientboundPlayerPositionPacket) {
				flushAll();
				startHolding();
			}
		}
	}

	private void onAttack(AttackStartEvent event) {
		if (isEnabled() && !queue.isEmpty()) {
			if (getSetting("Flush On Hit", true)) {
				flushAll();
				startHolding();
			}
		}
	}

	private void startHolding() {
		phase = FakeLag.Phase.HOLDING;
		phaseStart = System.currentTimeMillis();
		holdDur = randomBetween("Delay");
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			serverPos = mc.player.position();
			serverYaw = mc.player.getYRot();
			serverPitch = mc.player.getXRot();
		}

		if (getSetting("Render", false) && "Shader".equals(getSetting("Render Mode", "Box"))) {
			spawnGhost(mc);
		}
	}

	private void releaseOneTick(Minecraft mc) {
		ClientPacketListener conn = mc.getConnection();
		if (conn == null) {
			queue.clear();
			enterGap();
		} else if (queue.isEmpty()) {
			enterGap();
		} else {
			releasing = true;

			try {
				while (!queue.isEmpty()) {
					Packet<?> pkt = queue.pollFirst();

					try {
						conn.send(pkt);
					} catch (Throwable ignored) {
					}

					if (isMovementPacket(pkt)) {
						break;
					}
				}
			} finally {
				releasing = false;
			}

			if (queue.isEmpty()) {
				enterGap();
			}
		}
	}

	private void flushAll() {
		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener conn = mc.getConnection();
		if (conn == null) {
			queue.clear();
			despawnGhost();
		} else {
			releasing = true;

			Packet<?> pkt;
			try {
				while ((pkt = queue.pollFirst()) != null) {
					try {
						conn.send(pkt);
					} catch (Throwable ignored) {
					}
				}
			} finally {
				releasing = false;
			}

			despawnGhost();
			serverPos = null;
		}
	}

	private void enterGap() {
		despawnGhost();
		serverPos = null;
		phase = FakeLag.Phase.GAP;
		phaseStart = System.currentTimeMillis();
	}

	private void spawnGhost(Minecraft mc) {
		despawnGhost();
		if (mc.player != null && mc.level != null && serverPos != null) {
			LocalPlayer me = mc.player;
			RemotePlayer p = new RemotePlayer(mc.level, new GameProfile(GHOST_UUID, ""));
			p.setId(-1337900);
			p.snapTo(serverPos.x, serverPos.y, serverPos.z, serverYaw, serverPitch);
			p.yHeadRot = p.yHeadRotO = serverYaw;
			p.yBodyRot = p.yBodyRotO = serverYaw;
			p.setOldPosAndRot();

			for (EquipmentSlot slot : EquipmentSlot.values()) {
				try {
					p.setItemSlot(slot, me.getItemBySlot(slot).copy());
				} catch (Throwable ignored) {
				}
			}

			p.setInvisible(true);
			mc.level.addEntity(p);
			ghost = p;
			ghostLevel = mc.level;
		}
	}

	private void despawnGhost() {
		Minecraft mc = Minecraft.getInstance();
		if (ghost != null && mc.level != null && mc.level == ghostLevel) {
			try {
				mc.level.removeEntity(-1337900, RemovalReason.DISCARDED);
			} catch (Throwable ignored) {
			}
		}

		ghost = null;
		ghostLevel = null;
	}

	private void updateGhost(Minecraft mc) {
		if (ghost != null && !ghost.isRemoved()) {
			if (mc.level != ghostLevel) {
				despawnGhost();
			} else {
				if (mc.player != null) {
					for (EquipmentSlot slot : EquipmentSlot.values()) {
						try {
							ghost.setItemSlot(slot, mc.player.getItemBySlot(slot).copy());
						} catch (Throwable ignored) {
						}
					}
				}
			}
		}
	}

	private void onWorldRender(PoseStack poseStack, float partialTick) {
		if (isEnabled()) {
			if (phase == FakeLag.Phase.HOLDING || phase == FakeLag.Phase.RELEASING) {
				if (getSetting("Render", false)) {
					if ("Box".equals(getSetting("Render Mode", "Box"))) {
						Minecraft mc = Minecraft.getInstance();
						if (mc.player != null) {
							Vec3 pos = serverPos;
							if (pos != null) {
								float w = mc.player.getBbWidth() / 2.0F;
								float h = mc.player.getBbHeight();
								AABB box = new AABB(pos.x - w, pos.y, pos.z - w, pos.x + w, pos.y + h, pos.z + w);
								int fillArgb = parseColor(getSetting("Render Color", "#3a7fcc"), 60);
								int outlineArgb = parseColor(getSetting("Render Color", "#3a7fcc"), 180);
								WorldDraw.drawBoxes(poseStack, List.of(box), fillArgb, outlineArgb, true, true);
							}
						}
					}
				}
			}
		}
	}

	private boolean isMovementPacket(Packet<?> packet) {
		return packet instanceof ServerboundMovePlayerPacket
			|| packet instanceof Pos
			|| packet instanceof Rot
			|| packet instanceof PosRot
			|| packet instanceof StatusOnly
			|| packet instanceof ServerboundMoveVehiclePacket;
	}

	private float randomBetween(String key) {
		float lo = getSetting(key + "_lo", 200.0F);
		float hi = getSetting(key + "_hi", 400.0F);
		return hi > lo ? lo + rng.nextFloat() * (hi - lo) : lo;
	}

	private static int parseColor(String hex, int alpha) {
		int rgb = ColorStrings.resolveRgb(hex, 3833804, false);
		return (alpha & 0xFF) << 24 | rgb & 16777215;
	}

	private enum Phase {
		HOLDING,
		RELEASING,
		GAP;
	}
}
