package dev.feintclient.core.client.modules.combat;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import dev.feintclient.core.client.event.AttackStartEvent;
import dev.feintclient.core.client.event.AttackEvents;
import dev.feintclient.core.client.event.PacketReceiveEvents;
import dev.feintclient.core.client.event.PacketSendEvents;
import dev.feintclient.core.client.event.WorldRenderEvent;
import dev.feintclient.core.client.event.PacketReceiveEvent;
import dev.feintclient.core.client.event.PacketSendEvent;
import dev.feintclient.core.client.input.BindStrings;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.render.WorldDraw;
import dev.feintclient.core.client.util.ColorStrings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.WalkAnimationState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class TimeFreeze extends SchemaModule {
	private static final int KIND_NONE = 0;
	private static final int KIND_CHAT = 1;
	private static final int KIND_PLAYERCHAT = 2;
	private static final int KIND_DISCONNECT = 3;
	private static final int KIND_COSMETIC = 4;
	private static final int KIND_KEEPALIVE = 5;
	private static final int KIND_RESPAWN = 6;
	private static final int KIND_TP = 7;
	private static final int KIND_ANIMATE = 8;
	private static final int CAT_TRANSACTION = 1;
	private static final int CAT_MOVE = 2;
	private static final int CAT_LIFECYCLE = 4;
	private static final int CAT_STATE = 8;
	private static final int CAT_VELOCITY = 16;
	private static final int CAT_BLOCKS = 32;
	private static final int CAT_GAMESTATE = 64;
	private static final int CAT_INVENTORY = 128;
	private static final int CAT_ENTITYEVENT = 256;
	private static final int CAT_HEALTH = 512;
	private static final int CAT_XP = 1024;
	private static final int CAT_COOLDOWN = 2048;
	private static final int CAT_HELD = 4096;
	private static final int CAT_CAMERA = 8192;
	private static final int CAT_COMBAT = 16384;
	private static final Map<Class<?>, Integer> CLASS_INFO = new HashMap<>();
	private final List<TimeFreeze.Entry> queue = new ArrayList<>();
	private static final int GHOST_SWING_TICKS = 6;
	private static final float GHOST_SWING_DURATION = 6.0F;
	private final Object ghostLock = new Object();
	private final Map<Integer, TimeFreeze.GhostPos> ghostPos = new HashMap<>();
	private final Map<Integer, double[]> lastKnownPos = new HashMap<>();
	private final Map<Long, Object> serverBlocks = new HashMap<>();
	private final Set<Integer> heldLifecycle = ConcurrentHashMap.newKeySet();
	private volatile boolean elytraStopHeld = false;
	private volatile Set<EntityRenderState> ghostStates = Collections.newSetFromMap(new IdentityHashMap<>());
	private volatile boolean flushing = false;
	private volatile boolean disabling = false;
	private volatile boolean ghostsActive = false;
	private boolean flowing = false;
	private long flowStartReal = 0L;
	private long flowStartQueue = 0L;
	private int flowSpeedOverride = 0;
	private boolean autoReachFlow = false;
	private int lastTargetId = -1;
	private int reachDebugTick = 0;
	private boolean tickingActive = false;
	private int pingCount = 0;
	private boolean inUpDownDelay = false;
	private int delayPings = 0;
	private boolean jetpackKeyHeld = false;
	private int jetpackPings = 0;
	private boolean steadyReleasing = false;
	private boolean releaseKeyWasDown = false;
	private String lastMode = "";
	private long lastKeyMs = 0L;
	private ClientPacketListener lastConnection = null;
	private ResourceKey<Level> lastDimension = null;
	private volatile int enabledMask = 0;
	private volatile int neverMask = 0;
	private volatile int overrideMask = 0;
	private volatile String releaseModeStr = "Flow";
	private volatile int selfId = -1;
	private final WorldRenderEvent.Listener renderListener = this::onWorldRender;
	public static final int MASK_LAUNCH = 17;


	private static void reg(Class<?> cls, int kind, int cat) {
		if (cls != null) {
			CLASS_INFO.put(cls, kind & 0xFF | cat << 8);
		}
	}

	public void setOverrideMask(int mask) {
		overrideMask = mask;
	}

	public void clearOverrideMask() {
		overrideMask = 0;
	}

	public TimeFreeze() {
		super("Time Freeze", "Combat");
		PacketReceiveEvents.register(this::onPacketReceive);
		PacketSendEvents.register(this::onPacketSend);
		AttackEvents.register(this::onStartAttack);
	}

	private String mode() {
		return getSetting("Release Mode", "Flow");
	}

	private int flowSpeed() {
		return getSetting("Flow Speed", 3);
	}

	private int releaseSpeed() {
		return getSetting("Release Speed", 2);
	}

	private int interval() {
		return getSetting("Interval", 5);
	}

	private int delay() {
		return getSetting("Delay", 10);
	}

	private boolean disableOnFlag() {
		return getSetting("Disable On Flag", true);
	}

	private boolean disableOnDeath() {
		return getSetting("Disable On Death", true);
	}

	private boolean disableOnConnect() {
		return getSetting("Disable On Connect", true);
	}

	private boolean disableOnDim() {
		return getSetting("Disable On Dimension Change", true);
	}

	private int queueTimeout() {
		return getSetting("Queue Timeout", 29);
	}

	private boolean flushAllOnTimeout() {
		return getSetting("Flush All On Timeout", false);
	}

	private boolean safeReleaseOnTimeout() {
		return getSetting("Safe Release On Timeout", true);
	}

	private boolean ghostEnabled() {
		return getSetting("Ghost Entities", true);
	}

	private boolean ghostEsp() {
		return getSetting("Ghost ESP", true);
	}

	private int ghostAlpha() {
		return getSetting("Ghost Alpha", 60);
	}

	private float ghostOpacity() {
		return getSetting("Ghost Opacity", 0.6F);
	}

	private String ghostColor() {
		return getSetting("Ghost Color", "#64b4ff");
	}

	private boolean advanced() {
		return getSetting("Advanced Packet Control", false);
	}

	private int getReleaseKey() {
		String s = getSetting("Release Key", "NONE");
		return s != null && !s.isEmpty() && !s.equals("NONE") ? BindStrings.glfwKeyCode(s) : -1;
	}

	private void refreshRuntime() {
		int m = 0;
		if (advanced()) {
			if (getSetting("Queue Transactions", true)) {
				m |= 1;
			}

			if (getSetting("Queue Entity Movement", true)) {
				m |= 2;
			}

			if (getSetting("Queue Entity Lifecycle", true)) {
				m |= 4;
			}

			if (getSetting("Queue Entity State", true)) {
				m |= 8;
			}

			if (getSetting("Queue Velocity", true)) {
				m |= 16;
			}

			if (getSetting("Queue Blocks", true)) {
				m |= 32;
			}

			if (getSetting("Queue Game State", true)) {
				m |= 64;
			}

			if (getSetting("Queue Inventory", true)) {
				m |= 128;
			}

			if (getSetting("Queue Entity Events", true)) {
				m |= 256;
			}

			if (getSetting("Queue Health", true)) {
				m |= 512;
			}

			if (getSetting("Queue Experience", true)) {
				m |= 1024;
			}

			if (getSetting("Queue Cooldowns", true)) {
				m |= 2048;
			}

			if (getSetting("Queue Held Slot", true)) {
				m |= 4096;
			}

			if (getSetting("Queue Camera", false)) {
				m |= 8192;
			}

			if (getSetting("Queue Combat Events", false)) {
				m |= 16384;
			}
		} else {
			m = 255;
		}

		int over = overrideMask;
		enabledMask = over != 0 ? over : m;
		int n = 0;
		if (advanced()) {
			if (getSetting("Never Queue Inventory", false)) {
				n |= 128;
			}

			if (getSetting("Never Queue Velocity", false)) {
				n |= 16;
			}

			if (getSetting("Never Queue Blocks", false)) {
				n |= 32;
			}
		}

		neverMask = n;
		releaseModeStr = mode();

		try {
			selfId = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getId() : -1;
		} catch (Exception e) {
			selfId = -1;
		}
	}

	@Override
	public void onEnable() {
		synchronized (queue) {
			queue.clear();
		}

		resetGhostTracking();
		flushing = disabling = false;
		flowing = false;
		flowStartReal = 0L;
		flowStartQueue = 0L;
		flowSpeedOverride = 0;
		autoReachFlow = false;
		lastTargetId = -1;
		tickingActive = inUpDownDelay = steadyReleasing = false;
		pingCount = delayPings = jetpackPings = 0;
		jetpackKeyHeld = false;
		releaseKeyWasDown = false;
		lastMode = "";
		lastKeyMs = 0L;
		Minecraft mc = Minecraft.getInstance();

		try {
			lastConnection = mc != null ? mc.getConnection() : null;
		} catch (Exception ignored) {
			lastConnection = null;
		}

		try {
			lastDimension = mc != null && mc.level != null ? mc.level.dimension() : null;
		} catch (Exception ignored) {
			lastDimension = null;
		}

		refreshRuntime();
		WorldRenderEvent.register(renderListener);
	}

	@Override
	public void onDisable() {
		if (!disabling) {
			disabling = true;
			WorldRenderEvent.unregister(renderListener);

			try {
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null) {
					mc.player.noPhysics = false;
				}
			} catch (Exception ignored) {
			}

			flushQueue();
			resetGhostTracking();
			flushing = false;
			flowing = false;
			steadyReleasing = false;
			flowSpeedOverride = 0;
			autoReachFlow = false;
			disabling = false;
		}
	}

	@Override
	public void onTick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.level != null && mc.player.connection != null) {
			try {
				refreshRuntime();
				if (disableOnDeath()) {
					try {
						if (mc.player.isDeadOrDying()) {
							setEnabled(false);
							return;
						}
					} catch (Exception ignored) {
					}
				}

				try {
					ClientPacketListener conn = mc.getConnection();
					if (conn != lastConnection) {
						if (disableOnConnect() && lastConnection != null) {
							setEnabled(false);
							return;
						}

						lastConnection = conn;
					}
				} catch (Exception ignored) {
				}

				try {
					ResourceKey<Level> dim = mc.level.dimension();
					if (!Objects.equals(dim, lastDimension)) {
						if (disableOnDim() && lastDimension != null && dim != null) {
							setEnabled(false);
							return;
						}

						lastDimension = dim;
					}
				} catch (Exception ignored) {
				}

				handleReleaseKey(mc);
				synchronized (queue) {
					;
				}

				boolean blinkActive;
				synchronized (queue) {
					blinkActive = !queue.isEmpty();
				}

				ghostsActive = blinkActive && ghostEnabled();
				if (ghostsActive) {
					tickGhosts();
				}

				if ("Jetpack".equals(releaseModeStr) && getReleaseKey() != -1) {
					jetpackKeyHeld = releaseKeyWasDown;
				} else {
					jetpackKeyHeld = false;
				}

				if (steadyReleasing && "Steady".equals(releaseModeStr)) {
					int rate = Math.max(1, releaseSpeed());
					List<TimeFreeze.Entry> drained = new ArrayList<>();
					synchronized (queue) {
						for (int i = 0; i < rate && !queue.isEmpty(); i++) {
							drained.add(queue.remove(0));
						}
					}

					if (!drained.isEmpty()) {
						flushing = true;

						for (TimeFreeze.Entry e : drained) {
							replayPacket(e.pkt);
						}

						flushing = false;
						synchronized (queue) {
							if (queue.isEmpty()) {
								steadyReleasing = false;
								clearGhostTracking();
							}
						}
					}
				}

				if (flowing) {
					boolean empty;
					synchronized (queue) {
						empty = queue.isEmpty();
					}

					if (empty) {
						flowing = false;
						flowSpeedOverride = 0;
						clearGhostTracking();
					} else {
						int speed = flowSpeedOverride > 0 ? flowSpeedOverride : Math.max(1, flowSpeed());
						long now = System.currentTimeMillis();
						long elapsed = (now - flowStartReal) * speed;
						List<TimeFreeze.Entry> out = new ArrayList<>();
						synchronized (queue) {
							while (!queue.isEmpty()) {
								TimeFreeze.Entry h = queue.get(0);
								if (h.ts - flowStartQueue > elapsed) {
									break;
								}

								out.add(queue.remove(0));
							}
						}

						if (!out.isEmpty()) {
							flushing = true;

							for (TimeFreeze.Entry e : out) {
								replayPacket(e.pkt);
							}

							flushing = false;
							synchronized (queue) {
								if (queue.isEmpty()) {
									flowing = false;
									flowSpeedOverride = 0;
									clearGhostTracking();
								}
							}
						}
					}
				}

				int timeoutSecs = queueTimeout();
				if (timeoutSecs > 0 && blinkActive) {
					long now = System.currentTimeMillis();
					long thresh = timeoutSecs * 1000L;
					TimeFreeze.Entry head;
					synchronized (queue) {
						head = queue.isEmpty() ? null : queue.get(0);
					}

					if (head != null && now - head.ts >= thresh) {
						if (safeReleaseOnTimeout()) {
							if (!flowing) {
								startFlow(1);
							}
						} else if (flushAllOnTimeout()) {
							flushAll();
						} else {
							List<TimeFreeze.Entry> out = new ArrayList<>();
							synchronized (queue) {
								while (!queue.isEmpty() && now - queue.get(0).ts >= thresh) {
									out.add(queue.remove(0));
								}
							}

							if (!out.isEmpty()) {
								flushing = true;

								for (TimeFreeze.Entry e : out) {
									replayPacket(e.pkt);
								}

								flushing = false;
								synchronized (queue) {
									if (queue.isEmpty()) {
										clearGhostTracking();
									}
								}
							}
						}
					}
				}
			} catch (Exception e) {
				flowing = false;
				flowSpeedOverride = 0;
			}
		} else {
			if (isEnabled()) {
				setEnabled(false);
			}
		}
	}

	private void handleReleaseKey(Minecraft mc) {
		int key = getReleaseKey();
		if (key > 0 && key != -1) {
			boolean down;
			try {
				down = dev.feintclient.core.client.input.BindStrings.isDown(getSetting("Release Key", "NONE"));
			} catch (Exception e) {
				down = false;
			}

			boolean pressed = down && !releaseKeyWasDown;
			boolean released = !down && releaseKeyWasDown;
			releaseKeyWasDown = down;
			String m = releaseModeStr;
			if (!m.equals(lastMode)) {
				resetToggle();
				lastMode = m;
			}

			if (pressed) {
				switch (m) {
					case "Flow":
						startFlow();
						break;
					case "Steady":
						steadyReleasing = true;
						break;
					case "Jetpack":
						flushAll();
						break;
					case "Tick":
						tickingActive = !tickingActive;
						pingCount = 0;
						break;
					case "One by One":
						if (debounce()) {
							if (!hasExplosion()) {
								flushAll();
							} else {
								releaseOne();
								if (!hasExplosion()) {
									flushAll();
								}
							}
						}
						break;
					case "Up/Down":
						if (debounce() && !inUpDownDelay) {
							releaseUpPhase();
							if (hasExplosion()) {
								inUpDownDelay = true;
								delayPings = 0;
							} else {
								flushAll();
							}
						}
						break;
					default:
						if (debounce()) {
							flushAll();
						}
				}
			}

			if (released) {
				if ("Flow".equals(m)) {
					flowing = false;
					flowSpeedOverride = 0;
					autoReachFlow = false;
				}

				if ("Steady".equals(m)) {
					steadyReleasing = false;
				}
			}
		} else {
			releaseKeyWasDown = false;
		}
	}

	private boolean debounce() {
		long now = System.currentTimeMillis();
		if (now - lastKeyMs < 250L) {
			return false;
		}

		lastKeyMs = now;
		return true;
	}

	private void startFlow() {
		startFlow(0);
	}

	private void startFlow(int speedOverride) {
		TimeFreeze.Entry head;
		synchronized (queue) {
			head = queue.isEmpty() ? null : queue.get(0);
		}

		if (head == null) {
			flowing = false;
			flowSpeedOverride = 0;
		} else {
			flowing = true;
			flowSpeedOverride = Math.max(0, speedOverride);
			flowStartReal = System.currentTimeMillis();
			flowStartQueue = head.ts;
		}
	}

	private void resetToggle() {
		tickingActive = false;
		pingCount = 0;
		delayPings = 0;
		jetpackPings = 0;
		inUpDownDelay = false;
	}

	private Vec3 targetGhostPos(int id) {
		synchronized (ghostLock) {
			TimeFreeze.GhostPos gp = ghostPos.get(id);
			if (gp != null) {
				return new Vec3(gp.x, gp.y, gp.z);
			}

			double[] last = lastKnownPos.get(id);
			return last != null ? new Vec3(last[0], last[1], last[2]) : null;
		}
	}

	private void onPacketReceive(PacketReceiveEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.level != null) {
			if (isEnabled() && !flushing && !disabling) {
				try {
					Packet<?> pkt = event.getPacket();
					if (pkt instanceof ClientboundBundlePacket bundle) {
						boolean anyGated = false;
						boolean flagged = false;

						for (Packet<?> sub : bundle.subPackets()) {
							Integer sinfo = CLASS_INFO.get(sub.getClass());
							if (sinfo != null) {
								if ((sinfo & 0xFF) == 7) {
									flagged = true;
									break;
								}

								int sk = sinfo & 0xFF;
								int scat = sinfo >>> 8;
								if (sk == 0 && scat != 0 && (scat & neverMask) == 0 && (scat & enabledMask) != 0) {
									anyGated = true;
									break;
								}
							}
						}

						if (flagged) {
							handleFlag();
							return;
						}

						if (!anyGated) {
							return;
						}

						event.cancel();

						for (Packet<?> sub : bundle.subPackets()) {
							Integer sinfo = CLASS_INFO.get(sub.getClass());
							if (sub instanceof ClientboundSetEntityDataPacket sd && sd.id() == selfId) {
								noteSelfEntityData(sd);
							}

							if (sinfo == null) {
								replayPacket(sub);
							} else {
								int sk = sinfo & 0xFF;
								int scat = sinfo >>> 8;
								boolean gated = sk == 0 && scat != 0 && (scat & neverMask) == 0 && (scat & enabledMask) != 0;
								if (gated) {
									if (sub instanceof ClientboundAddEntityPacket add) {
										seedGhost(add);
									} else if (sub instanceof ClientboundRemoveEntitiesPacket rem) {
										dropGhosts(rem);
									}

									enqueue(sub);
								} else {
									replayPacket(sub);
								}
							}
						}

						return;
					}

					Integer info = CLASS_INFO.get(pkt.getClass());
					if (info == null) {
						return;
					}

					int kind = info & 0xFF;
					if (kind != 0) {
						switch (kind) {
							case 1:
								return;
							case 2:
							case 3:
								return;
							case 4:
								return;
							case 5:
								return;
							case 6:
								flushAll();
								return;
							case 7:
								handleFlag();
								return;
							case 8:
								if (ghostEnabled() || blockDiff()) {
									trackServerPosition(pkt);
								}

								return;
							default:
								return;
						}
					}

					int cat = info >>> 8;
					if (cat == 0) {
						return;
					}

					if ((cat & neverMask) != 0 || (cat & enabledMask) == 0) {
						return;
					}

					if (pkt instanceof ClientboundSetEntityDataPacket data && data.id() == selfId) {
						boolean hasPhysics = false;

						try {
							for (DataValue<?> item : data.packedItems()) {
								int idx = item.id();
								if (idx == 0 || idx == 6 || idx == 8) {
									hasPhysics = true;
								}
							}
						} catch (Exception ignored) {
							hasPhysics = true;
						}

						noteSelfEntityData(data);
						if (!hasPhysics) {
							replayPacket(pkt);
							return;
						}
					}

					if (pkt instanceof ClientboundEntityEventPacket ev && mc.level != null) {
						Entity ent = ev.getEntity(mc.level);
						if (ent == mc.player && ev.getEventId() != 9) {
							return;
						}
					}

					if (pkt instanceof ClientboundAddEntityPacket add) {
						seedGhost(add);
					} else if (pkt instanceof ClientboundRemoveEntitiesPacket rem) {
						dropGhosts(rem);
					}

					event.cancel();
					enqueue(pkt);

					try {
						if (ghostEnabled() || blockDiff()) {
							trackServerPosition(pkt);
						}
					} catch (Exception ignored) {
					}

					if (pkt instanceof ClientboundPingPacket) {
						onPingQueued();
					}
				} catch (Exception ignored) {
				}
			}
		}
	}

	private void seedGhost(ClientboundAddEntityPacket add) {
		heldLifecycle.add(add.getId());
		if (ghostEnabled()) {
			synchronized (ghostLock) {
				ghostPos.put(add.getId(), new TimeFreeze.GhostPos(add.getX(), add.getY(), add.getZ(), add.getYRot(), add.getXRot(), add.getYHeadRot()));
				lastKnownPos.put(add.getId(), new double[]{add.getX(), add.getY(), add.getZ()});
			}
		}
	}

	private void dropGhosts(ClientboundRemoveEntitiesPacket rem) {
		for (int id : dev.feintclient.core.client.util.PacketCompat.removedIds(rem)) {
			heldLifecycle.add(id);
			synchronized (ghostLock) {
				ghostPos.remove(id);
			}
		}
	}

	private void noteSelfEntityData(ClientboundSetEntityDataPacket data) {
		Minecraft mc = Minecraft.getInstance();

		try {
			for (DataValue<?> item : data.packedItems()) {
				int idx = item.id();
				if (idx == 0 && item.value() instanceof Byte b) {
					elytraStopHeld = (b & 128) == 0;
				} else if (idx == 15 && mc.player != null && item.value() instanceof Number n) {
					mc.player.setAbsorptionAmount(n.floatValue());
				}
			}
		} catch (Exception ignored) {
		}
	}

	private void handleFlag() {
		Minecraft mc = Minecraft.getInstance();

		try {
			flushAll();
		} catch (Throwable ignored) {
		}

		if (disableOnFlag()) {
			try {
				if (mc != null && !mc.isSameThread()) {
					mc.execute(() -> setEnabled(false));
				} else {
					setEnabled(false);
				}
			} catch (Throwable ignored) {
			}
		}
	}

	private void enqueue(Packet<?> pkt) {
		synchronized (queue) {
			queue.add(new TimeFreeze.Entry(pkt));
		}
	}

	private void onPingQueued() {
		String m = releaseModeStr;
		if (!m.equals(lastMode)) {
			resetToggle();
			lastMode = m;
		}

		if ("Tick".equals(m) && tickingActive) {
			if (++pingCount >= Math.max(1, interval())) {
				pingCount = 0;
				if (!releaseOne()) {
					tickingActive = false;
					flushAll();
				}
			}
		} else if ("Jetpack".equals(m)) {
			if (jetpackKeyHeld) {
				if (++jetpackPings >= Math.max(1, interval())) {
					jetpackPings = 0;
					if (!releaseOne()) {
						flushAll();
					}
				}
			} else {
				jetpackPings = 0;
			}
		} else if ("Up/Down".equals(m) && inUpDownDelay && ++delayPings >= Math.max(1, delay())) {
			inUpDownDelay = false;
			delayPings = 0;
			flushAll();
			Minecraft mc = Minecraft.getInstance();
			if (mc != null) {
				if (mc.isSameThread()) {
					setEnabled(false);
				} else {
					mc.execute(() -> setEnabled(false));
				}
			}
		}
	}

	private void onPacketSend(PacketSendEvent event) {
		if (isEnabled()) {
			try {
				Packet<?> p = event.getPacket();
				// Never send an attack or interaction aimed at a client-only (negative id) entity. 1.21.11's interact packet has
				// no public target id, so the check is skipped there.
			} catch (Throwable ignored) {
			}
		}
	}

	private void onStartAttack(AttackStartEvent event) {
		if (event != null) {
			try {
				Entity target = event.getTarget();
				if (target != null) {
					lastTargetId = target.getId();
				}
			} catch (Exception ignored) {
			}
		}
	}

	private boolean hasExplosion() {
		synchronized (queue) {
			for (TimeFreeze.Entry e : queue) {
				if (e.pkt instanceof ClientboundExplodePacket) {
					return true;
				}
			}

			return false;
		}
	}

	private boolean isPing(Packet<?> p) {
		return p instanceof ClientboundPingPacket;
	}

	private void replayPacket(Packet<?> packet) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.connection != null) {
			try {
				handleRaw(packet, mc);
			} catch (Exception ignored) {
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static void handleRaw(Packet<?> packet, Minecraft mc) {
		((Packet<net.minecraft.network.protocol.game.ClientGamePacketListener>)packet).handle(mc.player.connection);
	}

	private void flushAll() {
		List<TimeFreeze.Entry> snapshot;
		synchronized (queue) {
			if (queue.isEmpty()) {
				clearGhostTracking();
				return;
			}

			snapshot = new ArrayList<>(queue);
			queue.clear();
		}

		clearGhostTracking();
		inUpDownDelay = false;
		flowing = false;
		flowSpeedOverride = 0;
		autoReachFlow = false;
		steadyReleasing = false;
		flushing = true;

		for (TimeFreeze.Entry e : snapshot) {
			replayPacket(e.pkt);
		}

		flushing = false;
	}

	public void releaseAll() {
		try {
			flushAll();
		} catch (Throwable ignored) {
		}
	}

	public boolean hasQueued() {
		synchronized (queue) {
			return !queue.isEmpty();
		}
	}

	private void flushQueue() {
		List<TimeFreeze.Entry> snapshot;
		synchronized (queue) {
			snapshot = new ArrayList<>(queue);
			queue.clear();
		}

		flushing = true;

		for (TimeFreeze.Entry e : snapshot) {
			replayPacket(e.pkt);
		}

		flushing = false;
	}

	private boolean releaseOne() {
		List<TimeFreeze.Entry> slice = new ArrayList<>();
		synchronized (queue) {
			int explodeIdx = -1;

			for (int i = 0; i < queue.size(); i++) {
				if (queue.get(i).pkt instanceof ClientboundExplodePacket) {
					explodeIdx = i;
					break;
				}
			}

			if (explodeIdx < 0) {
				return false;
			}

			int pingIdx = -1;

			for (int i = explodeIdx + 1; i < queue.size(); i++) {
				if (isPing(queue.get(i).pkt)) {
					pingIdx = i;
					break;
				}
			}

			if (pingIdx < 0) {
				return false;
			}

			slice.addAll(queue.subList(0, pingIdx + 1));
			queue.subList(0, pingIdx + 1).clear();
		}

		flushing = true;

		for (TimeFreeze.Entry e : slice) {
			replayPacket(e.pkt);
		}

		flushing = false;
		synchronized (queue) {
			if (queue.isEmpty()) {
				clearGhostTracking();
			}

			return true;
		}
	}

	private void releaseUpPhase() {
		int total = 0;

		while (true) {
			List<TimeFreeze.Entry> slice = new ArrayList<>();
			synchronized (queue) {
				int explodeIdx = -1;

				for (int i = 0; i < queue.size(); i++) {
					if (queue.get(i).pkt instanceof ClientboundExplodePacket) {
						explodeIdx = i;
						break;
					}
				}

				if (explodeIdx < 0) {
					break;
				}

				try {
					Optional<Vec3> kb = ((ClientboundExplodePacket)queue.get(explodeIdx).pkt).playerKnockback();
					if (kb.isEmpty() || kb.get().y <= 0.0) {
						break;
					}
				} catch (Exception ignored) {
					break;
				}

				int pingIdx = -1;

				for (int i = explodeIdx + 1; i < queue.size(); i++) {
					if (isPing(queue.get(i).pkt)) {
						pingIdx = i;
						break;
					}
				}

				if (pingIdx >= 0) {
					slice.addAll(queue.subList(0, pingIdx + 1));
					queue.subList(0, pingIdx + 1).clear();
				} else {
					break;
				}
			}

			flushing = true;

			for (TimeFreeze.Entry e : slice) {
				replayPacket(e.pkt);
			}

			flushing = false;
			total += slice.size();
		}

		if (total > 0) {
			clearGhostTracking();
		}
	}

	private void trackServerPosition(Packet<?> pkt) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			try {
				if (pkt instanceof ClientboundBlockUpdatePacket bu) {
					synchronized (ghostLock) {
						serverBlocks.put(bu.getPos().asLong(), bu.getBlockState());
						if (serverBlocks.size() > 20000) {
							serverBlocks.clear();
						}

						return;
					}
				}

				if (pkt instanceof ClientboundSectionBlocksUpdatePacket sec) {
					synchronized (ghostLock) {
						sec.runUpdates((pos, state) -> serverBlocks.put(pos.asLong(), state));
						if (serverBlocks.size() > 20000) {
							serverBlocks.clear();
						}

						return;
					}
				}

				if (pkt instanceof ClientboundRemoveEntitiesPacket rem) {
					synchronized (ghostLock) {
						for (int id : dev.feintclient.core.client.util.PacketCompat.removedIds(rem)) {
							ghostPos.remove(id);
						}

						return;
					}
				}

				if (pkt instanceof ClientboundMoveEntityPacket move) {
					Entity e = move.getEntity(mc.level);
					if (e != null && e != mc.player) {
						int id = e.getId();
						synchronized (ghostLock) {
							TimeFreeze.GhostPos gp = shadowFor(id, e);
							if (gp == null) {
								return;
							}

							if (move.hasPosition()) {
								Vec3 moveDelta = dev.feintclient.core.client.util.PacketCompat.moveDelta(move);
								gp.pendingX = gp.pendingX + moveDelta.x;
								gp.pendingY = gp.pendingY + moveDelta.y;
								gp.pendingZ = gp.pendingZ + moveDelta.z;
							}

							if (move.hasRotation()) {
								gp.pendingYRot = move.getYRot();
								gp.pendingXRot = move.getXRot();
								gp.pendingYHeadRot = move.getYRot();
							}

							return;
						}
					}

					return;
				}

				if (pkt instanceof ClientboundEntityPositionSyncPacket sync) {
					int id = sync.id();
					if (id == selfId) {
						return;
					}

					synchronized (ghostLock) {
						TimeFreeze.GhostPos gp = shadowFor(id, mc.level.getEntity(id));
						if (gp == null) {
							return;
						}

						Vec3 p = dev.feintclient.core.client.util.PacketCompat.syncPosition(sync);
						gp.pendingX = p.x;
						gp.pendingY = p.y;
						gp.pendingZ = p.z;
						gp.pendingYRot = dev.feintclient.core.client.util.PacketCompat.syncYRot(sync);
						gp.pendingXRot = dev.feintclient.core.client.util.PacketCompat.syncXRot(sync);
						gp.pendingYHeadRot = dev.feintclient.core.client.util.PacketCompat.syncYRot(sync);
						return;
					}
				}

				if (pkt instanceof ClientboundTeleportEntityPacket tp) {
					int id = tp.id();
					if (id == selfId) {
						return;
					}

					synchronized (ghostLock) {
						TimeFreeze.GhostPos gp = shadowFor(id, mc.level.getEntity(id));
						if (gp == null) {
							return;
						}

						PositionMoveRotation cur = new PositionMoveRotation(
							new Vec3(gp.pendingX, gp.pendingY, gp.pendingZ), Vec3.ZERO, gp.pendingYRot, gp.pendingXRot
						);
						PositionMoveRotation abs = PositionMoveRotation.calculateAbsolute(cur, tp.change(), tp.relatives());
						Vec3 p = abs.position();
						gp.pendingX = p.x;
						gp.pendingY = p.y;
						gp.pendingZ = p.z;
						gp.pendingYRot = abs.yRot();
						gp.pendingXRot = abs.xRot();
						gp.pendingYHeadRot = abs.yRot();
						return;
					}
				}

				if (pkt instanceof ClientboundRotateHeadPacket head) {
					Entity e = head.getEntity(mc.level);
					if (e != null && e != mc.player) {
						synchronized (ghostLock) {
							TimeFreeze.GhostPos gp = shadowFor(e.getId(), e);
							if (gp != null) {
								gp.pendingYHeadRot = head.getYHeadRot();
							}

							return;
						}
					}

					return;
				}

				if (pkt instanceof ClientboundAnimatePacket anim) {
					synchronized (ghostLock) {
						TimeFreeze.GhostPos gp = ghostPos.get(anim.getId());
						if (gp == null) {
							return;
						}

						int action = anim.getAction();
						if (action == 0) {
							startGhostSwing(gp, true);
						} else if (action == 3) {
							startGhostSwing(gp, false);
						} else if (action == 1) {
							gp.hurtTicks = 10;
						}

						return;
					}
				}

				if (pkt instanceof ClientboundHurtAnimationPacket hurt) {
					synchronized (ghostLock) {
						TimeFreeze.GhostPos gp = ghostPos.get(hurt.id());
						if (gp != null) {
							gp.hurtTicks = 10;
						}

						return;
					}
				}

				if (pkt instanceof ClientboundSetEntityDataPacket data) {
					if (data.id() == selfId) {
						return;
					}

					synchronized (ghostLock) {
						TimeFreeze.GhostPos gp = ghostPos.get(data.id());
						if (gp == null) {
							return;
						}

						try {
							for (DataValue<?> item : data.packedItems()) {
								int idx = item.id();
								if (idx == 0 && item.value() instanceof Byte b) {
									byte flags = b;
									gp.crouching = (flags & 2) != 0;
									gp.sprinting = (flags & 8) != 0;
									gp.swimming = (flags & 16) != 0;
									gp.fallFlying = (flags & 128) != 0;
								} else if (idx == 6 && item.value() instanceof Pose p) {
									gp.pose = p;
								}
							}
						} catch (Exception ignored) {
						}
					}
				}
			} catch (Exception ignored) {
			}
		}
	}

	private void startGhostSwing(TimeFreeze.GhostPos gp, boolean mainHand) {
		if (!gp.swinging || gp.swingTime >= 3 || gp.swingTime < 0) {
			gp.swingTime = -1;
			gp.swinging = true;
			gp.swingArm = mainHand ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
		}
	}

	private void tickGhosts() {
		synchronized (ghostLock) {
			for (Map.Entry<Integer, TimeFreeze.GhostPos> e : ghostPos.entrySet()) {
				TimeFreeze.GhostPos gp = e.getValue();
				gp.prevYRot = gp.yRot;
				gp.prevYHeadRot = gp.yHeadRot;
				gp.prevXRot = gp.xRot;
				gp.prevX = gp.x;
				gp.prevY = gp.y;
				gp.prevZ = gp.z;
				gp.prevBodyYaw = gp.bodyYaw;
				if (gp.pendingX != gp.lerpX || gp.pendingY != gp.lerpY || gp.pendingZ != gp.lerpZ) {
					gp.lerpX = gp.pendingX;
					gp.lerpY = gp.pendingY;
					gp.lerpZ = gp.pendingZ;
					gp.lerpSteps = 3;
				}

				if (gp.lerpSteps > 0) {
					gp.x = gp.x + (gp.lerpX - gp.x) / gp.lerpSteps;
					gp.y = gp.y + (gp.lerpY - gp.y) / gp.lerpSteps;
					gp.z = gp.z + (gp.lerpZ - gp.z) / gp.lerpSteps;
					gp.lerpSteps--;
				}

				if (gp.pendingYRot != gp.lerpYRot || gp.pendingXRot != gp.lerpXRot || gp.pendingYHeadRot != gp.lerpYHeadRot) {
					gp.lerpYRot = gp.pendingYRot;
					gp.lerpXRot = gp.pendingXRot;
					gp.lerpYHeadRot = gp.pendingYHeadRot;
					gp.lerpRotSteps = 3;
				}

				if (gp.lerpRotSteps > 0) {
					gp.yRot = gp.yRot + Mth.wrapDegrees(gp.lerpYRot - gp.yRot) / gp.lerpRotSteps;
					gp.xRot = gp.xRot + (gp.lerpXRot - gp.xRot) / gp.lerpRotSteps;
					gp.yHeadRot = gp.yHeadRot + Mth.wrapDegrees(gp.lerpYHeadRot - gp.yHeadRot) / gp.lerpRotSteps;
					gp.lerpRotSteps--;
				}

				float f = Mth.wrapDegrees(gp.yHeadRot - gp.bodyYaw);
				gp.bodyYaw += f * 0.3F;
				float g = Mth.wrapDegrees(gp.yHeadRot - gp.bodyYaw);
				float maxHead = 50.0F;
				if (Math.abs(g) > maxHead) {
					gp.bodyYaw = gp.bodyYaw + (g - Math.signum(g) * maxHead);
				}

				gp.bodyYaw = Mth.wrapDegrees(gp.bodyYaw);
				gp.commitNs = System.nanoTime();
				lastKnownPos.put(e.getKey(), new double[]{gp.x, gp.y, gp.z});
				double dx = gp.x - gp.prevX;
				double dz = gp.z - gp.prevZ;
				float distance = (float)Math.sqrt(dx * dx + dz * dz);
				gp.walkAnim.update(Math.min(distance * 4.0F, 1.0F), 0.4F, 1.0F);
				gp.oAttackAnim = gp.attackAnim;
				if (gp.swinging) {
					gp.swingTime++;
					if (gp.swingTime >= 6) {
						gp.swingTime = 0;
						gp.swinging = false;
					}
				} else {
					gp.swingTime = 0;
				}

				gp.attackAnim = gp.swingTime / 6.0F;
				if (gp.hurtTicks > 0) {
					gp.hurtTicks--;
				}

				gp.swimAmount = gp.swimAmount + ((gp.swimming ? 1.0F : 0.0F) - gp.swimAmount) * 0.1F;
				gp.tickCount++;
			}
		}
	}

	private TimeFreeze.GhostPos shadowFor(int id, Entity entity) {
		TimeFreeze.GhostPos gp = ghostPos.get(id);
		if (gp == null) {
			if (entity == null) {
				return null;
			}

			double[] last = lastKnownPos.get(id);
			if (last != null) {
				gp = new TimeFreeze.GhostPos(last[0], last[1], last[2], entity.getYRot(), entity.getXRot(), entity.getYHeadRot());
			} else {
				gp = new TimeFreeze.GhostPos(entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), entity.getXRot(), entity.getYHeadRot());
			}

			ghostPos.put(id, gp);
		}

		return gp;
	}

	private void clearGhostTracking() {
		heldLifecycle.clear();
		elytraStopHeld = false;
	}

	private void resetGhostTracking() {
		synchronized (ghostLock) {
			ghostPos.clear();
			lastKnownPos.clear();
			serverBlocks.clear();
		}

		heldLifecycle.clear();
		elytraStopHeld = false;
		ghostStates = Collections.newSetFromMap(new IdentityHashMap<>());
	}

	public boolean isElytraStopHeld() {
		return elytraStopHeld;
	}

	public boolean isGhostEntity(int id) {
		if (heldLifecycle.contains(id)) {
			return true;
		}

		synchronized (ghostLock) {
			return ghostPos.containsKey(id);
		}
	}

	public static boolean isGatedPacket(Packet<?> pkt) {
		if (pkt == null) {
			return false;
		} else {
			Integer info = CLASS_INFO.get(pkt.getClass());
			if (info == null) {
				return false;
			} else {
				int kind = info & 0xFF;
				int cat = info >>> 8;
				if (kind == 0 && cat != 0) {
					int considered = 255;
					return (cat & considered) != 0;
				} else {
					return false;
				}
			}
		}
	}

	public static boolean isGatedPacket(Packet<?> pkt, int mask) {
		if (pkt == null) {
			return false;
		}

		Integer info = CLASS_INFO.get(pkt.getClass());
		if (info == null) {
			return false;
		}

		int kind = info & 0xFF;
		int cat = info >>> 8;
		return kind == 0 && cat != 0 ? (cat & mask) != 0 : false;
	}

	public boolean isGhostState(Object state) {
		return state != null && ghostStates.contains(state);
	}

	public int ghostOpacityAlpha() {
		float o = ghostOpacity();
		if (o < 0.0F) {
			o = 0.0F;
		}

		if (o > 1.0F) {
			o = 1.0F;
		}

		return (int)(o * 255.0F + 0.5F);
	}

	private static float ghostPartial(TimeFreeze.GhostPos gp) {
		long elapsed = System.nanoTime() - gp.commitNs;
		float f = (float)elapsed / 5.0E7F;
		if (f < 0.0F) {
			return 0.0F;
		} else {
			return f > 1.0F ? 1.0F : f;
		}
	}



	private boolean blockDiff() {
		return getSetting("Block Diff", true);
	}

	private String blockDiffColor() {
		return getSetting("Block Diff Color", "#FF4D4D");
	}

	private void onWorldRender(PoseStack poseStack, float partialTick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.level != null) {
			if (blockDiff()) {
				try {
					List<Long> keys;
					synchronized (ghostLock) {
						keys = new ArrayList<>(serverBlocks.keySet());
					}

					List<AABB> differ = new ArrayList<>();

					for (Long k : keys) {
						Object so;
						synchronized (ghostLock) {
							so = serverBlocks.get(k);
						}

						if (so instanceof BlockState server) {
							BlockPos bp = BlockPos.of(k);
							if (mc.level.getBlockState(bp) != server) {
								differ.add(new AABB(bp.getX(), bp.getY(), bp.getZ(), bp.getX() + 1, bp.getY() + 1, bp.getZ() + 1));
							}
						}
					}

					if (!differ.isEmpty()) {
						int rgb2 = parseRgb(blockDiffColor());
						WorldDraw.drawBoxes(poseStack, differ, 1845493760 | rgb2, 0xFF000000 | rgb2);
					}
				} catch (Exception ignored) {
				}
			}

			if (ghostEnabled() && ghostEsp() && ghostsActive) {
				List<Map.Entry<Integer, TimeFreeze.GhostPos>> snap;
				synchronized (ghostLock) {
					if (ghostPos.isEmpty()) {
						return;
					}

					snap = new ArrayList<>(ghostPos.entrySet());
				}

				try {
					int rgb = parseRgb(ghostColor());
					int alpha = Math.max(0, Math.min(255, ghostAlpha()));
					int fill = Math.min(120, alpha) << 24 | rgb;
					int outline = Math.min(255, alpha + 140) << 24 | rgb;
					List<AABB> boxes = new ArrayList<>(snap.size());

					for (Map.Entry<Integer, TimeFreeze.GhostPos> en : snap) {
						Entity real = mc.level.getEntity(en.getKey());
						if (real != null) {
							TimeFreeze.GhostPos gp = en.getValue();
							double ix = Mth.lerp(partialTick, gp.prevX, gp.x);
							double iy = Mth.lerp(partialTick, gp.prevY, gp.y);
							double iz = Mth.lerp(partialTick, gp.prevZ, gp.z);
							boxes.add(real.getBoundingBox().move(ix - real.getX(), iy - real.getY(), iz - real.getZ()));
							double halfH = real.getBbHeight() * 0.5;
							WorldDraw.drawWorldLine(
								poseStack, new Vec3(real.getX(), real.getY() + halfH, real.getZ()), new Vec3(ix, iy + halfH, iz), outline, 2.0F
							);
						}
					}

					if (!boxes.isEmpty()) {
						WorldDraw.drawBoxes(poseStack, boxes, fill, outline);
					}
				} catch (Exception ignored) {
				}
			}
		}
	}

	public void addGhostRenderStates(LevelRenderState levelState, float partialTick) {
		if (isEnabled() && ghostEnabled() && ghostsActive && levelState != null) {
			Minecraft mc = Minecraft.getInstance();
			if (mc != null && mc.level != null && mc.player != null) {
				List<Map.Entry<Integer, TimeFreeze.GhostPos>> snap;
				synchronized (ghostLock) {
					if (ghostPos.isEmpty()) {
						ghostStates = Collections.newSetFromMap(new IdentityHashMap<>());
						return;
					}

					snap = new ArrayList<>(ghostPos.entrySet());
				}

				EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
				double camX = 0.0;
				double camY = 0.0;
				double camZ = 0.0;

				try {
					if (levelState.cameraRenderState != null && levelState.cameraRenderState.pos != null) {
						Vec3 c = levelState.cameraRenderState.pos;
						camX = c.x;
						camY = c.y;
						camZ = c.z;
					}
				} catch (Exception ignored) {
				}

				Set<EntityRenderState> newSet = Collections.newSetFromMap(new IdentityHashMap<>());

				for (Map.Entry<Integer, TimeFreeze.GhostPos> en : snap) {
					Entity real = mc.level.getEntity(en.getKey());
					if (real != null && real != mc.player) {
						TimeFreeze.GhostPos gp = en.getValue();

						try {
							EntityRenderState state = dispatcher.extractEntity(real, partialTick);
							if (state != null) {
								double ix = Mth.lerp(partialTick, gp.prevX, gp.x);
								double iy = Mth.lerp(partialTick, gp.prevY, gp.y);
								double iz = Mth.lerp(partialTick, gp.prevZ, gp.z);
								state.x = ix;
								state.y = iy;
								state.z = iz;
								state.nameTag = null;
								state.shadowRadius = 0.0F;

								try {
									state.shadowPieces.clear();
								} catch (Exception ignored) {
								}

								state.distanceToCameraSq = (camX - ix) * (camX - ix) + (camY - iy) * (camY - iy) + (camZ - iz) * (camZ - iz);
								if (state instanceof LivingEntityRenderState les) {
									les.isInvisible = false;
									les.isInvisibleToPlayer = false;
									float bodyRot = Mth.rotLerp(partialTick, gp.prevBodyYaw, gp.bodyYaw);
									float headRot = Mth.rotLerp(partialTick, gp.prevYHeadRot, gp.yHeadRot);
									les.bodyRot = bodyRot;
									les.yRot = Mth.wrapDegrees(headRot - bodyRot);
									les.xRot = Mth.lerp(partialTick, gp.prevXRot, gp.xRot);
									les.walkAnimationPos = gp.walkAnim.position(partialTick);
									les.walkAnimationSpeed = gp.walkAnim.speed(partialTick);
									les.ageInTicks = gp.tickCount + partialTick;
									les.hasRedOverlay = gp.hurtTicks > 0;
								}

								if (state instanceof HumanoidRenderState hrs) {
									hrs.isCrouching = gp.crouching;
									hrs.isFallFlying = gp.fallFlying;
									hrs.isVisuallySwimming = gp.swimming;
									hrs.swimAmount = gp.swimAmount;
									hrs.pose = gp.pose;
								}

								// Arm swing on the ghost; 26.3 replaced these fields with its own swing state, so it keeps the extracted one.

								newSet.add(state);
								levelState.entityRenderStates.add(state);
							}
						} catch (Exception ignored) {
						}
					}
				}

				ghostStates = newSet;
			}
		}
	}

	private static int parseRgb(String hex) {
		return ColorStrings.resolveRgb(hex, 6599935, false);
	}

	static {
		reg(net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class, 1, 0);
		reg(net.minecraft.network.protocol.game.ClientboundPlayerChatPacket.class, 2, 0);
		reg(net.minecraft.network.protocol.common.ClientboundDisconnectPacket.class, 3, 0);
		reg(net.minecraft.network.protocol.common.ClientboundKeepAlivePacket.class, 5, 0);
		reg(net.minecraft.network.protocol.game.ClientboundRespawnPacket.class, 6, 0);
		reg(net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket.class, 7, 0);
		reg(net.minecraft.network.protocol.game.ClientboundAnimatePacket.class, 8, 0);
		reg(net.minecraft.network.protocol.game.ClientboundSoundPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundSoundEntityPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundStopSoundPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundLevelEventPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundBossEventPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundTabListPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.game.ClientboundClearTitlesPacket.class, 4, 0);
		reg(net.minecraft.network.protocol.common.ClientboundPingPacket.class, 0, 1);
		reg(net.minecraft.network.protocol.game.ClientboundMoveEntityPacket.Pos.class, 0, 2);
		reg(net.minecraft.network.protocol.game.ClientboundMoveEntityPacket.PosRot.class, 0, 2);
		reg(net.minecraft.network.protocol.game.ClientboundMoveEntityPacket.Rot.class, 0, 2);
		reg(net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket.class, 0, 2);
		reg(net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket.class, 0, 2);
		reg(net.minecraft.network.protocol.game.ClientboundRotateHeadPacket.class, 0, 2);
		reg(net.minecraft.network.protocol.game.ClientboundAddEntityPacket.class, 0, 4);
		reg(net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket.class, 0, 4);
		reg(net.minecraft.network.protocol.game.ClientboundSetPassengersPacket.class, 0, 4);
		reg(net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket.class, 0, 4);
		reg(net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket.class, 0, 8);
		reg(net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket.class, 0, 8);
		reg(net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket.class, 0, 8);
		reg(net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket.class, 0, 8);
		reg(net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket.class, 0, 8);
		reg(net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket.class, 0, 16);
		reg(net.minecraft.network.protocol.game.ClientboundExplodePacket.class, 0, 16);
		reg(net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket.class, 0, 32);
		reg(net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket.class, 0, 32);
		reg(net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket.class, 0, 32);
		reg(net.minecraft.network.protocol.game.ClientboundBlockEventPacket.class, 0, 32);
		reg(net.minecraft.network.protocol.game.ClientboundBlockChangedAckPacket.class, 0, 32);
		reg(net.minecraft.network.protocol.game.ClientboundGameEventPacket.class, 0, 64);
		reg(net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket.class, 0, 64);
		reg(net.minecraft.network.protocol.game.ClientboundSetCameraPacket.class, 0, 8192);
		reg(net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket.class, 0, 128);
		reg(net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket.class, 0, 128);
		reg(net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket.class, 0, 4096);
		reg(net.minecraft.network.protocol.game.ClientboundCooldownPacket.class, 0, 2048);
		reg(net.minecraft.network.protocol.game.ClientboundEntityEventPacket.class, 0, 256);
		reg(net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket.class, 0, 256);
		reg(net.minecraft.network.protocol.game.ClientboundSetHealthPacket.class, 0, 512);
		reg(net.minecraft.network.protocol.game.ClientboundSetExperiencePacket.class, 0, 1024);
		reg(net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket.class, 0, 16384);
	}

	private static final class Entry {
		final Packet<?> pkt;
		final long ts;

		Entry(Packet<?> pkt) {
			this.pkt = pkt;
			this.ts = System.currentTimeMillis();
		}
	}

	private static final class GhostPos {
		double x;
		double y;
		double z;
		float yRot;
		float xRot;
		float yHeadRot;
		float prevYRot;
		float prevXRot;
		float prevYHeadRot;
		double prevX;
		double prevY;
		double prevZ;
		double pendingX;
		double pendingY;
		double pendingZ;
		float pendingYRot;
		float pendingXRot;
		float pendingYHeadRot;
		final WalkAnimationState walkAnim = new WalkAnimationState();
		boolean swinging;
		int swingTime;
		float attackAnim;
		float oAttackAnim;
		HumanoidArm swingArm = HumanoidArm.RIGHT;
		int hurtTicks;
		boolean crouching;
		boolean sprinting;
		boolean swimming;
		boolean fallFlying;
		Pose pose = Pose.STANDING;
		float swimAmount;
		int tickCount;
		long commitNs;
		double lerpX;
		double lerpY;
		double lerpZ;
		int lerpSteps;
		float lerpYRot;
		float lerpXRot;
		float lerpYHeadRot;
		int lerpRotSteps;
		float bodyYaw;
		float prevBodyYaw;
		double renderX;
		double renderY;
		double renderZ;
		long lastRenderNs;

		GhostPos(double x, double y, double z, float yRot, float xRot, float yHeadRot) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.yRot = yRot;
			this.xRot = xRot;
			this.yHeadRot = yHeadRot;
			this.prevX = x;
			this.prevY = y;
			this.prevZ = z;
			this.prevYRot = yRot;
			this.prevXRot = xRot;
			this.prevYHeadRot = yHeadRot;
			this.pendingX = x;
			this.pendingY = y;
			this.pendingZ = z;
			this.pendingYRot = yRot;
			this.pendingXRot = xRot;
			this.pendingYHeadRot = yHeadRot;
			this.renderX = x;
			this.renderY = y;
			this.renderZ = z;
			this.lastRenderNs = System.nanoTime();
			this.lerpX = x;
			this.lerpY = y;
			this.lerpZ = z;
			this.lerpYRot = yRot;
			this.lerpXRot = xRot;
			this.lerpYHeadRot = yHeadRot;
			this.bodyYaw = yRot;
			this.prevBodyYaw = yRot;
		}
	}
}
