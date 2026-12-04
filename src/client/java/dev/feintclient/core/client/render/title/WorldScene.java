package dev.feintclient.core.client.render.title;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.feintclient.core.FeintCore;
import dev.feintclient.core.client.compat.Gpu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Random;

/**
 * The feint.nz website's three backgrounds, as title screen backgrounds (Client > Menu > Menu theme, or the style button
 * on the title screen). The same scenes as the site's space.js, built from the game's own block, dragon and end crystal
 * textures:
 * <ul>
 * <li>Overworld: a night walk over blocky hills torn by crystal craters, oak trees out at the sides, blocks floating
 * and spinning in the air, and an aurora over a square moon.</li>
 * <li>Nether: the same land as crimson and warped forest either side of a lava river, huge fungi with shroomlights,
 * a blood-red haze and embers.</li>
 * <li>The End: the main End island from high above, its ring of obsidian pillars with spinning end crystals (two
 * caged), the exit portal, the ender dragon circling (the game's model and animation), and purple particles.</li>
 * </ul>
 * Screens ask for it each frame with {@link #request}; {@link #render} draws it onto the main target before the GUI
 * (from GuiRendererMixin), so the screen's glass and buttons sit on top of it.
 */
public final class WorldScene {
	public enum World {
		OVERWORLD("Overworld"), NETHER("Nether"), END("The End");

		private final String label;

		World(String label) {
			this.label = label;
		}

		public String label() {
			return label;
		}

		public static World byLabel(String label) {
			for (World w : values()) {
				if (w.label.equals(label)) {
					return w;
				}
			}
			return null;
		}
	}

	private static final Logger LOGGER = LoggerFactory.getLogger(FeintCore.NAME + "/world-scene");
	private static final VertexFormat FORMAT = DefaultVertexFormat.POSITION_TEX_COLOR;
	private static final int VERTEX = FORMAT.getVertexSize();
	private static final int OFF_UV = 12; // POSITION_TEX_COLOR: position (3 floats), uv (2 floats), colour (4 bytes)
	private static final int OFF_COLOR = 20;

	// ---- the atlas: every block texture in a 32px cell (a 16px tile with its edges wrapped round it), with three
	// smaller copies (the mip levels) below, then the dragon and the end crystal ------------------------------------
	private static final int ATLAS_W = 1024;
	private static final int ATLAS_H = 384;
	private static final int ENTITY_Y = 128;
	private static final int CRYSTAL_X = 256;
	private static final int DIRT = 0, GRASS_TOP = 1, GRASS_SIDE = 2, STONE = 3, LEAVES = 4, LOG = 5, LOG_TOP = 6;
	private static final int NETHERRACK = 7, CRIMSON_TOP = 8, CRIMSON_SIDE = 9, BLACKSTONE = 10, NETHER_WART = 11,
			CRIMSON_STEM = 12, CRIMSON_STEM_TOP = 13, WARPED_TOP = 14, WARPED_SIDE = 15, WARPED_WART = 16, WARPED_STEM = 17,
			WARPED_STEM_TOP = 18, SHROOMLIGHT = 19, GLOWSTONE = 20, GOLD_ORE = 21;
	private static final int END_STONE = 22, OBSIDIAN = 23, BEDROCK = 24, IRON_BARS = 25;
	private static final int LAVA = 26;
	private static final int LAVA_FRAMES = 20;
	private static final String[] TILES = {"dirt", "grass_block_top", "grass_block_side", "stone", "oak_leaves", "oak_log",
			"oak_log_top", "netherrack", "crimson_nylium", "crimson_nylium_side", "blackstone", "nether_wart_block", "crimson_stem",
			"crimson_stem_top", "warped_nylium", "warped_nylium_side", "warped_wart_block", "warped_stem", "warped_stem_top",
			"shroomlight", "glowstone", "nether_gold_ore", "end_stone", "obsidian", "bedrock", "iron_bars"};
	/** Plains grass and oak leaf colours, as the game tints them. */
	private static final int GRASS_TINT = 0x91BD59;
	private static final int FOLIAGE_TINT = 0x77AB2F;

	// how a face is drawn (the fragment shader's kinds)
	private static final int SOLID = 0, UNLIT = 1, CUTOUT = 2, GLOW = 3, LAVA_KIND = 4, CORE = 5, GLASS = 6, DRAGON = 7;

