package dev.feintclient.core.client.render.title;

import dev.feintclient.client.FeintUi;
import dev.feintclient.core.client.render.Logo3D;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The "Feint logo" title background: the turning 3D Feint mark, large, in 3D space (see {@link SpaceScene}) with two
 * orbiting rings of dots. It floats gently in place; hovering it brightens its glow and speeds it up, clicking it gives it a quick extra spin, and
 * dragging across it turns it by hand (let go while moving to send it spinning).
 * All positions are in GUI pixels. One instance is shared, so every menu screen shows the logo turning at the same angle.
 */
public final class LogoScene {
	private static final LogoScene INSTANCE = new LogoScene();
	/** The mark fills about 85% of its square, so the drawn square is a bit bigger than the logo's disc. */
	private static final float GROW = 1.17f;

	private final Logo3D logo = new Logo3D("title-scene");
	private float x = Float.NaN;
	private float y;
	private float radius = 60;
	private float hover;
	private float boost;
	private boolean dragging;
	private boolean dragged;
	private float lastDragX;
	private long lastDragNanos;
	/** How fast a drag is turning the logo, in Logo3D seconds per second; let go and the logo keeps that speed, easing back. */
	private float dragSpeed;
	private float pointerX = -10_000;
	private float pointerY = -10_000;
	private long lastNanos;
	private double time;
	/** How far the logo has turned, in Logo3D's seconds; it runs faster while hovered or after a click. */
	private double turn;

	private LogoScene() {
	}

	public static LogoScene get() {
		return INSTANCE;
	}

	public void pointer(double mx, double my) {
		pointerX = (float) mx;
		pointerY = (float) my;
	}

	public boolean contains(double mx, double my) {
		return !Float.isNaN(x) && Math.hypot(mx - x, my - y) <= radius;
	}

	/** Grabs the logo if the press is on it. A click (no drag) spins it faster for a moment; a drag turns it by hand. */
	public boolean press(double mx, double my) {
		if (!contains(mx, my)) {
			return false;
		}
		dragging = true;
		dragged = false;
		lastDragX = (float) mx;
		lastDragNanos = System.nanoTime();
		dragSpeed = 0;
		return true;
	}

	/** Turns the logo with the mouse: dragging across its width turns it about half way round. */
	public void drag(double mx, double my) {
		if (!dragging) {
			return;
		}
		long now = System.nanoTime();
		float dt = Math.max(1e-3f, (now - lastDragNanos) / 1e9f);
		float dx = (float) mx - lastDragX;
		if (Math.abs(dx) > 0.5f) {
			dragged = true;
		}
		float step = dx / Math.max(1, radius) * 1.5f;
		turn += step;
		dragSpeed += (step / dt - dragSpeed) * Math.min(1, dt * 18);
		lastDragX = (float) mx;
		lastDragNanos = now;
	}

	/** Lets go: a click spins it up, a throw keeps the speed it was turned at. Returns whether the logo was held. */
	public boolean release() {
		if (!dragging) {
			return false;
		}
		dragging = false;
		if (!dragged) {
			boost = Math.min(boost + 4.5f, 9);
		} else if ((System.nanoTime() - lastDragNanos) / 1e9f < 0.08f) {
			boost = Math.max(-12, Math.min(12, dragSpeed - 1));
		}
		return true;
	}

	public boolean dragging() {
		return dragging;
	}

	/**
	 * Draws the background and the logo centred on ({@code homeX}, {@code homeY}). {@code dim} darkens the whole scene (0 for
	 * the title screen, higher behind other menus).
	 */
	public void draw(GuiGraphics g, int w, int h, float homeX, float homeY, float dim) {
		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0 : Math.min(0.05f, (now - lastNanos) / 1e9f);
		lastNanos = now;
		time += dt;
		radius = Math.max(28, Math.min(w, h) * 0.24f);
		x = homeX;
		y = homeY + (float) Math.sin(time * 0.9) * radius * 0.035f;
		hover += ((dragging || contains(pointerX, pointerY) ? 1 : 0) - hover) * Math.min(1, dt * 8);
		boost *= (float) Math.exp(-1.6 * dt);
		if (!dragging) {
			turn += dt * (1 + hover * 0.6f + boost);
		}

		float size = radius * 2 * GROW;
		// the whole scene in 3D; the flat look below is only a fallback for when the GPU path cannot run
		SpaceScene.Hero hero = new SpaceScene.Hero(SpaceScene.Kind.LOGO, x, y, size, Logo3D.turn(turn), hover,
				Math.min(1, Math.abs(boost) / 4), 0, 0, 1);
		if (SpaceScene.draw(g, w, h, hero, dim, pointerX, pointerY)) {
			return;
		}
		background(g, w, h);
		glow(g);
		orbits(g, false);
		logo.draw(g, x - size / 2, y - size / 2, size, turn, 1);
		orbits(g, true);
		if (dim > 0) {
			g.fill(0, 0, w, h, alpha(Math.round(dim * 255)) | 0x05060A);
		}
	}

