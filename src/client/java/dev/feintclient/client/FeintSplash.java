package dev.feintclient.client;

import java.io.IOException;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import org.slf4j.LoggerFactory;

/**
 * Minecraft's loading screen, as Feint's startup sequence. Drawn only from textures read straight from the jar and plain
 * fills, because it shows before any resource pack (or font) has loaded:
 * <ul>
 * <li>the star swings in with a slight overshoot while a soft glow breathes behind it;</li>
 * <li>the mark's own ring of four arcs is the progress bar: it sweeps round clockwise as loading advances, led by a
 * bright comet, so the logo is complete when the game is ready;</li>
 * <li>sparks drift out from the mark and the FEINT CLIENT wordmark opens from the centre;</li>
 * <li>as Minecraft fades the screen out, the mark swells and the glow flares before it is gone.</li>
 * </ul>
 */
public final class FeintSplash {
	private static final Identifier STAR = Identifier.fromNamespaceAndPath("feintclient", "splash-star");
	private static final Identifier GLOW = Identifier.fromNamespaceAndPath("feintclient", "splash-glow");
	private static final Identifier WORDMARK = Identifier.fromNamespaceAndPath("feintclient", "splash-wordmark");
	private static final int STAR_SIZE = 512;
	private static final int GLOW_SIZE = 256;
	private static final int WORD_W = 1684;
	private static final int WORD_H = 144;

	/** The ring's arcs as measured on the mark: each quarter runs from 12.7 to 77 degrees (clockwise from the top). */
	private static final float ARC_START = 12.7f;
	private static final float ARC_END = 77.0f;
	private static final float ARC_SPAN = ARC_END - ARC_START;
	private static final float RING = 0.81f;

	private static boolean ready;
	/** Seconds since this overlay's first frame, and its fade (1 while loading, falling to 0 as it closes). */
	private static float time;
	private static float fade = 1;

	private FeintSplash() {
	}

	public static void registerTextures(TextureManager textures) {
		ready = load(textures, STAR, "/assets/feintclient/textures/gui/splash_star.png")
				& load(textures, GLOW, "/assets/feintclient/textures/gui/splash_glow.png")
				& load(textures, WORDMARK, "/assets/feintclient/textures/gui/wordmark_1684.png");
	}

	private static boolean load(TextureManager textures, Identifier id, String path) {
		try (var stream = FeintSplash.class.getResourceAsStream(path)) {
			if (stream == null) {
				return false;
			}
			NativeImage image = NativeImage.read(stream);
			textures.register(id, new DynamicTexture(() -> "Feint splash " + id.getPath(), image) {
				{
					sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
				}
			});
			return true;
		} catch (IOException error) {
			LoggerFactory.getLogger(FeintSplash.class).warn("Could not load {}", path, error);
			return false;
		}
	}

	/** The mark, glow, sparks and wordmark. {@code opacity} is Minecraft's fade (0-255). */
	public static void drawMark(GuiGraphics g, int opacity, long elapsedMillis) {
		time = elapsedMillis / 1000f;
		fade = opacity / 255f;
		if (!ready || opacity <= 0) {
			return;
		}
		float size = size(g);
		float cx = g.guiWidth() / 2f;
		float cy = centreY(g, size);
		float exit = 1 - fade;

		// ambient light: a wide, faint wash and a tighter breathing glow
		float breathe = 0.5f + 0.5f * (float) Math.sin(time * 2.1);
		float intro = clamp(time / 0.6f);
		glow(g, cx, cy, size * 5.2f, 0.07f * intro * fade);
		glow(g, cx, cy, size * (2.1f + 0.15f * breathe + 1.6f * easeOut(exit)), (0.10f + 0.06f * breathe + 0.35f * exit) * intro * fade);

		sparks(g, cx, cy, size, intro * fade);

		// the star: scales in with an overshoot, turning a quarter turn into place
		float scaleIn = 0.55f + 0.45f * easeOutBack(clamp(time / 0.75f));
		float turn = (float) Math.toRadians(-90 * (1 - easeOutCubic(clamp(time / 0.95f))));
		float swell = 1 + 0.22f * easeIn(exit);
		float alpha = clamp(time / 0.35f) * fade;
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(cx, cy);
		pose.rotate(turn);
		float s = size * scaleIn * swell / STAR_SIZE;
		pose.scale(s, s);
		g.blit(RenderPipelines.GUI_TEXTURED, STAR, -STAR_SIZE / 2, -STAR_SIZE / 2, 0, 0, STAR_SIZE, STAR_SIZE,
				STAR_SIZE, STAR_SIZE, STAR_SIZE, STAR_SIZE, argb(alpha, 0xFFFFFF));
		pose.popMatrix();

		// the wordmark opens out from the middle
		float open = easeOutCubic(clamp((time - 0.45f) / 0.85f));
		if (open > 0) {
			float w = Math.min(size * 1.55f, g.guiWidth() * 0.62f);
			float h = w * WORD_H / WORD_W;
			float wy = cy + size / 2 + 22;
			int left = Math.round(cx - w * open / 2);
			int right = Math.round(cx + w * open / 2);
			if (right > left) {
				g.enableScissor(left, Math.round(wy - 2), right, Math.round(wy + h + 2));
				pose.pushMatrix();
				pose.translate(cx - w / 2, wy);
				pose.scale(w / WORD_W, h / WORD_H);
				g.blit(RenderPipelines.GUI_TEXTURED, WORDMARK, 0, 0, 0, 0, WORD_W, WORD_H, WORD_W, WORD_H, WORD_W, WORD_H,
						argb(0.92f * open * fade, 0xFFFFFF));
				pose.popMatrix();
				g.disableScissor();
			}
		}
	}

