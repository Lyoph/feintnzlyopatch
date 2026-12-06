package dev.feintclient.core.client.render.title;

import dev.feintclient.client.FeintUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The title background: a large yin-yang coin in 3D space (see {@link SpaceScene}). It drifts on its own and bounces
 * off the screen edges. Grab it with the mouse to move it; let go while moving to throw it. A throw slows back down to the drifting speed, and the
 * disc spins as it rolls. All positions are in GUI pixels. One instance is shared, so every menu screen shows the disc
 * where it is.
 */
public final class YinYangScene {
	private static final YinYangScene INSTANCE = new YinYangScene();
	private static final int[] SIZES = {32, 64, 128, 256, 512};
	private static final Identifier[] SOLID = textures("yinyang_");
	private static final Identifier[] LIGHT = textures("yinyang_light_");
	private static final float BASE_SPIN = 0.35f;
	private static final int TRAIL = 10;
	/** Drifting speed, as a share of the smaller screen side per second. */
	private static final float CRUISE = 0.11f;

	private float x = Float.NaN;
	private float y;
	private float vx;
	private float vy;
	/** Direction of travel (unit vector), kept while the disc is held or stopped so the drift resumes the same way. */
	private float headX = 0.8f;
	private float headY = 0.6f;
	private float angle;
	/** How far the coin leans toward its motion (radians, about x and y). */
	private float tiltX;
	private float tiltY;
	private float spin = BASE_SPIN;
	private float radius = 60;
	private float hover;
	private float grab;
	private boolean dragging;
	private float grabDx;
	private float grabDy;
	private float dragVx;
	private float dragVy;
	private float lastDragX;
	private float lastDragY;
	private long lastDragNanos;
	private float pointerX = -10_000;
	private float pointerY = -10_000;
	private long lastNanos;
	private double time;
	private final float[] trailX = new float[TRAIL];
	private final float[] trailY = new float[TRAIL];
	private final float[] trailA = new float[TRAIL];
	private int trailHead;
	private float trailClock;

	private YinYangScene() {
	}

	public static YinYangScene get() {
		return INSTANCE;
	}

	private static Identifier[] textures(String prefix) {
		Identifier[] ids = new Identifier[SIZES.length];
		for (int i = 0; i < SIZES.length; i++) {
			ids[i] = Identifier.fromNamespaceAndPath("feintclient", "textures/gui/" + prefix + SIZES[i] + ".png");
		}
		return ids;
	}

	public void pointer(double mx, double my) {
		pointerX = (float) mx;
		pointerY = (float) my;
	}

	public boolean contains(double mx, double my) {
		return !Float.isNaN(x) && Math.hypot(mx - x, my - y) <= radius + 4;
	}

	/** Starts a drag if the press is on the disc. */
	public boolean press(double mx, double my) {
		if (!contains(mx, my)) {
			return false;
		}
		dragging = true;
		grabDx = x - (float) mx;
		grabDy = y - (float) my;
		lastDragX = (float) mx;
		lastDragY = (float) my;
		lastDragNanos = System.nanoTime();
		dragVx = dragVy = 0;
		vx = vy = 0;
		return true;
	}

	public void drag(double mx, double my) {
		if (!dragging) {
			return;
		}
		long now = System.nanoTime();
		float dt = Math.max(1e-3f, (now - lastDragNanos) / 1e9f);
		float ivx = ((float) mx - lastDragX) / dt;
		float ivy = ((float) my - lastDragY) / dt;
		float k = Math.min(1, dt * 18);
		dragVx += (ivx - dragVx) * k;
		dragVy += (ivy - dragVy) * k;
		lastDragX = (float) mx;
		lastDragY = (float) my;
		lastDragNanos = now;
		x = (float) mx + grabDx;
		y = (float) my + grabDy;
	}

	/** Ends a drag and throws the disc with the speed it was moving at. Returns whether a drag was active. */
	public boolean release() {
		if (!dragging) {
			return false;
		}
		dragging = false;
		boolean stale = (System.nanoTime() - lastDragNanos) / 1e9f > 0.08f;
		float limit = 2400;
		vx = stale ? 0 : clamp(dragVx, -limit, limit);
		vy = stale ? 0 : clamp(dragVy, -limit, limit);
		spin += vx / Math.max(1, radius) * 0.6f;
		return true;
	}

