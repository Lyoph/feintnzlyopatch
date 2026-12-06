package dev.feintclient.core.client.render.title;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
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
import dev.feintclient.core.FeintCore;
import dev.feintclient.core.client.compat.Gpu;
import dev.feintclient.core.client.render.Logo3D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;

/**
 * The backdrop behind the "Feint logo" and "Yin yang" title themes, drawn whole on the GPU (shader
 * {@code core/space_scene}). The logo theme: a near-black void, layers of round stars drifting slowly toward the
 * viewer, comets shooting by far behind, and the turning Feint mark in its rings of dots. The yin-yang theme: drifting smoke
 * like the launcher's, a stone yin-yang turning slowly in the middle, and two painted dragons coiled over it, their
 * heads swaying slowly (or, if the dragons cannot be loaded, a stone coin on charcoal).
 * It is rendered at the window's full pixel size and drawn one texel to one pixel, so nothing is scaled up.
 * <p>
 * The scenes keep their own motion and input ({@link LogoScene}, {@link YinYangScene}) and hand this a {@link Hero}
 * each frame. If the GPU path fails, {@link #draw} returns false and they draw their old flat look instead.
 */
public final class SpaceScene {
	private static final Logger LOGGER = LoggerFactory.getLogger(FeintCore.NAME + "/space-scene");
	private static final int CONFIG_BYTES = 64 + 5 * 16;

	/** The Feint mark (in its rings) or the yin-yang coin. */
	public enum Kind {
		LOGO, YIN_YANG
	}

	/**
	 * This frame's centrepiece. Positions and sizes are in GUI pixels; {@code size} is the logo's square or the coin's
	 * diameter; {@code rotation} takes view-space directions into its own space; velocity is in GUI pixels per second.
	 */
	public record Hero(Kind kind, float x, float y, float size, Matrix4f rotation, float hover, float boost, float vx, float vy,
			float alpha) {
	}

	private static final ByteBuffer CONFIG = ByteBuffer.allocateDirect(CONFIG_BYTES).order(ByteOrder.nativeOrder());
	private static RenderPipeline pipeline;
	private static GpuBuffer config;
	private static GpuTexture target;
	private static GpuTextureView targetView;
	private static int width;
	private static int height;
	private static boolean failed;
	private static long lastNanos;
	private static double time;
	private static float leanX;
	private static float leanY;
	/** The yin-yang theme's two dragons on transparency, loaded the first time they are needed; null if they could not be. */
	private static net.minecraft.client.renderer.texture.DynamicTexture painting;
	private static boolean paintingTried;

	private SpaceScene() {
	}