	/** The ring of arcs as the progress bar. */
	public static void drawProgress(GuiGraphics g, float progress, float opacity) {
		if (!ready) {
			return;
		}
		float a = Math.min(fade, clamp(opacity)) * clamp((time - 0.25f) / 0.5f);
		if (a <= 0) {
			return;
		}
		float size = size(g);
		float cx = g.guiWidth() / 2f;
		float cy = centreY(g, size);
		float swell = 1 + 0.22f * easeIn(1 - fade);
		float radius = size / 2 * RING * swell;
		float thick = Math.max(1.1f, size / 92f);

		// the full ring, faint, then the part that has loaded, bright
		float total = 4 * ARC_SPAN;
		float done = clamp(progress) * total;
		for (int q = 0; q < 4; q++) {
			float from = q * 90 + ARC_START;
			arc(g, cx, cy, radius, thick, from, from + ARC_SPAN, argb(0.16f * a, 0xFFFFFF));
		}
		float left = done;
		float headAngle = ARC_START;
		for (int q = 0; q < 4 && left > 0; q++) {
			float from = q * 90 + ARC_START;
			float span = Math.min(ARC_SPAN, left);
			arc(g, cx, cy, radius, thick, from, from + span, argb(0.95f * a, 0xFFFFFF));
			headAngle = from + span;
			left -= span;
		}
		// the comet at the leading edge, pulsing gently while loading continues
		if (progress < 0.999f) {
			float pulse = 0.75f + 0.25f * (float) Math.sin(time * 9);
			double r = Math.toRadians(headAngle);
			float hx = cx + radius * (float) Math.sin(r);
			float hy = cy - radius * (float) Math.cos(r);
			glow(g, hx, hy, thick * 14, 0.55f * pulse * a);
			glow(g, hx, hy, thick * 5, 0.9f * a);
		}
	}

	private static float size(GuiGraphics g) {
		return Math.min(112, g.guiHeight() * 0.38f);
	}

	private static float centreY(GuiGraphics g, float size) {
		return g.guiHeight() / 2f - size * 0.18f;
	}

	/** One arc as a chain of short rotated segments, angles in degrees clockwise from the top. */
	private static void arc(GuiGraphics g, float cx, float cy, float radius, float thick, float from, float to, int colour) {
		if (to <= from) {
			return;
		}
		float step = Math.max(0.8f, 340f / Math.max(24f, radius * 6.28f) * 2f);
		Matrix3x2fStack pose = g.pose();
		for (float t = from; t < to; t += step) {
			float end = Math.min(to, t + step);
			float mid = (t + end) / 2;
			double r = Math.toRadians(mid);
			float len = (float) (Math.toRadians(end - t) * radius) + 0.35f;
			pose.pushMatrix();
			pose.translate(cx + radius * (float) Math.sin(r), cy - radius * (float) Math.cos(r));
			pose.rotate((float) r);
			pose.scale(0.125f, 0.125f);
			int hl = Math.max(1, Math.round(len * 4));
			int ht = Math.max(1, Math.round(thick * 4));
			g.fill(-hl, -ht, hl, ht, colour);
			pose.popMatrix();
		}
	}

	/** Specks of light drifting outwards from the mark and fading as they go. */
	private static void sparks(GuiGraphics g, float cx, float cy, float size, float a) {
		if (a <= 0) {
			return;
		}
		for (int i = 0; i < 18; i++) {
			float seed = i * 12.9898f;
			float angle = fract((float) Math.sin(seed) * 43758.55f) * 6.2832f;
			float speed = 0.10f + 0.12f * fract((float) Math.sin(seed * 1.7f) * 24634.63f);
			float life = fract(time * speed + fract((float) Math.sin(seed * 3.1f) * 9341.17f));
			float r = size * (0.42f + 0.95f * life);
			float x = cx + r * (float) Math.cos(angle + life * 0.6f);
			float y = cy + r * (float) Math.sin(angle + life * 0.6f) - life * 10;
			float alpha = (float) Math.sin(life * Math.PI) * 0.55f * a;
			int px = Math.round(x);
			int py = Math.round(y);
			int d = i % 3 == 0 ? 2 : 1;
			g.fill(px, py, px + d, py + d, argb(alpha, 0xFFFFFF));
		}
	}

	private static void glow(GuiGraphics g, float cx, float cy, float diameter, float alpha) {
		if (alpha <= 0.003f || diameter <= 1) {
			return;
		}
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(cx - diameter / 2, cy - diameter / 2);
		pose.scale(diameter / GLOW_SIZE, diameter / GLOW_SIZE);
		g.blit(RenderPipelines.GUI_TEXTURED, GLOW, 0, 0, 0, 0, GLOW_SIZE, GLOW_SIZE, GLOW_SIZE, GLOW_SIZE, GLOW_SIZE, GLOW_SIZE,
				argb(Math.min(1, alpha), 0xFFFFFF));
		pose.popMatrix();
	}

	private static int argb(float alpha, int rgb) {
		return Math.round(clamp(alpha) * 255) << 24 | (rgb & 0xFFFFFF);
	}

	private static float clamp(float v) {
		return Math.max(0, Math.min(1, v));
	}

	private static float fract(float v) {
		return v - (float) Math.floor(v);
	}

	private static float easeOutCubic(float t) {
		float u = 1 - t;
		return 1 - u * u * u;
	}

	private static float easeOut(float t) {
		return 1 - (1 - t) * (1 - t);
	}

	private static float easeIn(float t) {
		return t * t;
	}

	private static float easeOutBack(float t) {
		float c1 = 1.55f;
		float c3 = c1 + 1;
		float u = t - 1;
		return 1 + c3 * u * u * u + c1 * u * u;
	}
}
