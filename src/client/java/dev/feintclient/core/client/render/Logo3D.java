package dev.feintclient.core.client.render;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.PrimitiveTopology;
import dev.feintclient.core.FeintCore;
import dev.feintclient.core.client.compat.Gpu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;

/**
 * The Feint mark as a solid 3D object, in the website's look: a crisp white mark with a soft white glow, given a little
 * thickness and rounded edges, turning slowly about its upright axis with a gentle tilt.
 * <p>
 * It is ray-marched on the GPU (shader {@code core/logo3d}, sharing {@code include/feint_logo.glsl} with the title
 * backdrop) against a smooth signed distance field of the outline, into a
 * texture exactly as many pixels wide as the logo is on screen, which is then drawn one texel to one pixel. So there is no
 * upscaling, no faceting from the outline's segments and no stair-stepping on its edges, at any size. If the GPU path
 * fails it falls back to the flat mark.
 */
public final class Logo3D {
	private static final Logger LOGGER = LoggerFactory.getLogger(FeintCore.NAME + "/logo3d");
	/** Thickness of the slab, in logo units (the mark spans 128): thin, so it reads as the website's flat mark. */
	private static final float DEPTH = 7;
	/** Radius of the rounded edges, in logo units. */
	private static final float BEVEL = 0.55f;
	private static final float CAMERA = 340;
	/** Texels across the distance field, and the largest distance it stores (logo units). */
	private static final int FIELD = 1024;
	private static final float BAND = 12;
	/** The largest texture one logo is drawn into. */
	private static final int MAX_PIXELS = 2048;
	private static final int CONFIG_BYTES = 64 + 16 + 16;

	/** The outline's distance field, worked out off the render thread as soon as the class loads. */
	private static final java.util.concurrent.CompletableFuture<float[]> FIELD_DATA = java.util.concurrent.CompletableFuture
			.supplyAsync(Logo3D::distanceField);

	private static RenderPipeline pipeline;
	private static GpuTexture fieldTexture;
	private static GpuTextureView fieldView;
	private static boolean failed;

	private final String name;
	private final ByteBuffer config = ByteBuffer.allocateDirect(CONFIG_BYTES).order(ByteOrder.nativeOrder());
	private GpuBuffer configBuffer;
	private GpuTexture target;
	private GpuTextureView targetView;
	private int size;

	public Logo3D(String name) {
		this.name = name;
	}

