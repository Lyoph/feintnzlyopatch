package dev.feintclient.core.client.compat;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

/**
 * The parts of the GPU API that changed shape between the Minecraft versions Feint is built for, behind one call each,
 * so render code reads the same everywhere. This is the 26.3 version: pipelines are compiled, and no other GPU command may run
 * while a render pass is open, so work that needs its own passes waits until the open one closes (see outsidePass).
 *
 * <p>Depth is reversed on 26.x: 1 is near, 0 is far.
 */
public final class Gpu {
	private static boolean passOpen;
	private static boolean draining;
	private static final java.util.ArrayDeque<Runnable> DEFERRED = new java.util.ArrayDeque<>();
	private static final boolean IRIS = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris");

	private Gpu() {
	}

	/** Whether Iris is installed (from 26.3 it opens the level's translucent pass itself). */
	public static boolean irisSplitsMainPass() {
		return IRIS;
	}

	/**
	 * Runs {@code work} now, or (from 26.3, while a render pass is open) as soon as that pass closes, in the order it
	 * was asked for. The render pass tracking mixins report when a pass opens and closes.
	 */
	public static void outsidePass(Runnable work) {
		if (passOpen) {
			DEFERRED.add(work);
		} else {
			work.run();
		}
	}

	/** Called by the render pass tracking mixins (26.3). */
	public static void passOpened() {
		passOpen = true;
	}

	/** Called by the render pass tracking mixins (26.3): runs the work that waited for the pass. */
	public static void passClosed() {
		passOpen = false;
		if (draining) {
			return;
		}
		draining = true;
		try {
			Runnable next;
			while (!passOpen && (next = DEFERRED.poll()) != null) {
				try {
					next.run();
				} catch (RuntimeException e) {
					org.slf4j.LoggerFactory.getLogger("feintcore/gpu").error("Deferred render work failed", e);
				}
			}
		} finally {
			draining = false;
		}
	}

	// ---- pipelines ------------------------------------------------------------------------------------------------

	/** What {@code RenderPass.setPipeline} takes: the pipeline's compiled form, from the game's pipeline cache. */
	public static com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline pipeline(RenderPipeline pipeline) {
		return RenderSystem.getCompiledPipeline(pipeline);
	}

	/** Compiles {@code pipeline} now. False when its shaders don't compile on this machine, so the effect can stay off. */
	public static boolean precompile(RenderPipeline pipeline) {
		return RenderSystem.getCompiledPipelineNullable(pipeline) != null;
	}

	/** A pipeline's colour targets, in slot order (null in an unused slot). */
	public static List<ColorTargetState> colorTargets(RenderPipeline pipeline) {
		return pipeline.getColorTargetStates();
	}

	/** A pipeline's vertex buffer formats, in binding order (null in an unused binding). */
	public static List<VertexFormat> vertexBindings(RenderPipeline pipeline) {
		return pipeline.getVertexFormatBindings();
	}

	/** The vertex format of a pipeline's first vertex buffer. */
	public static VertexFormat vertexFormat(RenderPipeline pipeline) {
		return pipeline.getVertexFormatBinding(0);
	}

	public static PrimitiveTopology topology(RenderPipeline pipeline) {
		return pipeline.getPrimitiveTopology();
	}

	/** A pipeline's depth test and write, or null for neither. */
	public static @Nullable DepthStencilState depthStencil(RenderPipeline pipeline) {
		return pipeline.getDepthStencilState();
	}

	public static List<BindGroupLayout> bindGroupLayouts(RenderPipeline pipeline) {
		return pipeline.getBindGroupLayouts();
	}

	public static Identifier vertexShader(RenderPipeline pipeline) {
		return pipeline.getShaders().get(com.mojang.renderpearl.api.pipeline.ShaderType.VERTEX);
	}

	public static Identifier fragmentShader(RenderPipeline pipeline) {
		return pipeline.getShaders().get(com.mojang.renderpearl.api.pipeline.ShaderType.FRAGMENT);
	}

	// ---- textures and targets -------------------------------------------------------------------------------------

	/** An offscreen colour target, with a depth buffer when {@code depth}. */
	public static TextureTarget textureTarget(String label, int width, int height, boolean depth, GpuFormat color) {
		return new TextureTarget(label, width, height, color, depth ? GpuFormat.D32_FLOAT : null);
	}

