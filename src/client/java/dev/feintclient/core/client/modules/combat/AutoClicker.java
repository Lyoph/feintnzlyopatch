package dev.feintclient.core.client.modules.combat;

import java.lang.reflect.Field;
import java.util.Random;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.util.AccessorCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.HitResult.Type;

public class AutoClicker extends SchemaModule {
	private static final Field MISS_TIME_FIELD;
	private final Random random = new Random();
	private long lastTickNanos = 0L;
	private long budgetNanos = 0L;
	private long intervalNanos = 0L;
	private boolean wasActive = false;

	public AutoClicker() {
		super("Auto Clicker", "Combat");
	}

	@Override
	public void onTick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.level != null) {
			if (getSetting("Not in GUI", true) && mc.screen != null) {
				reset();
			} else {
				boolean physicalLeftHeld = mc.options.keyAttack.isDown();
				if (!physicalLeftHeld) {
					reset();
				} else if (getSetting("Not While Using", true) && mc.player.isUsingItem()) {
					reset();
				} else if (getSetting("Stop On Break", true)
					&& mc.hitResult != null
					&& mc.hitResult.getType() == Type.BLOCK
					&& mc.gameMode != null
					&& mc.gameMode.isDestroying()) {
					reset();
				} else {
					if (getSetting("Only Weapon", false)) {
						ItemStack held = mc.player.getMainHandItem();
						if (!isWeapon(held)) {
							reset();
							return;
						}
					}

					setMissTime(mc, 0);
					long now = System.nanoTime();
					if (!wasActive) {
						wasActive = true;
						lastTickNanos = now;
						budgetNanos = 0L;
						intervalNanos = randomIntervalNanos();
					} else {
						long elapsed = now - lastTickNanos;
						lastTickNanos = now;
						if (elapsed > 200000000L) {
							elapsed = 50000000L;
						}

						for (budgetNanos += elapsed; budgetNanos >= intervalNanos; intervalNanos = randomIntervalNanos()) {
							injectClick(mc);
							budgetNanos = budgetNanos - intervalNanos;
						}
					}
				}
			}
		}
	}

	private void injectClick(Minecraft mc) {
		AccessorCompat.addClick(mc.options.keyAttack);
	}

	private boolean isWeapon(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		} else if (stack.is(ItemTags.SWORDS)) {
			return true;
		} else {
			return stack.is(ItemTags.AXES) ? true : stack.getItem() instanceof TridentItem;
		}
	}

	private long randomIntervalNanos() {
		int lo = getSetting("CPS Low", 9);
		int hi = getSetting("CPS High", 12);
		if (lo <= 0) {
			lo = 1;
		}

		if (hi <= 0) {
			hi = 1;
		}

		if (hi < lo) {
			hi = lo;
		}

		int cps = lo + (hi > lo ? random.nextInt(hi - lo + 1) : 0);
		return 1000000000L / cps;
	}

	private void reset() {
		wasActive = false;
		budgetNanos = 0L;
		lastTickNanos = 0L;
	}

	private static void setMissTime(Minecraft mc, int value) {
		if (mc != null) {
			try {
				((dev.feintclient.core.client.mixin.MinecraftClickDelayAccessor) mc).feint$setMissTime(value);
			} catch (RuntimeException ignored) {
			}
		}
	}

	static {
		Field f = null;

		try {
			f = dev.feintclient.core.client.util.AccessorCompat.noField();
			f.setAccessible(true);
		} catch (NoSuchFieldException ignored) {
		}

		MISS_TIME_FIELD = f;
	}
}