	/**
	 * Draws the turning logo in a {@code size} square at (x, y) in the current pose's units. {@code time} is in seconds;
	 * {@code alpha} fades it.
	 */
	public void draw(GuiGraphics g, float x, float y, float size, double time, float alpha) {
		if (size <= 1 || alpha <= 0.01f) {
			return;
		}
		Matrix3x2fStack pose = g.pose();
		float scale = (float) Math.sqrt(pose.m00() * pose.m00() + pose.m01() * pose.m01());
		float gs = (float) Minecraft.getInstance().getWindow().getGuiScale();
		float toScreen = scale * gs;
		int px = Math.max(8, Math.min(MAX_PIXELS, Math.round(size * toScreen)));
		if (failed) {
			LogoMark.draw(g, x + size * 0.07f, y + size * 0.07f, size * 0.86f, Math.round(alpha * 255) << 24 | 0xFFFFFF);
			return;
		}
		// centre the texture on the logo's square and land it on whole screen pixels, so it is drawn texel for pixel
		float cx = x + size / 2;
		float cy = y + size / 2;
		float sx = (pose.m00() * cx + pose.m10() * cy + pose.m20()) * gs;
		float sy = (pose.m01() * cx + pose.m11() * cy + pose.m21()) * gs;
		float left = Math.round(sx - px / 2f);
		float top = Math.round(sy - px / 2f);
		float a = Math.max(0, Math.min(1, alpha));
		try {
			Gpu.outsidePass(() -> render(px, time, a, size * toScreen / 150f));
		} catch (RuntimeException e) {
			fail(e);
			return;
		}
		if (targetView == null) {
			return;
		}
		pose.pushMatrix();
		// from screen pixels back into the pose's units
		pose.identity();
		pose.scale(1 / gs, 1 / gs);
		Gpu.blit(g, targetView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), (int) left, (int) top,
				(int) left + px, (int) top + px, 0, 1, 1, 0);
		pose.popMatrix();
	}

	private void render(int px, double time, float alpha, float fit) {
		if (failed) {
			return;
		}
		try {
			ensure(px);
			config.clear();
			Std140Builder.intoBuffer(config)
					.putMat4f(turn(time))
					.putVec4(px, fit, CAMERA, alpha)
					.putVec4(DEPTH / 2, BEVEL, BAND, FIELD);
			config.clear();
			var encoder = RenderSystem.getDevice().createCommandEncoder();
			encoder.writeToBuffer(configBuffer.slice(), config);
			try (RenderPass pass = Gpu.openPass(encoder, () -> "Feint 3D logo " + name, targetView, Optional.of(new Vector4f(0, 0, 0, 0)))) {
				pass.setPipeline(Gpu.pipeline(pipeline));
				RenderSystem.bindDefaultUniforms(pass);
				pass.setUniform("LogoConfig", configBuffer);
				pass.bindTexture("SdfSampler", fieldView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
				Gpu.drawFullscreen(pass);
			}
		} catch (RuntimeException e) {
			fail(e);
		}
	}

	/**
	 * How the logo is turned {@code time} seconds in: about its upright axis, with a gentle nod. The matrix takes
	 * view-space directions into the logo's own space (the shaders' Rot / HeroRot).
	 */
	public static Matrix4f turn(double time) {
		float yaw = (float) (time * 1.05);
		float pitch = (float) (Math.sin(time * 0.8) * 0.16);
		// the logo's rotation (yaw about y, then pitch about x) takes logo space to view space; its transpose undoes it
		return new Matrix4f().rotateX(-pitch).rotateY(-yaw).transpose();
	}

	/** The logo's shape for the shaders: half the thickness, the bevel, the field's band and its size in texels. */
	public static Vector4f shape() {
		return new Vector4f(DEPTH / 2, BEVEL, BAND, FIELD);
	}

	/** The outline's distance field on the GPU (made the first time it is asked for). Read it with nearest sampling. */
	public static GpuTextureView outlineField() {
		ensureShared();
		return fieldView;
	}

	private static void fail(RuntimeException e) {
		if (!failed) {
			failed = true;
			LOGGER.error("3D logo disabled: could not draw it on the GPU, showing the flat mark instead", e);
		}
	}

	private void ensure(int px) {
		ensureShared();
		if (configBuffer == null) {
			configBuffer = RenderSystem.getDevice().createBuffer(() -> "Feint 3D logo config " + name,
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, CONFIG_BYTES);
		}
		if (target != null && px == size) {
			return;
		}
		if (targetView != null) {
			targetView.close();
		}
		if (target != null) {
			target.close();
		}
		size = px;
		target = Gpu.createTexture(() -> "Feint 3D logo " + name,
				GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.RGBA8_UNORM, px, px, 1, 1);
		targetView = RenderSystem.getDevice().createTextureView(target);
	}

	private static void ensureShared() {
		if (pipeline == null) {
			pipeline = RenderPipelines.register(dev.feintclient.core.client.compat.legacy.LegacyPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
					.withLocation(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "pipeline/logo3d"))
					.withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
					.withFragmentShader(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "core/logo3d"))
					.withBindGroupLayout(BindGroupLayout.builder().withSampler("SdfSampler").build())
					.withBindGroupLayout(BindGroupLayout.builder().withUniform("LogoConfig", UniformType.UNIFORM_BUFFER).build())
					.withColorTargetState(ColorTargetState.DEFAULT)
					.withDepthStencilState(Optional.empty())
					.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
					.build());
		}
		if (fieldTexture == null) {
			fieldTexture = Gpu.createTexture(() -> "Feint 3D logo outline", GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST,
					GpuFormat.RGBA8_UNORM, FIELD, FIELD, 1, 1);
			fieldView = RenderSystem.getDevice().createTextureView(fieldTexture);
			ByteBuffer data = MemoryUtil.memAlloc(FIELD * FIELD * 4);
			try {
				float[] d = FIELD_DATA.join();
				for (int i = 0; i < d.length; i++) {
					float v = Math.max(0, Math.min(1, d[i] / BAND * 0.5f + 0.5f));
					int q = Math.round(v * 65535);
					data.put(i * 4, (byte) (q >>> 8)).put(i * 4 + 1, (byte) q).put(i * 4 + 2, (byte) 0).put(i * 4 + 3, (byte) 255);
				}
				Gpu.writeRgba(fieldTexture, data, FIELD, FIELD);
			} finally {
				MemoryUtil.memFree(data);
			}
		}
	}

	// ============================================================================================ distance field ====

	/**
	 * The signed distance (logo units, outside positive, clamped to the band) from each texel centre to the outline of
	 * the union of the logo's shapes, row by row from the top. Edges that two shapes share inside the mark are left out,
	 * and the field is lightly blurred, which smooths the traced outline's small wobbles and softens its corners a touch.
	 */
	static float[] distanceField() {
		float[][] shapes = LogoMark.shapes();
		float unit = 128f / FIELD;
		float[] dist = new float[FIELD * FIELD];
		java.util.Arrays.fill(dist, BAND);
		int reach = (int) Math.ceil(BAND / unit) + 1;
		for (float[] shape : shapes) {
			int n = shape.length / 2;
			for (int i = 0; i < n; i++) {
				int j = (i + 1) % n;
				float ax = shape[i * 2];
				float ay = shape[i * 2 + 1];
				float bx = shape[j * 2];
				float by = shape[j * 2 + 1];
				float dx = bx - ax;
				float dy = by - ay;
				float len2 = dx * dx + dy * dy;
				if (len2 < 1e-8f) {
					continue;
				}
				float len = (float) Math.sqrt(len2);
				float mx = (ax + bx) / 2;
				float my = (ay + by) / 2;
				float nx = dy / len * 0.04f;
				float ny = -dx / len * 0.04f;
				if (insideAny(shapes, mx + nx, my + ny) && insideAny(shapes, mx - nx, my - ny)) {
					continue; // inside the mark: a seam between two shapes, not part of its outline
				}
				int x0 = Math.max(0, (int) Math.floor(Math.min(ax, bx) / unit) - reach);
				int x1 = Math.min(FIELD - 1, (int) Math.ceil(Math.max(ax, bx) / unit) + reach);
				int y0 = Math.max(0, (int) Math.floor(Math.min(ay, by) / unit) - reach);
				int y1 = Math.min(FIELD - 1, (int) Math.ceil(Math.max(ay, by) / unit) + reach);
				for (int ty = y0; ty <= y1; ty++) {
					float py = (ty + 0.5f) * unit;
					for (int tx = x0; tx <= x1; tx++) {
						float pxl = (tx + 0.5f) * unit;
						float t = Math.max(0, Math.min(1, ((pxl - ax) * dx + (py - ay) * dy) / len2));
						float ex = pxl - (ax + dx * t);
						float ey = py - (ay + dy * t);
						float d = (float) Math.sqrt(ex * ex + ey * ey);
						int k = ty * FIELD + tx;
						if (d < dist[k]) {
							dist[k] = d;
						}
					}
				}
			}
		}
		// the sign: inside any shape (even-odd per shape, along each row)
		float[] crossings = new float[512];
		boolean[] inside = new boolean[FIELD];
		for (int ty = 0; ty < FIELD; ty++) {
			java.util.Arrays.fill(inside, false);
			float py = (ty + 0.5f) * unit;
			for (float[] shape : shapes) {
				int n = shape.length / 2;
				int found = 0;
				for (int i = 0; i < n; i++) {
					int j = (i + 1) % n;
					float ay = shape[i * 2 + 1];
					float by = shape[j * 2 + 1];
					if ((ay > py) != (by > py)) {
						float ax = shape[i * 2];
						float bx = shape[j * 2];
						if (found == crossings.length) {
							crossings = java.util.Arrays.copyOf(crossings, found * 2);
						}
						crossings[found++] = ax + (py - ay) / (by - ay) * (bx - ax);
					}
				}
				java.util.Arrays.sort(crossings, 0, found);
				for (int c = 0; c + 1 < found; c += 2) {
					int from = Math.max(0, (int) Math.ceil(crossings[c] / unit - 0.5f));
					int to = Math.min(FIELD - 1, (int) Math.floor(crossings[c + 1] / unit - 0.5f));
					for (int tx = from; tx <= to; tx++) {
						inside[tx] = true;
					}
				}
			}
			for (int tx = 0; tx < FIELD; tx++) {
				if (inside[tx]) {
					dist[ty * FIELD + tx] = -dist[ty * FIELD + tx];
				}
			}
		}
		return blur(dist, 3);
	}

	/** A small separable binomial blur of radius {@code r} texels. */
	private static float[] blur(float[] src, int r) {
		float[] w = new float[r * 2 + 1];
		float sum = 0;
		for (int i = -r; i <= r; i++) {
			w[i + r] = (float) Math.exp(-(i * i) / (2.0 * (r * 0.6) * (r * 0.6)));
			sum += w[i + r];
		}
		for (int i = 0; i < w.length; i++) {
			w[i] /= sum;
		}
		float[] tmp = new float[src.length];
		float[] out = new float[src.length];
		for (int y = 0; y < FIELD; y++) {
			for (int x = 0; x < FIELD; x++) {
				float v = 0;
				for (int i = -r; i <= r; i++) {
					v += src[y * FIELD + Math.max(0, Math.min(FIELD - 1, x + i))] * w[i + r];
				}
				tmp[y * FIELD + x] = v;
			}
		}
		for (int y = 0; y < FIELD; y++) {
			for (int x = 0; x < FIELD; x++) {
				float v = 0;
				for (int i = -r; i <= r; i++) {
					v += tmp[Math.max(0, Math.min(FIELD - 1, y + i)) * FIELD + x] * w[i + r];
				}
				out[y * FIELD + x] = v;
			}
		}
		return out;
	}

	private static boolean insideAny(float[][] shapes, float x, float y) {
		for (float[] shape : shapes) {
			if (inside(shape, x, y)) {
				return true;
			}
		}
		return false;
	}

	private static boolean inside(float[] poly, float x, float y) {
		boolean in = false;
		int n = poly.length / 2;
		for (int i = 0, j = n - 1; i < n; j = i++) {
			float xi = poly[i * 2];
			float yi = poly[i * 2 + 1];
			float xj = poly[j * 2];
			float yj = poly[j * 2 + 1];
			if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
				in = !in;
			}
		}
		return in;
	}
}
