package dev.feintclient.core.client.render;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import dev.feintclient.core.client.modules.render.RealisticWater;
import dev.feintclient.core.client.modules.render.WavingFoliage;
import dev.feintclient.core.client.modules.render.WetGround;

/** 26.3: the chunk group being drawn and Feint's terrain pipeline for it (see ChunkSectionsMaterialMixin). */
public final class TerrainMaterials {
	/** The group being drawn (render thread only). */
	public static ChunkSectionLayerGroup group;

	private TerrainMaterials() {
	}

	/** Picks Feint's pipeline for {@code original}, or returns it. Wet Ground uses the foliage vertex shader, so it goes first. */
	public static RenderPipeline select(RenderPipeline original) {
		if (group == null || !supported(original)) {
			return original;
		}
		RenderPipeline selected = WetGround.pipeline(group, original);
		if (selected == original) {
			selected = WavingFoliage.pipeline(group, original);
		}
		if (selected == original) {
			selected = RealisticWater.pipeline(group, original);
		}
		// Until the first preparation has run (it waits for the main pass to close), keep vanilla's pipeline.
		if (selected != original && WavingFoliage.windBuffer() == null && group == ChunkSectionLayerGroup.OPAQUE) {
			return original;
		}
		return selected;
	}

	/**
	 * Feint's terrain shaders handle the plain terrain passes only: 26.3's multidraw and order-independent transparency
	 * passes keep vanilla's shaders.
	 */
	private static boolean supported(RenderPipeline pipeline) {
		var defines = pipeline.getShaderDefines();
		for (String flag : defines.flags()) {
			if (flag.startsWith("MULTIDRAW") || flag.startsWith("OIT")) {
				return false;
			}
		}
		for (String key : defines.values().keySet()) {
			if (key.startsWith("MULTIDRAW") || key.startsWith("OIT")) {
				return false;
			}
		}
		return true;
	}

	public static void bind(RenderPass pass, RenderPipeline selected) {
		if (!WetGround.bind(pass, selected) && !RealisticWater.bind(pass, selected)) {
			WavingFoliage.bind(pass, selected);
		}
	}
}