package dev.feintclient.core.client.modules.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Queue;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedDeque;
import dev.feintclient.core.client.event.AttackStartEvent;
import dev.feintclient.core.client.event.AttackEvents;
import dev.feintclient.core.client.event.PacketReceiveEvents;
import dev.feintclient.core.client.event.WorldRenderEvent;
import dev.feintclient.core.client.event.PacketReceiveEvent;
import dev.feintclient.core.client.util.Friends;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.render.WorldDraw;
import dev.feintclient.core.client.util.ColorStrings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.VecDeltaCodec;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class Backtrack extends SchemaModule {
	private final Queue<Backtrack.QueuedPacket> delayedPackets = new ConcurrentLinkedDeque<>();
	private final Random rng = new Random();
	private Entity target;
	private Vec3 trackedTargetPosition;
	private static volatile LivingEntity currentTarget = null;
	private VecDeltaCodec trackedTargetPositionCodec;
	private float activeDelayMs;

	public static LivingEntity getCurrentTarget() {
		return currentTarget;
	}

	public Backtrack() {
		super("Backtrack", "Combat");
		AttackEvents.register(this::onAttack);
		PacketReceiveEvents.register(this::onPacketReceive);
		WorldRenderEvent.register(this::onWorldRender);
	}

	@Override
	public void onEnable() {
		delayedPackets.clear();
		clearTrackedTargetPosition();
	}

	@Override
	public void onDisable() {
		flushPackets(false);
		clearTrackedTargetPosition();
	}

	private void onAttack(AttackStartEvent event) {
		if (isEnabled()) {
			target = event.getTarget();
			if (Friends.isProtected(target)) {
				target = null;
			}

			currentTarget = target instanceof LivingEntity le ? le : null;
			clearTrackedTargetPosition();
		}
	}

	private void onPacketReceive(PacketReceiveEvent event) {
		if (isEnabled()) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && mc.level != null) {
				if (!mc.hasSingleplayerServer()) {
					Packet<?> packet = event.getPacket();
					if (packet != null) {
						if (!hasValidTarget(mc)) {
							flushPackets(false);
							clearTrackedTargetPosition();
						} else if (!(packet instanceof ServerboundChatPacket)
							&& !(packet instanceof ClientboundSystemChatPacket)
							&& !(packet instanceof ServerboundChatCommandPacket)) {
							if (!(packet instanceof ClientboundPlayerPositionPacket) && !(packet instanceof ClientboundDisconnectPacket)) {
								if (packet instanceof ClientboundSetHealthPacket healthPkt && healthPkt.getHealth() <= 0.0F) {
									flushPackets(false);
									clearTrackedTargetPosition();
								} else {
									if (activeDelayMs <= 0.0F) {
										float lo = getSetting("Delay_lo", 150.0F);
										float hi = getSetting("Delay_hi", 250.0F);
										activeDelayMs = hi > lo ? lo + rng.nextFloat() * (hi - lo) : lo;
									}

									float delay = activeDelayMs;
									if (delay <= 0.0F) {
										flushPackets(false);
									} else {
										flushPackets(true);
										if (isServerPositionCloserThanClient(packet, mc)) {
											flushPackets(false);
											clearTrackedTargetPosition();
										} else {
											trackTargetPosition(packet, mc);
											delayedPackets.add(new Backtrack.QueuedPacket(packet, System.currentTimeMillis()));
											event.cancel();
											Backtrack.QueuedPacket oldest = delayedPackets.peek();
											if (oldest != null && (float)(System.currentTimeMillis() - oldest.timestamp) > delay) {
												flushPackets(false);
											}
										}
									}
								}
							} else {
								flushPackets(false);
								clearTrackedTargetPosition();
							}
						}
					}
				}
			}
		}
	}

	private void flushPackets(boolean onlyExpired) {
		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener connection = mc.getConnection();
		if (connection == null) {
			delayedPackets.clear();
			clearTrackedTargetPosition();
		} else {
			long now = System.currentTimeMillis();

			while (true) {
				Backtrack.QueuedPacket queued = delayedPackets.peek();
				if (queued == null || onlyExpired && (float)(now - queued.timestamp) < activeDelayMs) {
					if (!onlyExpired) {
						delayedPackets.clear();
						clearTrackedTargetPosition();
						return;
					}

					if (delayedPackets.isEmpty()) {
						clearTrackedTargetPosition();
					}

					return;
				}

				delayedPackets.poll();

				try {
					Packet pkt = queued.packet;
					pkt.handle(connection);
				} catch (Throwable ignored) {
				}
			}
		}
	}

	private void onWorldRender(PoseStack poseStack, float partialTick) {
		if (isEnabled()) {
			if (getSetting("Render", true)) {
				if (!hasValidTarget(Minecraft.getInstance())) {
					clearTrackedTargetPosition();
				} else {
					AABB box = getTrackedTargetBox();
					if (box != null) {
						boolean doFill = getSetting("Fill", true);
						boolean doOutline = getSetting("Outline", true);
						if (doFill || doOutline) {
							int fillArgb = doFill ? parseColor(getSetting("Fill Color", "#3a7fcc"), 80, false) : 0;
							int outlineArgb = doOutline ? parseColor(getSetting("Outline Color", "#ffffff"), 255, true) : 0;
							WorldDraw.drawBoxes(poseStack, List.of(box), fillArgb, outlineArgb, doFill, doOutline);
						}
					}
				}
			}
		}
	}

	private boolean isServerPositionCloserThanClient(Packet<?> packet, Minecraft mc) {
		if (mc.player != null && mc.level != null && target != null) {
			Vec3 serverPos = null;
			if (packet instanceof ClientboundMoveEntityPacket movePacket) {
				if (!isTargetMovePacket(movePacket, mc)) {
					return false;
				}

				if (!movePacket.hasPosition()) {
					return false;
				}

				ensureTrackedTargetPosition();
				if (trackedTargetPositionCodec == null) {
					return false;
				}

				serverPos = dev.feintclient.core.client.util.PacketCompat.decodeMove(trackedTargetPositionCodec, movePacket);
			} else if (packet instanceof ClientboundEntityPositionSyncPacket syncPacket) {
				if (syncPacket.id() != target.getId()) {
					return false;
				}

				serverPos = dev.feintclient.core.client.util.PacketCompat.syncPosition(syncPacket);
			} else if (packet instanceof ClientboundTeleportEntityPacket teleportPacket) {
				if (teleportPacket.id() != target.getId()) {
					return false;
				}

				Vec3 base = trackedTargetPosition != null ? trackedTargetPosition : target.position();
				Vec3 change = teleportPacket.change().position();
				double x = teleportPacket.relatives().contains(Relative.X) ? base.x + change.x : change.x;
				double y = teleportPacket.relatives().contains(Relative.Y) ? base.y + change.y : change.y;
				double z = teleportPacket.relatives().contains(Relative.Z) ? base.z + change.z : change.z;
				serverPos = new Vec3(x, y, z);
			}

			if (serverPos == null) {
				return false;
			}

			Vec3 playerPos = mc.player.position();
			double clientDistSq = playerPos.distanceToSqr(target.position());
			double serverDistSq = playerPos.distanceToSqr(serverPos);
			return serverDistSq < clientDistSq;
		} else {
			return false;
		}
	}

	private void trackTargetPosition(Packet<?> packet, Minecraft mc) {
		if (hasValidTarget(mc)) {
			if (mc.level != null) {
				if (packet instanceof ClientboundMoveEntityPacket movePacket) {
					if (isTargetMovePacket(movePacket, mc)) {
						trackMovePacket(movePacket);
					}
				} else if (packet instanceof ClientboundEntityPositionSyncPacket syncPacket) {
					if (syncPacket.id() == target.getId()) {
						setTrackedTargetPosition(dev.feintclient.core.client.util.PacketCompat.syncPosition(syncPacket));
					}
				} else {
					if (packet instanceof ClientboundTeleportEntityPacket teleportPacket) {
						if (teleportPacket.id() != target.getId()) {
							return;
						}

						trackTeleportPacket(teleportPacket);
					}
				}
			}
		}
	}

	private void trackMovePacket(ClientboundMoveEntityPacket packet) {
		ensureTrackedTargetPosition();
		if (trackedTargetPositionCodec != null) {
			if (packet.hasPosition()) {
				Vec3 actualPosition = dev.feintclient.core.client.util.PacketCompat.decodeMove(trackedTargetPositionCodec, packet);
				trackedTargetPosition = actualPosition;
				trackedTargetPositionCodec.setBase(actualPosition);
			}
		}
	}

	private void trackTeleportPacket(ClientboundTeleportEntityPacket packet) {
		ensureTrackedTargetPosition();
		if (trackedTargetPosition != null) {
			Vec3 change = packet.change().position();
			double x = packet.relatives().contains(Relative.X) ? trackedTargetPosition.x + change.x : change.x;
			double y = packet.relatives().contains(Relative.Y) ? trackedTargetPosition.y + change.y : change.y;
			double z = packet.relatives().contains(Relative.Z) ? trackedTargetPosition.z + change.z : change.z;
			setTrackedTargetPosition(new Vec3(x, y, z));
		}
	}

	private void ensureTrackedTargetPosition() {
		if (trackedTargetPosition == null || trackedTargetPositionCodec == null) {
			if (target != null) {
				setTrackedTargetPosition(target.getPositionCodec().getBase());
			}
		}
	}

	private void setTrackedTargetPosition(Vec3 position) {
		trackedTargetPosition = position;
		trackedTargetPositionCodec = new VecDeltaCodec();
		trackedTargetPositionCodec.setBase(position);
	}

	private AABB getTrackedTargetBox() {
		if (trackedTargetPosition != null && target != null) {
			Vec3 offset = trackedTargetPosition.subtract(target.position());
			return target.getBoundingBox().move(offset);
		} else {
			return null;
		}
	}

	private boolean isTargetMovePacket(ClientboundMoveEntityPacket packet, Minecraft mc) {
		if (mc.level == null) {
			return false;
		}

		Entity moved = packet.getEntity(mc.level);
		return moved != null && moved.getId() == target.getId();
	}

	private void clearTrackedTargetPosition() {
		trackedTargetPosition = null;
		trackedTargetPositionCodec = null;
		activeDelayMs = 0.0F;
	}

	private boolean hasValidTarget(Minecraft mc) {
		if (target == null || mc.player == null) {
			return false;
		}

		if (!target.isAlive()) {
			return false;
		}

		int maxRange = getSetting("Range", 6);
		return mc.player.distanceToSqr(target) <= maxRange * maxRange;
	}

	private static int parseColor(String hex, int defaultAlpha, boolean secondary) {
		int rgb = ColorStrings.resolveRgb(hex, 3833804, secondary);
		return (defaultAlpha & 0xFF) << 24 | rgb & 16777215;
	}

	private static final class QueuedPacket {
		final Packet<?> packet;
		final long timestamp;

		QueuedPacket(Packet<?> packet, long timestamp) {
			this.packet = packet;
			this.timestamp = timestamp;
		}
	}
}