	/**
	 * Its own look, unlike the yin-yang's starfield: plain black, with faint dust drifting slowly upward and a soft light
	 * pooled behind the logo.
	 */
	private void background(GuiGraphics g, int w, int h) {
		g.fill(0, 0, w, h, 0xFF000000);
		for (int i = 0; i < 90; i++) {
			double speed = 4 + hash(i * 13) * 10;
			float sx = (float) (hash(i * 7 + 1) * w + Math.sin(time * 0.3 + i) * 6);
			float sy = (float) (h - ((hash(i * 11 + 3) * (h + 20) + time * speed) % (h + 20)) + 10);
			// motes fade in near the bottom and out towards the top
			float rise = 1 - sy / h;
			double twinkle = 0.5 + 0.5 * Math.sin(time * (0.8 + hash(i * 3) * 1.4) + i);
			int a = (int) (twinkle * 70 * Math.min(1, rise * 4) * Math.min(1, (1 - rise) * 3));
			int size = hash(i * 17) > 0.9 ? 2 : 1;
			g.fill(Math.round(sx), Math.round(sy), Math.round(sx) + size, Math.round(sy) + size, alpha(a) | 0xFFFFFF);
		}
		int band = Math.max(24, h / 4);
		g.fillGradient(0, h - band, w, h, 0x00000000, 0x0CFFFFFF);
	}

	/**
	 * Two tilted rings of dots around the logo, each with a brighter dot travelling round it. {@code front} draws the half
	 * nearer the viewer (over the logo), otherwise the far half (behind it).
	 */
	private void orbits(GuiGraphics g, boolean front) {
		float[] sizes = {1.32f, 1.55f};
		float[] tilts = {-0.28f, 0.22f};
		float[] speeds = {0.55f, -0.38f};
		for (int k = 0; k < sizes.length; k++) {
			float rx = radius * sizes[k];
			float ry = rx * 0.3f;
			float cos = (float) Math.cos(tilts[k]);
			float sin = (float) Math.sin(tilts[k]);
			int dots = 120;
			for (int i = 0; i < dots; i++) {
				double t = i * Math.PI * 2 / dots;
				if (Math.sin(t) > 0 != front) {
					continue;
				}
				plot(g, rx, ry, cos, sin, t, front ? 34 : 18, 1);
			}
			double at = time * speeds[k] + k * 2.1;
			if (Math.sin(at) > 0 == front) {
				plot(g, rx, ry, cos, sin, at, 120, 3);
				plot(g, rx, ry, cos, sin, at, 40, 5);
			}
		}
	}

	private void plot(GuiGraphics g, float rx, float ry, float cos, float sin, double t, int a, int size) {
		float ex = (float) Math.cos(t) * rx;
		float ey = (float) Math.sin(t) * ry;
		float px = x + ex * cos - ey * sin;
		float py = y + ex * sin + ey * cos;
		int half = size / 2;
		g.fill(Math.round(px) - half, Math.round(py) - half, Math.round(px) - half + size, Math.round(py) - half + size,
				alpha(Math.round(a * (1 + hover * 0.5f))) | 0xFFFFFF);
	}

	private void glow(GuiGraphics g) {
		float pulse = (float) (0.5 + 0.5 * Math.sin(time * 1.3));
		float[] scales = {1.75f, 1.45f, 1.22f, 1.06f};
		int[] alphas = {3, 5, 8, 11};
		for (int i = 0; i < scales.length; i++) {
			float r = radius * (scales[i] + pulse * 0.04f + hover * 0.05f);
			int a = Math.round(alphas[i] * (1 + hover * 0.7f + Math.min(1, boost / 4) * 0.5f));
			FeintUi.round(g, Math.round(x - r), Math.round(y - r), Math.round(r * 2), Math.round(r * 2), Math.round(r),
					alpha(a) | 0xFFFFFF);
		}
	}

	private static int alpha(int a) {
		return Math.max(0, Math.min(255, a)) << 24;
	}

	private static double hash(int i) {
		double v = Math.sin(i * 12.9898 + 78.233) * 43758.5453;
		return v - Math.floor(v);
	}
}