	/**
	 * Draws the backdrop over the whole screen, {@code w} x {@code h} GUI pixels, with {@code hero} in it. {@code dim}
	 * darkens it (0 on the title screen); the pointer is in GUI pixels and leans the camera a little. Returns false if
	 * it could not be drawn.
	 */
	public static boolean draw(GuiGraphics g, int w, int h, Hero hero, float dim, float pointerX, float pointerY) {
		if (failed) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		float gs = (float) mc.getWindow().getGuiScale();
		int pw = Math.max(1, mc.getWindow().getWidth());
		int ph = Math.max(1, mc.getWindow().getHeight());
		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0 : (float) Math.min(0.1, (now - lastNanos) / 1e9);
		lastNanos = now;
		time += dt;
		float tx = pointerX < -1000 ? 0 : Math.max(-1, Math.min(1, pointerX / Math.max(1, w) * 2 - 1));
		float ty = pointerY < -1000 ? 0 : Math.max(-1, Math.min(1, pointerY / Math.max(1, h) * 2 - 1));
		float k = 1 - (float) Math.exp(-dt * 2.5);
		leanX += (tx - leanX) * k;
		leanY += (ty - leanY) * k;
		boolean[] ok = {true};
		try {
			Gpu.outsidePass(() -> ok[0] = render(pw, ph, gs, hero, dim));
		} catch (RuntimeException e) {
			fail(e);
			return false;
		}
		if (!ok[0] || targetView == null) {
			return false;
		}
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.identity();
		pose.scale(1 / gs, 1 / gs);
		Gpu.blit(g, targetView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST), 0, 0, pw, ph, 0, 1, 1, 0);
		pose.popMatrix();
		return true;
	}

	private static boolean render(int pw, int ph, float gs, Hero hero, float dim) {
		if (failed) {
			return false;
		}
		try {
			ensure(pw, ph);
			// loaded (uploaded) here, before the pass opens: no upload may happen while it is open
			var art = painting();
			Matrix4f rotation = hero == null ? new Matrix4f() : hero.rotation();
			// the yin-yang theme shows the dragons over a turning yin-yang, or the stone coin if they could not be loaded
			float mode = hero == null ? -1 : hero.kind() == Kind.LOGO ? 0 : art != null ? 2 : 1;
			CONFIG.clear();
			Std140Builder b = Std140Builder.intoBuffer(CONFIG)
					.putMat4f(rotation)
					.putVec4(pw, ph, (float) (time % 3600), Math.max(0, Math.min(1, dim)))
					.putVec4(leanX, leanY, hero == null ? 0 : hero.hover(), mode);
			if (hero == null) {
				b.putVec4(0, 0, 1, 0).putVec4(0, 0, (float) time, 0);
			} else {
				b.putVec4(hero.x() * gs, hero.y() * gs, hero.size() * gs, hero.boost())
						.putVec4(hero.vx() * gs, hero.vy() * gs, (float) (time % 3600), Math.max(0, Math.min(1, hero.alpha())));
			}
			b.putVec4(Logo3D.shape());
			CONFIG.clear();
			GpuTextureView field = Logo3D.outlineField();
			var encoder = RenderSystem.getDevice().createCommandEncoder();
			encoder.writeToBuffer(config.slice(), CONFIG);
			try (RenderPass pass = Gpu.openPass(encoder, () -> "Feint space backdrop", targetView, Optional.empty())) {
				pass.setPipeline(Gpu.pipeline(pipeline));
				RenderSystem.bindDefaultUniforms(pass);
				pass.setUniform("SpaceConfig", config);
				pass.bindTexture("SdfSampler", field, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
				pass.bindTexture("ArtSampler", art != null ? art.getTextureView() : field,
						RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
				Gpu.drawFullscreen(pass);
			}
			return true;
		} catch (RuntimeException e) {
			fail(e);
			return false;
		}
	}

	private static void ensure(int pw, int ph) {
		if (pipeline == null) {
			pipeline = RenderPipelines.register(dev.feintclient.core.client.compat.legacy.LegacyPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
					.withLocation(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "pipeline/space_scene"))
					.withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
					.withFragmentShader(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "core/space_scene"))
					.withBindGroupLayout(BindGroupLayout.builder().withSampler("SdfSampler").withSampler("ArtSampler").build())
					.withBindGroupLayout(BindGroupLayout.builder().withUniform("SpaceConfig", UniformType.UNIFORM_BUFFER).build())
					.withColorTargetState(ColorTargetState.DEFAULT)
					.withDepthStencilState(Optional.empty())
					.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
					.build());
		}
		if (config == null) {
			config = RenderSystem.getDevice().createBuffer(() -> "Feint space backdrop config",
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, CONFIG_BYTES);
		}
		if (target != null && pw == width && ph == height) {
			return;
		}
		if (targetView != null) {
			targetView.close();
		}
		if (target != null) {
			target.close();
		}
		width = pw;
		height = ph;
		target = Gpu.createTexture(() -> "Feint space backdrop",
				GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.RGBA8_UNORM, pw, ph, 1, 1);
		targetView = RenderSystem.getDevice().createTextureView(target);
	}

	private static net.minecraft.client.renderer.texture.DynamicTexture painting() {
		if (!paintingTried) {
			paintingTried = true;
			try (var in = SpaceScene.class.getResourceAsStream("/assets/feintcore/textures/title/dragons.png")) {
				if (in == null) {
					LOGGER.warn("Yin-yang dragons missing, showing the stone coin instead");
				} else {
					painting = new net.minecraft.client.renderer.texture.DynamicTexture(() -> "Feint yin-yang dragons",
							com.mojang.blaze3d.platform.NativeImage.read(in));
				}
			} catch (java.io.IOException | RuntimeException e) {
				LOGGER.warn("Could not load the yin-yang dragons, showing the stone coin instead", e);
			}
		}
		return painting;
	}

	private static void fail(RuntimeException e) {
		if (!failed) {
			failed = true;
			LOGGER.error("3D title backdrop disabled: could not draw it on the GPU, using the flat one instead", e);
		}
	}
}