	public static GpuTexture createTexture(Supplier<String> label, int usage, GpuFormat format, int width, int height, int layers,
			int mips) {
		return RenderSystem.getDevice().createTexture(label, usage, format, width, height, layers, mips);
	}

	/** The format a texture was made in. */
	public static GpuFormat format(GpuTexture texture) {
		return texture.getFormat();
	}

	/** Whether clip-space depth runs 0..1 rather than -1..1. It does on 26.x. */
	public static boolean depthZeroToOne() {
		return true;
	}

	// ---- passes and draws -----------------------------------------------------------------------------------------

	/** A render pass onto {@code color}: cleared to {@code clear} when given, otherwise drawn over. */
	public static RenderPass openPass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clear) {
		return encoder.createRenderPass(label, color, clear);
	}

	/** As {@link #openPass}, with a depth buffer cleared to {@code clearDepth} when given. */
	public static RenderPass openPass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clear,
			@Nullable GpuTextureView depth, OptionalDouble clearDepth) {
		return encoder.createRenderPass(label, color, clear, depth, clearDepth);
	}

	public static void clear(CommandEncoder encoder, GpuTexture texture, Vector4fc colour) {
		encoder.clearColorTexture(texture, colour);
	}

	/** Clears a depth texture to the far plane (0 with reversed depth). */
	public static void clearDepthFar(CommandEncoder encoder, GpuTexture depth) {
		encoder.clearDepthTexture(depth, 0.0);
	}

	/** Binds {@code buffer} whole as the vertex buffer. */
	public static void vertices(RenderPass pass, GpuBuffer buffer) {
		pass.setVertexBuffer(0, buffer.slice());
	}

	/** The fullscreen triangle every post-processing shader draws (three vertices, no buffer). */
	public static void drawFullscreen(RenderPass pass) {
		pass.draw(3, 1, 0, 0);
	}

	/** {@code indexCount} indices from {@code firstIndex}, each vertex index offset by {@code baseVertex}; one instance. */
	public static void drawIndexed(RenderPass pass, int indexCount, int firstIndex, int baseVertex) {
		pass.drawIndexed(indexCount, 1, firstIndex, baseVertex, 0);
	}

	private static final int RESERVED_INDICES = 1 << 19;

	/** Grows the game's shared sequential index buffers to their full size, before the level is drawn. */
	public static void reserveSequentialIndices() {
		for (PrimitiveTopology topology : new PrimitiveTopology[] {PrimitiveTopology.QUADS, PrimitiveTopology.TRIANGLES,
				PrimitiveTopology.LINES}) {
			sequentialBuffer(topology).getBuffer(RESERVED_INDICES);
		}
	}

	/** The game's shared index buffer for drawing {@code topology} without an index buffer of one's own. */
	public static RenderSystem.AutoStorageIndexBuffer sequentialBuffer(PrimitiveTopology topology) {
		return RenderSystem.getSequentialBuffer(topology);
	}

	/** Uploads {@code width} x {@code height} RGBA8 pixels from {@code data} to the top-left of {@code texture}'s first level. */
	public static void writeRgba(GpuTexture texture, java.nio.ByteBuffer data, int width, int height) {
		RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, data, 0, 0, 0, 0, width, height);
	}

	/** A vertex builder writing {@code format} vertices for {@code topology} into {@code bytes}. */
	public static com.mojang.blaze3d.vertex.BufferBuilder bufferBuilder(com.mojang.blaze3d.vertex.ByteBufferBuilder bytes,
			PrimitiveTopology topology, VertexFormat format) {
		return new com.mojang.blaze3d.vertex.BufferBuilder(bytes, topology, format);
	}

	/** Draws {@code view} into the GUI over x0..x1, y0..y1 with the given texture coordinates. */
	public static void blit(net.minecraft.client.gui.GuiGraphicsExtractor g, GpuTextureView view, com.mojang.renderpearl.api.textures.GpuSampler sampler,
			int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1) {
		g.blit(view, sampler, x0, y0, x1, y1, u0, u1, v0, v1);
	}

	/** A copy of the current model-view matrix. */
	public static Matrix4f modelView() {
		return RenderSystem.getModelViewMatrixCopy();
	}
}