	public boolean dragging() {
		return dragging;
	}

	/**
	 * Draws the background and the disc. {@code homeX}/{@code homeY} is where the disc first appears; {@code dim} darkens
	 * the whole scene (0 for the title screen, higher behind other menus).
	 */
	public void draw(GuiGraphics g, int w, int h, float homeX, float homeY, float dim) {
		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0 : Math.min(0.05f, (now - lastNanos) / 1e9f);
		lastNanos = now;
		time += dt;
		radius = Math.max(28, Math.min(w, h) * 0.2f);
		if (Float.isNaN(x)) {
			x = homeX;
			y = homeY;
		}
		step(dt, w, h);
		boolean over = dragging || contains(pointerX, pointerY);
		hover += ((over ? 1 : 0) - hover) * Math.min(1, dt * 10);
		grab += ((dragging ? 1 : 0) - grab) * Math.min(1, dt * 12);
		// the whole scene in 3D, the disc a glossy coin that leans into its motion; the flat look below is only a
		// fallback for when the GPU path cannot run
		float mvx = dragging ? dragVx : vx;
		float mvy = dragging ? dragVy : vy;
		float leanTo = Math.min(1, dt * 5);
		tiltY += (clamp(mvx / 1800, -0.55f, 0.55f) + (float) Math.sin(time * 0.5) * 0.14f - tiltY) * leanTo;
		tiltX += (clamp(-mvy / 1800, -0.55f, 0.55f) + (float) Math.cos(time * 0.4) * 0.11f - tiltX) * leanTo;
		org.joml.Matrix4f rotation = new org.joml.Matrix4f().rotateX(tiltX).rotateY(tiltY).rotateZ(angle).transpose();
		float r3 = radius * (1 + grab * 0.04f);
		SpaceScene.Hero hero = new SpaceScene.Hero(SpaceScene.Kind.YIN_YANG, x, y, r3 * 2, rotation, hover, 0, mvx, mvy, 1);
		if (SpaceScene.draw(g, w, h, hero, dim, pointerX, pointerY)) {
			return;
		}
		background(g, w, h);
		glow(g);
		trail(g, dt);
		float r = radius * (1 + grab * 0.04f);
		FeintUi.round(g, Math.round(x - r - 2), Math.round(y - r - 2), Math.round(r * 2 + 4), Math.round(r * 2 + 4),
				Math.round(r + 2), alpha(0x30 + Math.round(hover * 0x40)) | 0xFFFFFF);
		disc(g, x, y, r, angle, 0xFFF4F4F4, true);
		if (dim > 0) {
			g.fill(0, 0, w, h, alpha(Math.round(dim * 255)) | 0x05060A);
		}
	}

	private void step(float dt, int w, int h) {
		if (!dragging && dt > 0) {
			// A throw decays to the cruising speed; a slow or stopped disc picks back up to it.
			float cruise = Math.max(24, Math.min(w, h) * CRUISE);
			float speed = (float) Math.hypot(vx, vy);
			if (speed > 1) {
				headX = vx / speed;
				headY = vy / speed;
			}
			float target = speed > cruise
					? cruise + (speed - cruise) * (float) Math.exp(-1.4 * dt)
					: speed + (cruise - speed) * (1 - (float) Math.exp(-1.2 * dt));
			vx = headX * target;
			vy = headY * target;
			x += vx * dt;
			y += vy * dt;
		}
		float minX = radius;
		float maxX = Math.max(minX, w - radius);
		float minY = radius;
		float maxY = Math.max(minY, h - radius);
		if (x < minX || x > maxX) {
			x = clamp(x, minX, maxX);
			if (!dragging) {
				spin -= Math.signum(x - w / 2f) * vy / Math.max(1, radius) * 0.5f;
				vx = Math.signum(w / 2f - x) * Math.abs(vx) * 0.72f;
				headX = Math.signum(w / 2f - x) * Math.abs(headX);
			}
		}
		if (y < minY || y > maxY) {
			y = clamp(y, minY, maxY);
			if (!dragging) {
				spin += Math.signum(y - h / 2f) * vx / Math.max(1, radius) * 0.5f;
				vy = Math.signum(h / 2f - y) * Math.abs(vy) * 0.72f;
				headY = Math.signum(h / 2f - y) * Math.abs(headY);
			}
		}
		if (dragging) {
			spin += (dragVx / Math.max(1, radius) * 0.35f - spin) * Math.min(1, dt * 4);
		} else {
			spin += (BASE_SPIN - spin) * (1 - (float) Math.exp(-0.7 * dt));
		}
		angle += spin * dt;
		if (angle > Math.PI * 2) {
			angle -= (float) (Math.PI * 2);
		} else if (angle < 0) {
			angle += (float) (Math.PI * 2);
		}
	}