	// ---- the unit cube's faces: top, front (+z), right (+x), left (-x), back (-z), bottom ----------------------------
	private static final int[][][] FACE = {
			{{0, 1, 0}, {1, 1, 0}, {1, 1, 1}, {0, 1, 1}},
			{{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}},
			{{1, 0, 1}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}},
			{{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}},
			{{1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {1, 1, 0}},
			{{0, 0, 1}, {1, 0, 1}, {1, 0, 0}, {0, 0, 0}}};
	private static final float[] SHADE = {0.2f, 0.12f, 0.085f, 0.1f, 0.07f, 0.05f};
	private static final int[][] STEP = {{0, 1, 0}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}, {0, 0, -1}, {0, -1, 0}};
	private static final float[][] UV = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};

	// ---- the land (Overworld and Nether): W columns across, D rows deep, its hills repeating every PERIOD -------------
	private static final int W = 64, D = 56;
	private static final double PERIOD = 14;
	private static final int ISLAND_R = 36, RING_R = 20;
	private static final float DRAGON_SCALE = 0.9f;
	private static final int PARTICLES = 700;
	private static final int ITEMS = 18;

	private static final int CONFIG_BYTES = 64 + 4 * 16 + 11 * 16;
	private static final ByteBuffer CONFIG = ByteBuffer.allocateDirect(CONFIG_BYTES).order(ByteOrder.nativeOrder());
	private static final ByteBuffer SPARK_DATA = ByteBuffer.allocateDirect(PARTICLES * 4 * VERTEX).order(ByteOrder.nativeOrder());
	private static final Identifier ATLAS_ID = Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "world_scene/atlas");

	private static RenderPipeline blockPipeline;
	private static RenderPipeline skyPipeline;
	private static RenderPipeline sparkPipeline;
	private static GpuBuffer config;
	private static GpuBuffer sparkBuffer;
	private static DynamicTexture atlas;
	private static boolean failed;

	private static World wanted;
	private static float wantedDim;
	private static float pointerX;
	private static float pointerY;
	private static World shown;
	private static float swap;
	private static long lastNanos;
	private static double time = 12;
	private static double travel;
	private static float camX;
	private static float camY;
	private static final Map<World, Scene> SCENES = new EnumMap<>(World.class);

	private WorldScene() {
	}

	/**
	 * Asks for {@code world} behind this frame's GUI, dimmed by {@code dim} (0 to 1). The pointer is in -1..1 across the
	 * screen (y down); the camera leans a little toward it.
	 */
	public static void request(World world, float dim, float px, float py) {
		if (failed || world == null) {
			return;
		}
		wanted = world;
		wantedDim = Math.max(0, Math.min(1, dim));
		pointerX = px;
		pointerY = py;
	}

	/** Draws the asked-for scene onto the main render target, before the GUI. */
	public static void render() {
		World world = wanted;
		wanted = null;
		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0 : (float) Math.min(0.1, (now - lastNanos) / 1e9);
		lastNanos = now;
		if (world == null || failed) {
			return;
		}
		if (dt > 0.09f) {
			dt = 1 / 60f;
		}
		if (world != shown) {
			// a quick fade from dark when the world changes
			swap = shown == null ? 0.6f : 1;
			shown = world;
		}
		swap = Math.max(0, swap - dt * 2.6f);
		time += dt;
		try {
			draw(world, dt);
		} catch (RuntimeException e) {
			failed = true;
			LOGGER.error("World backgrounds disabled: could not draw them", e);
		}
	}

	// ================================================================================================= drawing ====

	private static void draw(World world, float dt) {
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.getMainRenderTarget();
		ensureGpu();
		Scene scene = SCENES.computeIfAbsent(world, Scene::build);
		int w = main.width;
		int h = main.height;
		float aspect = w / (float) Math.max(1, h);

		camX += (pointerX * 1.4f - camX) * 0.04f;
		camY += (-pointerY * 0.8f - camY) * 0.04f;
		boolean end = world == World.END;
		if (!end) {
			travel += dt * 0.55;
		}
		double t = time;
		Vector3f eye;
		Vector3f target;
		if (end) {
			double turn = Math.sin(t * 0.09) * 0.09 + Math.sin(t * 0.05 + 1) * 0.05 + camX * 0.05;
			double rise = 55 + Math.sin(t * 0.13 + 2) * 1.2 - camY * 2;
			eye = new Vector3f((float) (Math.sin(turn) * 46), (float) rise, (float) (Math.cos(turn) * 46));
			target = new Vector3f((float) (Math.sin(t * 0.07 + 0.5) * 1.2), 7, (float) (-9 + Math.sin(t * 0.06 + 4)));
		} else {
			eye = new Vector3f(camX, 7.4f + camY, 7);
			target = new Vector3f(camX * 0.4f, 9.2f + camY * 0.5f, -20);
		}
		float fov = 0.95f;
		float far = end ? 160 : 120;
		Matrix4f view = new Matrix4f().lookAt(eye, target, new Vector3f(0, 1, 0));
		// 26.x keeps depth reversed (1 near, 0 far) in 0..1; 1.21.11 runs the usual way
		Matrix4f proj = Gpu.depthZeroToOne() ? new Matrix4f().perspective(fov, aspect, far, 0.1f, true)
				: new Matrix4f().perspective(fov, aspect, 0.1f, far);
		Matrix4f plain = new Matrix4f().perspective(fov, aspect, 0.1f, far);
		Vector4f moon = new Matrix4f(plain).mul(view).transform(new Vector4f(eye.x + 44, eye.y + 27, -60, 1));
		float moonX = (moon.x / moon.w * 0.5f + 0.5f) * w;
		float moonY = (moon.y / moon.w * 0.5f + 0.5f) * h;
		int lavaStep = (int) Math.floor(t * 10) % 38;
		float dim = 1 - (1 - wantedDim) * (1 - swap);

		CONFIG.clear();
		Std140Builder b = Std140Builder.intoBuffer(CONFIG)
				.putMat4f(proj)
				.putVec4(world.ordinal(), (float) (t % 3600), lavaStep < 20 ? lavaStep : 38 - lavaStep, dim)
				.putVec4(D, 0, 0, 0)
				.putVec4(w, h, w * 0.5f, h * 0.68f)
				.putVec4(moonX, moonY, Math.min(w, h) * 0.075f, 0);
		for (int k = 0; k < 11; k++) {
			if (end && k < scene.crystals.size()) {
				float[] c = scene.crystals.get(k);
				b.putVec4(c[0], c[1], c[2], 0.7f);
			} else if (end && k == 10) {
				b.putVec4(scene.portal[0], scene.portal[1], scene.portal[2], 0.55f);
			} else {
				b.putVec4(0, -1000, 0, 0);
			}
		}
		CONFIG.clear();
		buildSparks(world, scene, view, eye, fov, h);
		if (!end) {
			scene.stepItems(dt, (float) t);
		}

		var encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.writeToBuffer(config.slice(), CONFIG);
		encoder.writeToBuffer(sparkBuffer.slice(), SPARK_DATA);
		RenderSystem.AutoStorageIndexBuffer indices = Gpu.sequentialBuffer(PrimitiveTopology.QUADS);
		GpuBuffer indexBuffer = indices.getBuffer(Math.max(scene.maxQuads, PARTICLES) * 6);
		var atlasView = atlas.getTextureView();
		var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

		// the sky, over the whole screen
		try (RenderPass pass = Gpu.openPass(encoder, () -> "Feint world backdrop sky", main.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(Gpu.pipeline(skyPipeline));
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("WorldConfig", config);
			Gpu.drawFullscreen(pass);
		}
		// the blocks, with depth. Every transform is written before the pass opens: no other GPU command may run inside it.
		Drawer draw = new Drawer(view);
		if (!end) {
			// each row of the land slides toward the camera and wraps round to the back
			double offset = travel % D;
			draw.vertices(scene.land.buffer);
			for (int j = 0; j < D; j++) {
				float slide = (float) (mod(j + offset, D) - j);
				draw.range(scene.land, j, 0, 0, new Vector3f(0, 0, slide), null);
			}
			draw.vertices(scene.cubes.buffer);
			for (Item it : scene.items) {
				Matrix4f model = new Matrix4f().translate(it.x, it.y, it.z).scale(it.size * it.scale).rotateY(it.ay).rotateX(it.ax);
				draw.range(scene.cubes, it.kind, 1, 0, null, model);
			}
		} else {
			float fogNear = eye.length() - 30;
			draw.vertices(scene.land.buffer);
			draw.range(scene.land, 0, 1, fogNear, null, null);
			// the crystals: a pink core and two glass frames, each turning its own way and bobbing; two inside cages
			draw.vertices(scene.cubes.buffer);
			for (int k = 0; k < scene.crystals.size(); k++) {
				float[] c = scene.crystals.get(k);
				double ct = t + c[4];
				float y = (float) (c[1] + Math.sin(ct * 1.6) * 0.3);
				float[][] parts = {{0, 0.8f, (float) (ct * 1.4), (float) (ct * 0.9)}, {1, 1.05f, (float) -ct, 0.62f},
						{1, 1.25f, (float) (ct * 0.7), -0.62f}};
				for (float[] p : parts) {
					Matrix4f model = new Matrix4f().translate(c[0], y, c[2]).scale(p[1]).rotateY(p[2]).rotateX(p[3]);
					draw.range(scene.cubes, (int) p[0], 1, fogNear, null, model);
				}
				if (c[3] > 0.5f) {
					draw.range(scene.cubes, 2, 1, fogNear, null, new Matrix4f().translate(c[0], c[1] - 0.5f, c[2]).scale(3));
				}
			}
			draw.vertices(scene.dragon.buffer);
			Dragon.draw(draw, scene.dragon, t, fogNear);
		}
		try (RenderPass pass = Gpu.openPass(encoder, () -> "Feint world backdrop", main.getColorTextureView(), Optional.empty(),
				main.getDepthTextureView(), OptionalDouble.of(0))) {
			pass.setPipeline(Gpu.pipeline(blockPipeline));
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("WorldConfig", config);
			pass.bindTexture("AtlasSampler", atlasView, nearest);
			pass.setIndexBuffer(indexBuffer, indices.type());
			draw.replay(pass);
		}
		// the particles, added on top
		GpuBufferSlice sparkTransform = RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(1, 1, 1, 1), new Vector3f(),
				new Matrix4f());
		try (RenderPass pass = Gpu.openPass(encoder, () -> "Feint world backdrop particles", main.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(Gpu.pipeline(sparkPipeline));
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("WorldConfig", config);
			pass.setUniform("DynamicTransforms", sparkTransform);
			Gpu.vertices(pass, sparkBuffer);
			pass.setIndexBuffer(indexBuffer, indices.type());
			Gpu.drawIndexed(pass, PARTICLES * 6, 0, 0);
		}
	}

	/** Records ranges of a mesh with their own model matrix, slide and fog, then draws them all in one pass. */
	private static final class Drawer {
		private final Matrix4f view;
		private final List<Object> ops = new ArrayList<>();

		Drawer(Matrix4f view) {
			this.view = view;
		}

		void vertices(GpuBuffer buffer) {
			ops.add(buffer);
		}

		void range(Mesh mesh, int group, float fogMode, float fogNear, Vector3f slide, Matrix4f model) {
			int count = mesh.counts[group];
			if (count == 0) {
				return;
			}
			GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(fogMode, fogNear, 0, 0),
					slide == null ? new Vector3f() : slide, model == null ? new Matrix4f() : model);
			ops.add(new int[] {count * 6, mesh.starts[group] * 4});
			ops.add(transform);
		}

		void replay(RenderPass pass) {
			for (int i = 0; i < ops.size(); i++) {
				Object op = ops.get(i);
				if (op instanceof GpuBuffer buffer) {
					Gpu.vertices(pass, buffer);
				} else if (op instanceof int[] call) {
					pass.setUniform("DynamicTransforms", (GpuBufferSlice) ops.get(++i));
					Gpu.drawIndexed(pass, call[0], 0, call[1]);
				}
			}
		}
	}

	private static double mod(double a, double m) {
		return ((a % m) + m) % m;
	}

	private static float smoothstep(float e0, float e1, float x) {
		float k = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
		return k * k * (3 - 2 * k);
	}

	/** The particles for this frame: camera-facing squares, sized and faded as the site's point sprites are. */
	private static void buildSparks(World world, Scene scene, Matrix4f view, Vector3f eye, float fov, int height) {
		boolean end = world == World.END;
		float t = (float) time;
		Vector3f right = new Vector3f(view.m00(), view.m10(), view.m20());
		Vector3f up = new Vector3f(view.m01(), view.m11(), view.m21());
		float focal = height / 2f / (float) Math.tan(fov / 2);
		float scale = 30 * Math.max(1, height / 900f);
		SPARK_DATA.clear();
		Vector3f p = new Vector3f();
		Vector4f v = new Vector4f();
		for (int i = 0; i < PARTICLES; i++) {
			float[] s = scene.particles[i];
			float seed = s[3];
			p.set(s[0], s[1], s[2]);
			p.y = (float) (mod(p.y + t * (0.15f + seed * 0.25f) * (end ? 0.7f : 1) + 4, 22) - 4);
			p.x += (float) Math.sin(t * 0.3f + seed * 40) * (end ? 0.7f : 0.3f);
			view.transform(v.set(p, 1));
			float depth = -v.z;
			float alpha = 0;
			float half = 0;
			if (depth > 0.2f) {
				float px = Math.max(1.5f, Math.min(9, scale * (0.7f + seed * 1.4f) / depth));
				half = px / 2 * depth / focal;
				float fade = smoothstep(-4, 0, p.y) * smoothstep(18, 12, p.y);
				alpha = fade * smoothstep(end ? 80 : 40, 6, depth) * (0.25f + seed * 0.75f)
						* (0.65f + 0.35f * (float) Math.sin(t * 2 + seed * 70));
				if (end) {
					alpha *= 1.4f;
				}
			}
			int a = Math.round(Math.max(0, Math.min(1, alpha)) * 255);
			int colour = a << 24 | 0xFFFFFF;
			for (int k = 0; k < 4; k++) {
				float sx = k == 0 || k == 3 ? -half : half;
				float sy = k < 2 ? -half : half;
				int at = (i * 4 + k) * VERTEX;
				SPARK_DATA.putFloat(at, p.x + right.x * sx + up.x * sy);
				SPARK_DATA.putFloat(at + 4, p.y + right.y * sx + up.y * sy);
				SPARK_DATA.putFloat(at + 8, p.z + right.z * sx + up.z * sy);
				SPARK_DATA.putFloat(at + OFF_UV, k == 0 || k == 3 ? 0 : 1);
				SPARK_DATA.putFloat(at + OFF_UV + 4, k < 2 ? 0 : 1);
				SPARK_DATA.put(at + OFF_COLOR, (byte) 255);
				SPARK_DATA.put(at + OFF_COLOR + 1, (byte) 255);
				SPARK_DATA.put(at + OFF_COLOR + 2, (byte) 255);
				SPARK_DATA.put(at + OFF_COLOR + 3, (byte) (colour >>> 24));
			}
		}
		SPARK_DATA.position(0).limit(PARTICLES * 4 * VERTEX);
	}

	// ================================================================================================ GPU setup ====

	private static void ensureGpu() {
		if (blockPipeline == null) {
			BindGroupLayout configLayout = BindGroupLayout.builder().withUniform("WorldConfig", UniformType.UNIFORM_BUFFER).build();
			blockPipeline = RenderPipelines.register(dev.feintclient.core.client.compat.legacy.LegacyPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
					.withLocation(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "pipeline/world_scene"))
					.withVertexShader(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "core/world_scene"))
					.withFragmentShader(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "core/world_scene"))
					.withBindGroupLayout(BindGroupLayout.builder().withSampler("AtlasSampler").build())
					.withBindGroupLayout(configLayout)
					.withVertexBinding(0, FORMAT)
					.withPrimitiveTopology(PrimitiveTopology.QUADS)
					.withColorTargetState(ColorTargetState.DEFAULT)
					.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
					.withCull(false)
					.build());
			skyPipeline = RenderPipelines.register(dev.feintclient.core.client.compat.legacy.LegacyPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
					.withLocation(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "pipeline/world_sky"))
					.withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
					.withFragmentShader(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "core/world_sky"))
					.withBindGroupLayout(configLayout)
					.withColorTargetState(ColorTargetState.DEFAULT)
					.withDepthStencilState(Optional.empty())
					.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
					.build());
			sparkPipeline = RenderPipelines.register(dev.feintclient.core.client.compat.legacy.LegacyPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
					.withLocation(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "pipeline/world_spark"))
					.withVertexShader(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "core/world_spark"))
					.withFragmentShader(Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "core/world_spark"))
					.withBindGroupLayout(configLayout)
					.withVertexBinding(0, FORMAT)
					.withPrimitiveTopology(PrimitiveTopology.QUADS)
					.withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.LIGHTNING), GpuFormat.RGBA8_UNORM,
							ColorTargetState.WRITE_COLOR))
					.withDepthStencilState(Optional.empty())
					.withCull(false)
					.build());
		}
		if (config == null) {
			config = RenderSystem.getDevice().createBuffer(() -> "Feint world backdrop config",
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, CONFIG_BYTES);
			sparkBuffer = RenderSystem.getDevice().createBuffer(() -> "Feint world backdrop particles",
					GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, PARTICLES * 4 * VERTEX);
		}
		if (atlas == null) {
			buildAtlas();
		}
	}

	/** Drops the atlas so it is rebuilt from the current resource packs the next time it is drawn. */
	public static void reload() {
		if (atlas != null) {
			Minecraft.getInstance().getTextureManager().release(ATLAS_ID);
			atlas = null;
		}
	}

	private static void buildAtlas() {
		Minecraft mc = Minecraft.getInstance();
		int[] pixels = new int[ATLAS_W * ATLAS_H];
		List<int[]> tiles = new ArrayList<>();
		for (String name : TILES) {
			int[] tile = tile(mc, "textures/block/" + name + ".png", 0);
			if (name.equals("grass_block_top")) {
				tint(tile, GRASS_TINT);
			} else if (name.equals("oak_leaves")) {
				tint(tile, FOLIAGE_TINT);
			} else if (name.equals("grass_block_side")) {
				int[] overlay = tile(mc, "textures/block/grass_block_side_overlay.png", 0);
				tint(overlay, GRASS_TINT);
				for (int i = 0; i < 256; i++) {
					if ((overlay[i] >>> 24) > 127) {
						tile[i] = overlay[i] | 0xFF000000;
					}
				}
			}
			tiles.add(tile);
		}
		for (int f = 0; f < LAVA_FRAMES; f++) {
			tiles.add(tile(mc, "textures/block/lava_still.png", f));
		}
		for (int cell = 0; cell < tiles.size(); cell++) {
			int[] tile = tiles.get(cell);
			for (int level = 0; level < 4; level++) {
				int size = 16 >> level;
				int pad = 8 >> level;
				int box = 32 >> level;
				int x0 = (cell % 32) * box;
				int y0 = 128 - (128 >> level) + (cell / 32) * box;
				int[] small = shrink(tile, level);
				for (int y = 0; y < box; y++) {
					for (int x = 0; x < box; x++) {
						int sx = Math.floorMod(x - pad, size);
						int sy = Math.floorMod(y - pad, size);
						pixels[(y0 + y) * ATLAS_W + x0 + x] = small[sy * size + sx];
					}
				}
			}
		}
		copyInto(pixels, image(mc, "textures/entity/enderdragon/dragon.png"), 0, ENTITY_Y, 256, 256);
		copyInto(pixels, image(mc, "textures/entity/end_crystal/end_crystal.png"), CRYSTAL_X, ENTITY_Y, 64, 32);
		DynamicTexture texture = new DynamicTexture(() -> "Feint world backdrop atlas", ATLAS_W, ATLAS_H, false);
		NativeImage target = texture.getPixels();
		for (int y = 0; y < ATLAS_H; y++) {
			for (int x = 0; x < ATLAS_W; x++) {
				target.setPixel(x, y, pixels[y * ATLAS_W + x]);
			}
		}
		texture.upload();
		mc.getTextureManager().register(ATLAS_ID, texture);
		atlas = texture;
	}

	/** One 16x16 frame of a texture (frame {@code frame} of an animated strip), resampled if a pack made it bigger. */
	private static int[] tile(Minecraft mc, String path, int frame) {
		int[] out = new int[256];
		int[][] img = image(mc, path);
		if (img == null) {
			java.util.Arrays.fill(out, 0xFFFF00FF);
			return out;
		}
		int w = img[0].length;
		int frames = Math.max(1, img.length / w);
		int top = (frame % frames) * w;
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				out[y * 16 + x] = img[top + y * w / 16][x * w / 16];
			}
		}
		return out;
	}

	/** A texture's pixels as [y][x] ARGB, or null when it can't be read. */
	private static int[][] image(Minecraft mc, String path) {
		var resource = mc.getResourceManager().getResource(Identifier.withDefaultNamespace(path));
		if (resource.isEmpty()) {
			LOGGER.warn("World backdrop: no texture {}", path);
			return null;
		}
		try (InputStream in = resource.get().open(); NativeImage img = NativeImage.read(in)) {
			int[][] out = new int[img.getHeight()][img.getWidth()];
			for (int y = 0; y < img.getHeight(); y++) {
				for (int x = 0; x < img.getWidth(); x++) {
					out[y][x] = img.getPixel(x, y);
				}
			}
			return out;
		} catch (Exception e) {
			LOGGER.warn("World backdrop: could not read {}", path, e);
			return null;
		}
	}

	private static void copyInto(int[] pixels, int[][] img, int x0, int y0, int w, int h) {
		if (img == null) {
			return;
		}
		int iw = img[0].length;
		int ih = img.length;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				pixels[(y0 + y) * ATLAS_W + x0 + x] = img[y * ih / h][x * iw / w];
			}
		}
	}

	private static void tint(int[] tile, int rgb) {
		int tr = rgb >> 16 & 0xFF;
		int tg = rgb >> 8 & 0xFF;
		int tb = rgb & 0xFF;
		for (int i = 0; i < tile.length; i++) {
			int c = tile[i];
			int r = (c >> 16 & 0xFF) * tr / 255;
			int g = (c >> 8 & 0xFF) * tg / 255;
			int b = (c & 0xFF) * tb / 255;
			tile[i] = c & 0xFF000000 | r << 16 | g << 8 | b;
		}
	}

	/** The tile box-filtered down {@code level} times (16, 8, 4 or 2 pixels square). */
	private static int[] shrink(int[] tile, int level) {
		int size = 16 >> level;
		int step = 1 << level;
		int[] out = new int[size * size];
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				long a = 0;
				long r = 0;
				long g = 0;
				long b = 0;
				for (int dy = 0; dy < step; dy++) {
					for (int dx = 0; dx < step; dx++) {
						int c = tile[(y * step + dy) * 16 + x * step + dx];
						int ca = c >>> 24;
						a += ca;
						r += (c >> 16 & 0xFF) * ca;
						g += (c >> 8 & 0xFF) * ca;
						b += (c & 0xFF) * ca;
					}
				}
				int n = step * step;
				int oa = (int) (a / n);
				out[y * size + x] = a == 0 ? 0 : oa << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
			}
		}
		return out;
	}

	// ================================================================================================== meshes ====

	/** Quads in groups (rows of land, item kinds, dragon parts), uploaded as one vertex buffer. */
	private static final class Mesh {
		GpuBuffer buffer;
		int[] starts;
		int[] counts;
		int quads;
	}

	/** Builds quads into numbered groups, then uploads them group after group. */
	private static final class Quads {
		private final Map<Integer, Group> groups = new LinkedHashMap<>();
		private int groupCount;

		private static final class Group {
			float[] f = new float[20 * 64];
			int[] c = new int[4 * 64];
			int vertices;
		}

		Group group(int g) {
			groupCount = Math.max(groupCount, g + 1);
			return groups.computeIfAbsent(g, k -> new Group());
		}

		void vertex(int g, float x, float y, float z, float u, float v, int colour) {
			Group q = group(g);
			if (q.vertices * 5 + 5 > q.f.length) {
				q.f = java.util.Arrays.copyOf(q.f, q.f.length * 2);
				q.c = java.util.Arrays.copyOf(q.c, q.c.length * 2);
			}
			int i = q.vertices * 5;
			q.f[i] = x;
			q.f[i + 1] = y;
			q.f[i + 2] = z;
			q.f[i + 3] = u;
			q.f[i + 4] = v;
			q.c[q.vertices] = colour;
			q.vertices++;
		}

		/** One face of the unit block at (x, y, z): a cell of the atlas, turned a quarter {@code turn} times. */
		void face(int g, int f, float x, float y, float z, int cell, int kind, int turn) {
			int colour = colour(SHADE[f], cell, kind);
			for (int k = 0; k < 4; k++) {
				int[] c = FACE[f][k];
				float u = UV[k][0];
				float v = UV[k][1];
				for (int r = 0; r < turn; r++) {
					float nu = 1 - v;
					v = u;
					u = nu;
				}
				vertex(g, x + c[0], y + c[1], z + c[2], u, v, colour);
			}
		}

		Mesh upload(String label) {
			Mesh mesh = new Mesh();
			mesh.starts = new int[groupCount];
			mesh.counts = new int[groupCount];
			int vertices = 0;
			for (Group q : groups.values()) {
				vertices += q.vertices;
			}
			mesh.quads = vertices / 4;
			if (vertices == 0) {
				return mesh;
			}
			try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertices * VERTEX)) {
				BufferBuilder builder = Gpu.bufferBuilder(bytes, PrimitiveTopology.QUADS, FORMAT);
				int quad = 0;
				for (int g = 0; g < groupCount; g++) {
					Group q = groups.get(g);
					mesh.starts[g] = quad;
					if (q == null) {
						continue;
					}
					for (int i = 0; i < q.vertices; i++) {
						builder.addVertex(q.f[i * 5], q.f[i * 5 + 1], q.f[i * 5 + 2]).setUv(q.f[i * 5 + 3], q.f[i * 5 + 4])
								.setColor(q.c[i]);
					}
					mesh.counts[g] = q.vertices / 4;
					quad += q.vertices / 4;
				}
				try (MeshData data = builder.buildOrThrow()) {
					mesh.buffer = RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_VERTEX, data.vertexBuffer());
				}
			}
			return mesh;
		}
	}

	/** A face's colour: its light, its atlas cell and how it is drawn (see world_scene.fsh). */
	private static int colour(float shade, int cell, int kind) {
		int light = Math.round(Math.min(1, shade * 6.2f / 1.25f) * 255);
		return 0xFF000000 | light << 16 | (cell & 0xFF) << 8 | kind;
	}

	// the site's noise, so the land comes out the same shape
	private static double lattice(double x, double z) {
		double h = Math.sin(x * 12.9898 + mod(z, PERIOD) * 78.233) * 43758.5453;
		return h - Math.floor(h);
	}

	private static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}

	private static double valueNoise(double x, double z) {
		double xi = Math.floor(x);
		double zi = Math.floor(z);
		double xf = smooth(x - xi);
		double zf = smooth(z - zi);
		double a = lattice(xi, zi);
		double b = lattice(xi + 1, zi);
		double c = lattice(xi, zi + 1);
		double d = lattice(xi + 1, zi + 1);
		return a + (b - a) * xf + (c - a) * zf + (a - b - c + d) * xf * zf;
	}

	/** The site's seeded random numbers (a Park-Miller generator), so trees and fungi stand in the same places. */
	private static final class Lcg {
		private long state;

		Lcg(long seed) {
			state = seed;
		}

		double next() {
			state = state * 16807 % 2147483647L;
			return state / 2147483647.0;
		}
	}

	private record Tree(int i, int j, int top) {
	}

	/** Floating block (Overworld and Nether): on a soft spring round its home spot, spinning, shoved by the land. */
	private static final class Item {
		int kind;
		int side;
		float homeX, homeY, homeZ, size, x, y, z, vx, vy, vz, ay, ax, spinY, wy, stuck, lostTime, scale, phase, sway;
		boolean touching, lost;
		final float[] wander = new float[3];
		final float[] wanderRate = new float[3];
		final float[] wanderPhase = new float[3];
	}

	/** One world, built once. */
	private static final class Scene {
		final World world;
		Mesh land;
		Mesh cubes;
		Mesh dragon;
		int maxQuads;
		int[][] heights;
		final List<Tree> trees = new ArrayList<>();
		final List<float[]> crystals = new ArrayList<>();
		final float[] portal = new float[3];
		final float[][] particles = new float[PARTICLES][];
		final List<Item> items = new ArrayList<>();
		final Random random = new Random();
		double lastTravel = travel;

		private Scene(World world) {
			this.world = world;
		}

		static Scene build(World world) {
			Scene s = new Scene(world);
			Random r = new Random(world.ordinal() * 31L + 5);
			for (int i = 0; i < PARTICLES; i++) {
				s.particles[i] = world == World.END
						? new float[] {(r.nextFloat() - 0.5f) * 64, r.nextFloat() * 22 - 4, (r.nextFloat() - 0.5f) * 60, (float) Math.pow(r.nextFloat(), 2)}
						: new float[] {(r.nextFloat() - 0.5f) * 40, r.nextFloat() * 22 - 4, -r.nextFloat() * 40 + 4, (float) Math.pow(r.nextFloat(), 2)};
			}
			if (world == World.END) {
				s.buildIsland();
				s.buildCrystalCubes();
				s.dragon = Dragon.build();
			} else {
				s.buildLand();
				s.buildItemCubes();
				for (int i = 0; i < ITEMS; i++) {
					Item it = new Item();
					it.side = i % 2 == 1 ? 1 : -1;
					it.kind = i % 4;
					s.spawn(it, true);
					s.items.add(it);
				}
			}
			s.maxQuads = Math.max(s.land.quads, Math.max(s.cubes.quads, s.dragon == null ? 0 : s.dragon.quads));
			return s;
		}

		// ---- the rolling land ----------------------------------------------------------------------------------

		private void buildLand() {
			int[][] h = new int[W][D];
			for (int i = 0; i < W; i++) {
				for (int j = 0; j < D; j++) {
					double x = i / 4.0;
					double z = j / (double) D * PERIOD;
					// a valley down the middle keeps the land low under the menu
					double valley = Math.min(1, Math.abs(i - W / 2.0) / (W * 0.28));
					double v = valueNoise(x, z) * 4.5 + valueNoise(x * 2.1 + 9, z * 2) * 1.8;
					h[i][j] = Math.max(0, (int) Math.floor(v * (0.35 + valley * 0.9)));
				}
			}
			// crystal PvP damage: blast craters showing dirt and stone, wrapping along z with the land
			Lcg rnd = new Lcg(7);
			int[][] blasted = new int[W][D];
			for (int k = 0; k < 22; k++) {
				double ci = rnd.next() * W;
				double cj = rnd.next() * D;
				double r = 1.6 + rnd.next() * 2.6;
				for (int i = Math.max(0, (int) Math.floor(ci - r - 1)); i < Math.min(W, (int) Math.ceil(ci + r + 1)); i++) {
					int reach = (int) Math.ceil(r + 1);
					for (int dj = -reach; dj <= reach; dj++) {
						int j = Math.floorMod((int) Math.floor(cj) + dj, D);
						double d = Math.hypot(i + 0.5 - ci, Math.floor(cj) + dj + 0.5 - cj);
						if (d < r) {
							h[i][j] = Math.max(-1, h[i][j] - (int) Math.round((1 - d * d / (r * r)) * r * 0.9 + rnd.next() * 0.6));
						}
						if (d < r + 0.7) {
							blasted[i][j] = Math.max(blasted[i][j], d < r * 0.6 ? 2 : 1);
						}
					}
				}
			}
			heights = h;
			Quads overworld = new Quads();
			for (int i = 0; i < W; i++) {
				for (int j = 0; j < D; j++) {
					int top = h[i][j];
					float x = i - W / 2f;
					float z = j - D;
					int blast = blasted[i][j];
					for (int y = 0; y <= top; y++) {
						double seed = lattice(i * 3 + y * 11, j) + y * 0.13;
						double frac = seed % 1;
						boolean torn = blast == 2 || (blast == 1 && frac > 0.45);
						int type = y == top && !torn ? GRASS_TOP
								: y >= top - (blast == 2 ? 0 : blast != 0 ? 1 : 2) && frac > (blast == 2 ? 0.5 : 0) ? DIRT : STONE;
						int topCell = type == GRASS_TOP ? GRASS_TOP : type;
						int sideCell = type == GRASS_TOP ? GRASS_SIDE : type;
						int turn = type == GRASS_TOP ? (int) Math.floor(frac * 4) : 0;
						if (y == top) {
							overworld.face(j, 0, x, y, z, topCell, SOLID, turn);
						}
						int nearH = j + 1 < D ? h[i][j + 1] : -1;
						if (y > nearH) {
							overworld.face(j, 1, x, y, z, sideCell, SOLID, 0);
						}
						if (i + 1 >= W || y > h[i + 1][j]) {
							overworld.face(j, 2, x, y, z, sideCell, SOLID, 0);
						}
						if (i == 0 || y > h[i - 1][j]) {
							overworld.face(j, 3, x, y, z, sideCell, SOLID, 0);
						}
					}
				}
			}
			// oak trees, out at the sides only, never on blasted ground; each slides with its trunk's row
			List<int[]> spots = new ArrayList<>();
			for (int j = 0; j < D; j++) {
				for (int i = 2; i < W - 2; i++) {
					boolean outside = Math.abs(i + 0.5 - W / 2.0) > 14;
					if (!outside || blasted[i][j] != 0 || h[i][j] < 0 || rnd.next() > 0.012) {
						continue;
					}
					boolean near = false;
					for (int[] t : spots) {
						if (Math.abs(t[0] - i) < 6 && Math.min(Math.abs(t[1] - j), D - Math.abs(t[1] - j)) < 6) {
							near = true;
							break;
						}
					}
					if (!near) {
						spots.add(new int[] {i, j});
					}
				}
			}
			List<int[]> treeTops = new ArrayList<>();
			for (int[] spot : spots) {
				int i = spot[0];
				int j = spot[1];
				int ground = h[i][j] + 1;
				float x = i - W / 2f;
				float z = j - D;
				int trunk = 4 + (int) Math.floor(rnd.next() * 2);
				int top = ground + trunk;
				treeTops.add(new int[] {i, j, top + 2});
				rnd.next();
				for (int y = ground; y < top; y++) {
					for (int f = 1; f <= 4; f++) {
						overworld.face(j, f, x, y, z, LOG, SOLID, 0);
					}
					if (y == top - 1) {
						overworld.face(j, 0, x, y, z, LOG_TOP, SOLID, 0);
					}
				}
				for (int y = top - 2; y <= top + 1; y++) {
					int r = y < top ? 2 : 1;
					for (int dx = -r; dx <= r; dx++) {
						for (int dz = -r; dz <= r; dz++) {
							if (dx == 0 && dz == 0 && y < top) {
								continue;
							}
							boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
							if (corner && (y == top + 1 || rnd.next() < 0.5)) {
								continue;
							}
							if (y == top + 1 && r == 1 && dx != 0 && dz != 0) {
								continue;
							}
							for (int f = 0; f < 6; f++) {
								rnd.next();
								overworld.face(j, f, x + dx, y, z + dz, LEAVES, CUTOUT, 0);
							}
						}
					}
				}
			}
			if (world == World.OVERWORLD) {
				for (int[] t : treeTops) {
					trees.add(new Tree(t[0], t[1], t[2]));
				}
				land = overworld.upload("Feint world backdrop land");
				return;
			}
			buildNether(h, treeTops);
		}

		// The same land as the Nether: warped forest on the left, crimson on the right, a lava river down the middle
		// and lava in the blast holes, cliffs at the far sides, and huge fungi where the oak trees stand
		private void buildNether(int[][] base, List<int[]> treeTops) {
			int[][] nh = new int[W][D];
			for (int i = 0; i < W; i++) {
				for (int j = 0; j < D; j++) {
					double x = i + 0.5 - W / 2.0;
					double river = W * 0.11 + Math.sin(j / (double) D * Math.PI * 4) * 2 + Math.sin(j / (double) D * Math.PI * 2 + 1) * 1.5;
					int hh = base[i][j];
					nh[i][j] = (Math.abs(x) < river && hh <= 1) || hh < 0 ? -1
							: hh + (int) Math.floor(Math.max(0, Math.abs(x) - W * 0.3) * 0.45);
				}
			}
			heights = nh;
			Quads q = new Quads();
			for (int i = 0; i < W; i++) {
				for (int j = 0; j < D; j++) {
					int top = nh[i][j];
					float x = i - W / 2f;
					float z = j - D;
					if (top < 0) {
						q.face(j, 0, x, -1, z, LAVA, LAVA_KIND, 0);
						continue;
					}
					boolean warped = warpedAt(i, j);
					for (int y = 0; y <= top; y++) {
						double seed = lattice(i * 3 + y * 11, j + 3) + y * 0.13;
						double deep = seed % 1;
						int rock = deep > 0.97 ? GOLD_ORE : deep > 0.8 && y < top - 1 ? BLACKSTONE : NETHERRACK;
						int side = y == top ? (warped ? WARPED_SIDE : CRIMSON_SIDE) : rock;
						if (y == top) {
							q.face(j, 0, x, y, z, warped ? WARPED_TOP : CRIMSON_TOP, SOLID, (int) Math.floor(deep * 4));
						}
						int nearH = j + 1 < D ? nh[i][j + 1] : -1;
						if (y > nearH) {
							q.face(j, 1, x, y, z, side, SOLID, 0);
						}
						if (i + 1 >= W || y > nh[i + 1][j]) {
							q.face(j, 2, x, y, z, side, SOLID, 0);
						}
						if (i == 0 || y > nh[i - 1][j]) {
							q.face(j, 3, x, y, z, side, SOLID, 0);
						}
					}
				}
			}
			Lcg nrnd = new Lcg(11);
			for (int[] t : treeTops) {
				int i = t[0];
				int j = t[1];
				if (nh[i][j] < 0) {
					trees.add(new Tree(i, j, 0));
					continue;
				}
				boolean warped = warpedAt(i, j);
				int ground = nh[i][j] + 1;
				float x = i - W / 2f;
				float z = j - D;
				int top = ground + 5 + (int) Math.floor(nrnd.next() * 4);
				trees.add(new Tree(i, j, top + 2));
				int stem = warped ? WARPED_STEM : CRIMSON_STEM;
				int stemTop = warped ? WARPED_STEM_TOP : CRIMSON_STEM_TOP;
				int wart = warped ? WARPED_WART : NETHER_WART;
				Map<Long, Integer> blocks = new LinkedHashMap<>();
				for (int y = ground; y < top; y++) {
					blocks.put(key(0, y, 0), stem);
				}
				for (int dx = -1; dx <= 1; dx++) {
					for (int dz = -1; dz <= 1; dz++) {
						blocks.put(key(dx, top + 1, dz), wart);
					}
				}
				for (int dx = -2; dx <= 2; dx++) {
					for (int dz = -2; dz <= 2; dz++) {
						if (Math.abs(dx) + Math.abs(dz) < 4) {
							blocks.put(key(dx, top, dz), wart);
						}
					}
				}
				for (int dx = -2; dx <= 2; dx++) {
					for (int dz = -2; dz <= 2; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != 2 || Math.abs(dx) + Math.abs(dz) == 4) {
							continue;
						}
						int hang = 1 + (int) Math.floor(nrnd.next() * 3);
						for (int k = 1; k <= hang; k++) {
							blocks.put(key(dx, top - k, dz), wart);
						}
					}
				}
				if (nrnd.next() < 0.25) {
					List<int[]> lightSpots = new ArrayList<>(List.of(new int[] {1, 0}, new int[] {-1, 0}, new int[] {0, 1}, new int[] {0, -1}));
					for (int n = 1 + (int) Math.floor(nrnd.next() * 2); n > 0; n--) {
						int[] spot = lightSpots.remove((int) Math.floor(nrnd.next() * lightSpots.size()));
						blocks.put(key(spot[0], top - 1, spot[1]), SHROOMLIGHT);
					}
				}
				for (Map.Entry<Long, Integer> e : blocks.entrySet()) {
					int[] p = unkey(e.getKey());
					int cell = e.getValue();
					for (int f = 0; f < 6; f++) {
						if (blocks.containsKey(key(p[0] + STEP[f][0], p[1] + STEP[f][1], p[2] + STEP[f][2]))) {
							continue;
						}
						if (f == 5 && p[1] == ground) {
							continue;
						}
						int faceCell = cell == stem && (f == 0 || f == 5) ? stemTop : cell;
						q.face(j, f, x + p[0], p[1], z + p[2], faceCell, faceCell == SHROOMLIGHT ? GLOW : SOLID, 0);
					}
				}
			}
			land = q.upload("Feint world backdrop Nether");
		}

		private static boolean warpedAt(int i, int j) {
			return i + 0.5 - W / 2.0 + (valueNoise(i / 4.0 + 70, j / (double) D * PERIOD) - 0.5) * 12 < 0;
		}

		private static long key(int x, int y, int z) {
			return ((long) (x + 512) * 1024 + (y + 512)) * 1024 + (z + 512);
		}

		private static int[] unkey(long k) {
			int z = (int) (k % 1024) - 512;
			int y = (int) (k / 1024 % 1024) - 512;
			int x = (int) (k / (1024L * 1024)) - 512;
			return new int[] {x, y, z};
		}

		/** The floating blocks: a grass block (nylium in the Nether), stone (blackstone), leaves (wart block), dirt (netherrack). */
		private void buildItemCubes() {
			Quads q = new Quads();
			boolean nether = world == World.NETHER;
			int[][] kinds = nether
					? new int[][] {{CRIMSON_TOP, CRIMSON_SIDE, NETHERRACK}, {BLACKSTONE, BLACKSTONE, BLACKSTONE},
							{NETHER_WART, NETHER_WART, NETHER_WART}, {NETHERRACK, NETHERRACK, NETHERRACK}}
					: new int[][] {{GRASS_TOP, GRASS_SIDE, DIRT}, {STONE, STONE, STONE}, {LEAVES, LEAVES, LEAVES}, {DIRT, DIRT, DIRT}};
			for (int k = 0; k < kinds.length; k++) {
				for (int f = 0; f < 6; f++) {
					int cell = f == 0 ? kinds[k][0] : f == 5 ? kinds[k][2] : kinds[k][1];
					q.face(k, f, -0.5f, -0.5f, -0.5f, cell, cell == LEAVES ? CUTOUT : SOLID, 0);
				}
			}
			cubes = q.upload("Feint world backdrop blocks");
		}

		// ---- the End's main island --------------------------------------------------------------------------------

		private double edge(double x, double z) {
			return Math.hypot(x, z) + (valueNoise(x / 8 + 60, z / 8 + 2) - 0.5) * 3.5;
		}

		private double rolling(double x, double z) {
			double r = edge(x, z);
			double t = r / ISLAND_R;
			double swell = (valueNoise(x / 11 + 20, z / 11 + 5) - 0.5) * 2.4 + (valueNoise(x / 5 + 3, z / 5 + 11) - 0.5) * 0.8;
			return Math.round(3.2 - t * t * 3 + swell - Math.max(0, r - (ISLAND_R - 3)) * 0.9);
		}

		private void buildIsland() {
			Map<Long, Integer> blocks = new HashMap<>();
			int level = -99;
			for (int x = -9; x <= 9; x++) {
				for (int z = -9; z <= 9; z++) {
					double d = Math.hypot(x, z);
					if (d >= 6 && d <= 9) {
						level = Math.max(level, (int) rolling(x, z));
					}
				}
			}
			final int flat = level;
			java.util.function.IntBinaryOperator surface = (x, z) -> {
				double d = Math.hypot(x, z);
				if (d < 9) {
					return flat;
				}
				if (d < 13) {
					return (int) Math.round(flat + (rolling(x, z) - flat) * (d - 9) / 4);
				}
				return (int) rolling(x, z);
			};
			for (int x = -ISLAND_R - 3; x <= ISLAND_R + 3; x++) {
				for (int z = -ISLAND_R - 3; z <= ISLAND_R + 3; z++) {
					double r = edge(x, z);
					if (r > ISLAND_R) {
						continue;
					}
					int top = surface.applyAsInt(x, z);
					int bottom = -2 - (int) Math.round(Math.pow(1 - r / ISLAND_R, 0.75) * 20 + (valueNoise(x / 3.0, z / 3.0 + 40) - 0.5) * 3);
					for (int y = Math.min(bottom, top - 1); y <= top; y++) {
						blocks.put(key(x, y, z), END_STONE);
					}
				}
			}
			// the exit portal: a bedrock floor set into the flat ground, a one-block rim and a pillar up the middle
			for (int x = -4; x <= 4; x++) {
				for (int z = -4; z <= 4; z++) {
					double d = Math.hypot(x, z);
					if (d < 3.6) {
						blocks.put(key(x, flat, z), BEDROCK);
					}
					if (d >= 2.6 && d < 3.6) {
						blocks.put(key(x, flat + 1, z), BEDROCK);
					}
				}
			}
			for (int y = flat + 1; y <= flat + 4; y++) {
				blocks.put(key(0, y, 0), BEDROCK);
			}
			portal[0] = 0.5f;
			portal[1] = flat + 2.5f;
			portal[2] = 0.5f;
			// ten obsidian pillars of varying width and height in a ring, each with bedrock and a crystal on top
			for (int k = 0; k < 10; k++) {
				double angle = k / 10.0 * Math.PI * 2 + 0.31;
				int cx = (int) Math.round(Math.cos(angle) * RING_R);
				int cz = (int) Math.round(Math.sin(angle) * RING_R);
				int radius = 1 + (k * 7) % 2;
				int height = 10 + ((k * 5) % 7) * 2;
				int foot = surface.applyAsInt(cx, cz) - 2;
				int top = surface.applyAsInt(cx, cz) + height;
				for (int x = -radius; x <= radius; x++) {
					for (int z = -radius; z <= radius; z++) {
						if (Math.hypot(x, z) > radius + 0.5) {
							continue;
						}
						for (int y = foot; y <= top; y++) {
							blocks.put(key(cx + x, y, cz + z), OBSIDIAN);
						}
					}
				}
				blocks.put(key(cx, top + 1, cz), BEDROCK);
				crystals.add(new float[] {cx + 0.5f, top + 3, cz + 0.5f, k == 2 || k == 7 ? 1 : 0, k * 1.7f});
			}
			Quads q = new Quads();
			for (Map.Entry<Long, Integer> e : blocks.entrySet()) {
				int[] p = unkey(e.getKey());
				int cell = e.getValue();
				for (int f = 0; f < 6; f++) {
					if (blocks.containsKey(key(p[0] + STEP[f][0], p[1] + STEP[f][1], p[2] + STEP[f][2]))) {
						continue;
					}
					int turn = cell == END_STONE ? (int) Math.floor(lattice(p[0] * 3 + 17, p[2]) * 4) : 0;
					q.face(0, f, p[0], p[1], p[2], cell, cell == BEDROCK ? UNLIT : SOLID, turn);
				}
			}
			land = q.upload("Feint world backdrop island");
		}

		/** The end crystal's core (group 0) and glass (1) from the game's texture, and the iron-bar cage (2). */
		private void buildCrystalCubes() {
			Quads q = new Quads();
			// each face's corner in the crystal texture: top, front, right, left, back, bottom
			int[][] origin = {{8, 0}, {8, 8}, {16, 8}, {24, 8}, {0, 8}, {16, 0}};
			for (int part = 0; part < 2; part++) {
				int u0 = part == 0 ? 32 : 0;
				for (int f = 0; f < 6; f++) {
					int colour = colour(SHADE[f], 0, part == 0 ? CORE : GLASS);
					for (int k = 0; k < 4; k++) {
						int[] c = FACE[f][k];
						float px = CRYSTAL_X + u0 + origin[f][0] + inset(UV[k][0]) * 8;
						float py = ENTITY_Y + origin[f][1] + inset(UV[k][1]) * 8;
						q.vertex(part, c[0] - 0.5f, c[1] - 0.5f, c[2] - 0.5f, px / ATLAS_W, py / ATLAS_H, colour);
					}
				}
			}
			// the cage: each side of the 3-block cube is nine iron-bar squares
			for (int f = 0; f < 6; f++) {
				int colour = colour(SHADE[f], IRON_BARS, CUTOUT);
				int[][] c = FACE[f];
				for (int a = 0; a < 3; a++) {
					for (int b = 0; b < 3; b++) {
						for (int k = 0; k < 4; k++) {
							float s = (a + UV[k][0]) / 3f;
							float t = (b + UV[k][1]) / 3f;
							// bilinear across the face's corners (0 → 1 is u, 0 → 3 is v)
							float[] p = new float[3];
							for (int axis = 0; axis < 3; axis++) {
								float top = c[3][axis] + (c[2][axis] - c[3][axis]) * s;
								float bottom = c[0][axis] + (c[1][axis] - c[0][axis]) * s;
								p[axis] = top + (bottom - top) * t;
							}
							q.vertex(2, p[0] - 0.5f, p[1] - 0.5f, p[2] - 0.5f, UV[k][0], UV[k][1], colour);
						}
					}
				}
			}
			cubes = q.upload("Feint world backdrop crystals");
		}

		private static float inset(float edge) {
			return edge < 0.5f ? 0.01f : 0.99f;
		}

		// ---- the floating blocks ---------------------------------------------------------------------------------

		private float sign() {
			return random.nextFloat() < 0.5f ? -1 : 1;
		}

		private void spawn(Item it, boolean first) {
			Random r = random;
			it.homeX = it.side * (3.5f + r.nextFloat() * 6.5f);
			it.homeY = 2.5f + r.nextFloat() * 6;
			it.homeZ = first ? -2 - r.nextFloat() * 16 : -14 - r.nextFloat() * 6;
			it.size = 0.45f + r.nextFloat() * 0.7f;
			it.x = it.homeX;
			it.y = it.homeY;
			it.z = first ? it.homeZ : it.homeZ - 6;
			it.vx = 0;
			it.vy = 0;
			it.vz = first ? 0 : 1.5f;
			it.ay = r.nextFloat() * 6.3f;
			it.ax = 0.35f;
			it.spinY = (0.3f + r.nextFloat() * 0.5f) * sign();
			it.wy = it.spinY;
			it.stuck = 0;
			it.touching = false;
			it.lost = false;
			it.lostTime = 0;
			it.scale = first ? 1 : 0;
			it.phase = r.nextFloat() * 6.3f;
			it.wander[0] = 0.5f + r.nextFloat() * 1.6f;
			it.wander[1] = 0.3f + r.nextFloat() * 0.9f;
			it.wander[2] = 0.8f + r.nextFloat() * 2.2f;
			it.wanderRate[0] = 0.07f + r.nextFloat() * 0.12f;
			it.wanderRate[1] = 0.09f + r.nextFloat() * 0.14f;
			it.wanderRate[2] = 0.05f + r.nextFloat() * 0.1f;
			for (int k = 0; k < 3; k++) {
				it.wanderPhase[k] = r.nextFloat() * 6.3f;
			}
			it.sway = (0.08f + r.nextFloat() * 0.22f) * sign();
		}

		/** The top of the land under a square of half-width r round (x, z), the rows slid by offset as drawn. */
		private float groundUnder(float x, float z, float r, double offset) {
			float top = 0;
			for (Tree t : trees) {
				float tx = t.i() - W / 2f;
				float tz = (float) (mod(t.j() + offset, D) - D);
				if (tx - 2 < x + r && tx + 3 > x - r && tz - 2 < z + r && tz + 3 > z - r) {
					top = Math.max(top, t.top());
				}
			}
			for (int i = Math.max(0, (int) Math.floor(x - r + W / 2f)); i <= Math.min(W - 1, (int) Math.floor(x + r + W / 2f)); i++) {
				for (int j = 0; j < D; j++) {
					float zc = (float) (mod(j + offset, D) - D);
					if (zc + 1 > z - r && zc < z + r) {
						top = Math.max(top, heights[i][j] + 1);
					}
				}
			}
			return top;
		}

		void stepItems(float dt, float t) {
			double offset = travel % D;
			float landSpeed = dt > 0 ? (float) Math.min((travel - lastTravel) / dt, 14) : 0;
			lastTravel = travel;
			float step = Math.min(dt, 1 / 30f);
			if (step <= 0) {
				return;
			}
			// blocks never pass through each other: overlapping ones are pushed apart and spun by the knock
			for (int a = 0; a < items.size(); a++) {
				for (int c = a + 1; c < items.size(); c++) {
					Item p = items.get(a);
					Item q = items.get(c);
					float ra = p.size * p.scale * 0.87f;
					float rb = q.size * q.scale * 0.87f;
					float dx = q.x - p.x;
					float dy = q.y - p.y;
					float dz = q.z - p.z;
					float dist = Math.max(1e-3f, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
					float overlap = ra + rb - dist;
					if (overlap <= 0) {
						continue;
					}
					float nx = dx / dist;
					float ny = dy / dist;
					float nz = dz / dist;
					float ma = p.size * p.size * p.size;
					float mb = q.size * q.size * q.size;
					float share = mb / (ma + mb);
					p.x -= nx * overlap * share;
					p.y -= ny * overlap * share;
					p.z -= nz * overlap * share;
					q.x += nx * overlap * (1 - share);
					q.y += ny * overlap * (1 - share);
					q.z += nz * overlap * (1 - share);
					float closing = (p.vx - q.vx) * nx + (p.vy - q.vy) * ny + (p.vz - q.vz) * nz;
					if (closing > 0) {
						float push = closing * 1.4f;
						p.vx -= nx * push * share;
						p.vy -= ny * push * share;
						p.vz -= nz * push * share;
						q.vx += nx * push * (1 - share);
						q.vy += ny * push * (1 - share);
						q.vz += nz * push * (1 - share);
					}
					float kick = Math.min(3, overlap * 6 + closing);
					p.wy += Math.signum(p.wy) * kick;
					q.wy += Math.signum(q.wy) * kick;
				}
			}
			for (Item it : items) {
				float reach = it.size * 0.72f;
				float fx;
				float fy;
				float fz;
				if (!it.lost) {
					float bob = (float) Math.sin(t * 0.9 + it.phase) * 0.25f;
					float goX = it.homeX + (float) (Math.sin(t * it.wanderRate[0] + it.wanderPhase[0]) * it.wander[0]
							+ Math.sin(t * it.wanderRate[0] * 2.3 + it.wanderPhase[1]) * it.wander[0] * 0.3);
					float goY = it.homeY + bob + (float) Math.sin(t * it.wanderRate[1] + it.wanderPhase[1]) * it.wander[1];
					float goZ = it.homeZ + (float) Math.sin(t * it.wanderRate[2] + it.wanderPhase[2]) * it.wander[2];
					fx = (goX - it.x) * 1.4f - it.vx * 1.6f;
					fy = (goY - it.y) * 2.2f - it.vy * 1.8f;
					fz = (goZ - it.z) * 0.9f - it.vz * 1.4f;
				} else {
					it.lostTime += step;
					fx = Math.signum(it.x == 0 ? 1 : it.x) * 0.6f - it.vx * 0.5f;
					fy = 0.8f - it.vy * 0.8f;
					fz = (Math.max(landSpeed * 1.1f, 3.5f) - it.vz) * 2;
				}
				// the land: if its top reaches into the block, it shoves the block up and along with it
				float ground = groundUnder(it.x, it.z, it.size * 0.5f, offset);
				float dig = ground - (it.y - reach);
				if (dig > 0) {
					it.y += dig * Math.min(1, step * 12);
					it.vy = Math.max(it.vy, dig * 4 + landSpeed * 0.35f);
					it.vz += (landSpeed * 1.1f - it.vz) * Math.min(1, step * 5);
					it.vx += Math.signum(it.x == 0 ? 1 : it.x) * dig * 3 * step;
					it.wy += Math.signum(it.wy) * (dig * 8 + landSpeed * 0.6f) * step;
					if (!it.touching) {
						it.stuck += 0.35f;
					}
					it.touching = true;
					it.stuck += step;
					if (it.stuck > 1.4f) {
						it.lost = true;
					}
				} else {
					it.touching = false;
					it.stuck = Math.max(0, it.stuck - step * 0.1f);
				}
				it.vx += fx * step;
				it.vy += fy * step;
				it.vz += fz * step;
				it.x += it.vx * step;
				it.y += it.vy * step;
				it.z += it.vz * step;
				it.wy += (it.spinY - it.wy) * step * 0.5f;
				it.ay += it.wy * step;
				it.ax = 0.35f + (float) Math.sin(t * 0.4 + it.phase) * it.sway;
				it.scale = it.lost ? Math.max(0, it.scale - step * 0.45f * Math.min(1, it.lostTime))
						: it.scale + (1 - it.scale) * Math.min(1, step * 1.5f);
				if (it.z > 5 || it.y > 22 || Math.abs(it.x) > 24 || (it.lost && (it.z > 1 || it.scale < 0.04f))) {
					spawn(it, false);
				}
			}
		}
	}

	// ================================================================================================== dragon ====

	/**
	 * The game's ender dragon (EnderDragonModel and EnderDragonRenderer): the same boxes, pivots and resting angles, its
	 * texture mapped as ModelPart.Cube maps it, and its animation, circling the island above the pillar tops.
	 */
	private static final class Dragon {
		private static final String[] PARTS = {"head", "jaw", "spine", "body", "leftWing", "leftWingTip", "rightWing",
				"rightWingTip", "frontLeg", "frontLegTip", "frontFoot", "hindLeg", "hindLegTip", "hindFoot"};
		private static final float D2R = (float) (Math.PI / 180);

		static Mesh build() {
			Quads q = new Quads();
			box(q, 0, -6, -1, -24, 12, 5, 16, 176, 44, false);
			box(q, 0, -8, -8, -10, 16, 16, 16, 112, 30, false);
			box(q, 0, -5, -12, -4, 2, 4, 6, 0, 0, true);
			box(q, 0, -5, -3, -22, 2, 2, 4, 112, 0, true);
			box(q, 0, 3, -12, -4, 2, 4, 6, 0, 0, true);
			box(q, 0, 3, -3, -22, 2, 2, 4, 112, 0, true);
			box(q, 1, -6, 0, -16, 12, 4, 16, 176, 65, false);
			box(q, 2, -5, -5, -5, 10, 10, 10, 192, 104, false);
			box(q, 2, -1, -9, -3, 2, 4, 6, 48, 0, false);
			box(q, 3, -12, 1, -16, 24, 24, 64, 0, 0, false);
			box(q, 3, -1, -5, -10, 2, 6, 12, 220, 53, false);
			box(q, 3, -1, -5, 10, 2, 6, 12, 220, 53, false);
			box(q, 3, -1, -5, 30, 2, 6, 12, 220, 53, false);
			box(q, 4, 0, -4, -4, 56, 8, 8, 112, 88, true);
			box(q, 4, 0, 0, 2, 56, 0, 56, -56, 88, true);
			box(q, 5, 0, -2, -2, 56, 4, 4, 112, 136, true);
			box(q, 5, 0, 0, 2, 56, 0, 56, -56, 144, true);
			box(q, 6, -56, -4, -4, 56, 8, 8, 112, 88, false);
			box(q, 6, -56, 0, 2, 56, 0, 56, -56, 88, false);
			box(q, 7, -56, -2, -2, 56, 4, 4, 112, 136, false);
			box(q, 7, -56, 0, 2, 56, 0, 56, -56, 144, false);
			box(q, 8, -4, -4, -4, 8, 24, 8, 112, 104, false);
			box(q, 9, -3, -1, -3, 6, 24, 6, 226, 138, false);
			box(q, 10, -4, 0, -12, 8, 4, 16, 144, 104, false);
			box(q, 11, -8, -4, -8, 16, 32, 16, 0, 0, false);
			box(q, 12, -6, -2, 0, 12, 32, 12, 196, 0, false);
			box(q, 13, -9, 0, -20, 18, 6, 24, 112, 0, false);
			return q.upload("Feint world backdrop dragon");
		}

		/** One box at (x, y, z), size (w, h, d), its picture at (u, v): ModelPart.Cube's six faces and texture corners. */
		private static void box(Quads q, int part, float x, float y, float z, float w, float h, float d, float u, float v, boolean mirror) {
			float x0 = x;
			float x1 = x + w;
			if (mirror) {
				float s = x0;
				x0 = x1;
				x1 = s;
			}
			float y0 = y;
			float y1 = y + h;
			float z0 = z;
			float z1 = z + d;
			float[][] corner = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
			float u1 = u + d;
			float u2 = u + d + w;
			float u3 = u + d + w + d;
			float v1 = v + d;
			float v2 = v + d + h;
			Object[][] polys = {
					{new int[] {5, 4, 0, 1}, u1, v, u2, v1, 0.2f, w * d},
					{new int[] {2, 3, 7, 6}, u2, v1, u2 + w, v, 0.05f, w * d},
					{new int[] {0, 4, 7, 3}, u, v1, u1, v2, 0.1f, d * h},
					{new int[] {1, 0, 3, 2}, u1, v1, u2, v2, 0.12f, w * h},
					{new int[] {5, 1, 2, 6}, u2, v1, u3, v2, 0.085f, d * h},
					{new int[] {4, 5, 6, 7}, u3, v1, u3 + w, v2, 0.07f, w * h}};
			for (Object[] poly : polys) {
				if ((float) poly[6] == 0) {
					continue;
				}
				int[] idx = (int[]) poly[0];
				float a0 = (float) poly[1];
				float b0 = (float) poly[2];
				float a1 = (float) poly[3];
				float b1 = (float) poly[4];
				int colour = colour((float) poly[5], 0, DRAGON);
				float[][] uv = {{a1, b0}, {a0, b0}, {a0, b1}, {a1, b1}};
				float cu = (a0 + a1) / 2;
				float cv = (b0 + b1) / 2;
				for (int k = 0; k < 4; k++) {
					float[] c = corner[idx[k]];
					// a hair inside the face's picture, so nearest sampling never picks up its neighbour
					float tu = uv[k][0] + Math.signum(cu - uv[k][0]) * 0.02f;
					float tv = uv[k][1] + Math.signum(cv - uv[k][1]) * 0.02f;
					q.vertex(part, c[0] / 16, c[1] / 16, c[2] / 16, tu / ATLAS_W, (ENTITY_Y + tv) / ATLAS_H, colour);
				}
			}
		}

		// its flight: a steady loop round the island above the pillar tops, swinging wider and closer and rising and falling
		private static float[] path(double t) {
			double a = t * 0.15 + Math.sin(t * 0.11) * 0.25;
			double r = RING_R + 1 + Math.sin(t * 0.23 + 1) * 2.5;
			return new float[] {(float) (Math.cos(a) * r),
					(float) (31.5 + Math.sin(a) * 1.5 + Math.sin(t * 0.29) + Math.sin(t * 0.17 + 2) * 0.5),
					(float) (Math.sin(a) * r + 4)};
		}

		private static float wrapDeg(float d) {
			return (float) (mod(d + 180, 360) - 180);
		}

		/** Where it was {@code ticks} game ticks ago: its turn (yRot, degrees) and height (game blocks). */
		private static float[] sample(double time, int ticks) {
			double t = time - ticks * 0.05;
			float[] p = path(t);
			float[] q = path(t + 0.05);
			return new float[] {(float) (-Math.atan2(-(q[0] - p[0]), -(q[2] - p[2])) / D2R), p[1] / DRAGON_SCALE};
		}

		/** A part's place on its parent: moved by (x, y, z) pixels, then turned z, y, x, as ModelPart does it. */
		private static Matrix4f pose(Matrix4f m, float x, float y, float z, float rx, float ry, float rz) {
			return new Matrix4f(m).translate(x / 16, y / 16, z / 16).rotateZ(rz).rotateY(ry).rotateX(rx);
		}

		static void draw(Drawer draw, Mesh mesh, double time, float fogNear) {
			java.util.function.BiConsumer<Integer, Matrix4f> part = (index, m) -> draw.range(mesh, index, 1, fogNear, null, m);
			float[] pos = path(time);
			float climb = sample(time, 5)[1] - sample(time, 10)[1];
			// EnderDragonRenderer: turned to where it was heading 7 ticks ago, pitched by its climb, flipped
			Matrix4f m = new Matrix4f().translate(pos[0], pos[1], pos[2]).scale(DRAGON_SCALE).rotateY(-sample(time, 7)[0] * D2R)
					.rotateX(climb * 10 * D2R).translate(0, 0, 1).scale(-1, -1, 1).translate(0, -1.501f, 0);
			// EnderDragonModel.setupAnim: about one wing beat a second
			float flap = (float) (time * 0.95 * Math.PI * 2);
			float bounce = (float) Math.sin(flap - 1) + 1;
			bounce = (bounce * bounce + bounce * 2) * 0.05f;
			Matrix4f root = pose(m, 0, (bounce - 2) * 16, -48, bounce * 2 * D2R, 0, 0);
			float[] start = sample(time, 6);
			float[] h5 = sample(time, 5);
			float turn = wrapDeg(h5[0] - sample(time, 10)[0]);
			float rot = wrapDeg(h5[0] + turn / 2);
			float xx = 0;
			float yy = 20;
			float zz = -12;
			for (int i = 0; i < 5; i++) {
				float[] point = sample(time, 5 - i);
				float ry = wrapDeg(point[0] - start[0]) * D2R * 1.5f;
				float rx = (float) Math.cos(i * 0.45f + flap) * 0.15f + (point[1] - start[1]) * D2R * 1.5f * 5;
				float rz = -wrapDeg(point[0] - rot) * D2R * 1.5f;
				part.accept(2, pose(root, xx, yy, zz, rx, ry, rz));
				xx -= (float) (Math.sin(ry) * Math.cos(rx) * 10);
				yy += (float) (Math.sin(rx) * 10);
				zz -= (float) (Math.cos(ry) * Math.cos(rx) * 10);
			}
			float[] now = sample(time, 0);
			Matrix4f head = pose(root, xx, yy, zz, 0, wrapDeg(now[0] - start[0]) * D2R, -wrapDeg(now[0] - rot) * D2R);
			part.accept(0, head);
			part.accept(1, pose(head, 0, 4, -8, ((float) Math.sin(flap) + 1) * 0.2f, 0, 0));
			Matrix4f body = pose(root, 0, 3, 8, 0, 0, -turn * 1.5f * D2R);
			part.accept(3, body);
			float wingX = 0.125f - (float) Math.cos(flap) * 0.2f;
			float wingZ = -((float) Math.sin(flap) + 0.125f) * 0.8f;
			float tipZ = ((float) Math.sin(flap + 2) + 0.5f) * 0.75f;
			Matrix4f left = pose(body, 12, 2, -6, wingX, -0.25f, wingZ);
			part.accept(4, left);
			part.accept(5, pose(left, 56, 0, 0, 0, 0, tipZ));
			Matrix4f right = pose(body, -12, 2, -6, wingX, 0.25f, -wingZ);
			part.accept(6, right);
			part.accept(7, pose(right, -56, 0, 0, 0, 0, -tipZ));
			float lift = bounce * 0.1f;
			for (int side : new int[] {1, -1}) {
				Matrix4f front = pose(body, side * 12, 17, -6, 1.3f + lift, 0, 0);
				part.accept(8, front);
				Matrix4f frontTip = pose(front, 0, 20, -1, -0.5f - lift, 0, 0);
				part.accept(9, frontTip);
				part.accept(10, pose(frontTip, 0, 23, 0, 0.75f + lift, 0, 0));
				Matrix4f hind = pose(body, side * 16, 13, 34, 1 + lift, 0, 0);
				part.accept(11, hind);
				Matrix4f hindTip = pose(hind, 0, 32, -4, 0.5f + lift, 0, 0);
				part.accept(12, hindTip);
				part.accept(13, pose(hindTip, 0, 31, 4, 0.75f + lift, 0, 0));
			}
			// the tail, segment by segment, trailing after the way it has flown
			xx = 0;
			yy = 10;
			zz = 60;
			float[] tailStart = sample(time, 11);
			float tailX = 0;
			for (int i = 0; i < 12; i++) {
				float[] point = sample(time, 12 + i);
				tailX += (float) Math.sin(i * 0.45f + flap) * 0.05f;
				float ry = (wrapDeg(point[0] - tailStart[0]) * 1.5f + 180) * D2R;
				float rx = tailX + (point[1] - tailStart[1]) * D2R * 1.5f * 5;
				float rz = wrapDeg(point[0] - rot) * D2R * 1.5f;
				part.accept(2, pose(root, xx, yy, zz, rx, ry, rz));
				yy += (float) (Math.sin(rx) * 10);
				zz -= (float) (Math.cos(ry) * Math.cos(rx) * 10);
				xx -= (float) (Math.sin(ry) * Math.cos(rx) * 10);
			}
		}
	}
}