	private void background(GuiGraphics g, int w, int h) {
		g.fillGradient(0, 0, w, h, 0xFF06070B, 0xFF0E0F15);
		float px = (x - w / 2f) * -0.03f;
		float py = (y - h / 2f) * -0.03f;
		for (int i = 0; i < 240; i++) {
			float sx = (float) ((hash(i * 7 + 1) * (w + 40) - 20 + px * (0.4 + hash(i * 5)) + w * 4) % w);
			float sy = (float) ((hash(i * 11 + 3) * (h + 40) - 20 + py * (0.4 + hash(i * 5)) + h * 4) % h);
			double twinkle = 0.45 + 0.55 * Math.sin(time * (0.6 + hash(i * 3) * 1.6) + i);
			int a = Math.max(0, (int) (twinkle * 150));
			int size = hash(i * 17) > 0.93 ? 2 : 1;
			g.fill(Math.round(sx), Math.round(sy), Math.round(sx) + size, Math.round(sy) + size, alpha(a) | 0xFFFFFF);
		}
		int band = Math.max(24, h / 5);
		g.fillGradient(0, 0, w, band, 0x66000000, 0x00000000);
		g.fillGradient(0, h - band, w, h, 0x00000000, 0x80000000);
	}

	private void glow(GuiGraphics g) {
		float pulse = (float) (0.5 + 0.5 * Math.sin(time * 1.3));
		float[] scales = {1.9f, 1.55f, 1.3f, 1.12f};
		int[] alphas = {6, 9, 13, 20};
		for (int i = 0; i < scales.length; i++) {
			float r = radius * (scales[i] + pulse * 0.04f + hover * 0.05f);
			int a = Math.round(alphas[i] * (1 + hover * 0.6f));
			FeintUi.round(g, Math.round(x - r), Math.round(y - r), Math.round(r * 2), Math.round(r * 2), Math.round(r),
					alpha(a) | 0xFFFFFF);
		}
	}

	private void trail(GuiGraphics g, float dt) {
		float speed = (float) Math.hypot(dragging ? dragVx : vx, dragging ? dragVy : vy);
		trailClock += dt;
		if (trailClock > 0.025f) {
			trailClock = 0;
			trailHead = (trailHead + 1) % TRAIL;
			trailX[trailHead] = x;
			trailY[trailHead] = y;
			trailA[trailHead] = Math.min(1, Math.max(0, (speed - 140) / 900));
		}
		for (int k = TRAIL - 1; k >= 1; k--) {
			int i = Math.floorMod(trailHead - k, TRAIL);
			float a = trailA[i] * (1 - k / (float) TRAIL) * 0.35f;
			if (a < 0.02f) {
				continue;
			}
			disc(g, trailX[i], trailY[i], radius * (1 - k * 0.015f), angle - spin * k * 0.025f,
					alpha(Math.round(a * 255)) | 0xFFFFFF, false);
		}
	}

	private static void disc(GuiGraphics g, float cx, float cy, float r, float angle, int light, boolean solid) {
		if (r <= 1) {
			return;
		}
		int density = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		int i = pick(r * 2 * density);
		int n = SIZES[i];
		int ir = Math.round(r);
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().rotate(angle);
		g.blit(RenderPipelines.GUI_TEXTURED, solid ? SOLID[i] : LIGHT[i], -ir, -ir, 0, 0, ir * 2, ir * 2, n, n, n, n, light);
		g.pose().popMatrix();
	}

	private static int pick(float wanted) {
		for (int i = 0; i < SIZES.length; i++) {
			if (SIZES[i] >= wanted) {
				return i;
			}
		}
		return SIZES.length - 1;
	}

	private static int alpha(int a) {
		return Math.max(0, Math.min(255, a)) << 24;
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private static double hash(int i) {
		double v = Math.sin(i * 12.9898 + 78.233) * 43758.5453;
		return v - Math.floor(v);
	}
}
