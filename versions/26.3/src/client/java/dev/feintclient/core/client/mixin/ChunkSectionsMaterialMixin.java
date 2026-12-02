package dev.feintclient.core.client.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.RealisticWater;
import dev.feintclient.core.client.modules.render.WavingFoliage;
import dev.feintclient.core.client.modules.render.WetGround;

/** Reuses vanilla chunk draw groups with Feint's terrain pipelines (Wet Ground, Waving Foliage, Realistic Water). */
// 26.3: renderGroup prepares the materials and notes the group; its two draw strategies (ChunkSectionsMaterialDrawMixin)
// compile and set each layer's pipeline, which is where Feint's is swapped in.
@Mixin(ChunkSectionsToRender.class)
public abstract class ChunkSectionsMaterialMixin {
	@Inject(method = "renderGroup", at = @At("HEAD"))
	private void feint$prepareMaterial(ChunkSectionLayerGroup group, RenderPass pass, GpuSampler sampler,
			com.mojang.renderpearl.api.textures.GpuTextureView atlas, boolean wireframe, CallbackInfo ci) {
		// 26.3 draws terrain inside the level's main render pass, where no other GPU work may run: the materials'
		// uploads and scene copies wait until the pass closes and are used from the next frame on.
		dev.feintclient.core.client.compat.Gpu.outsidePass(() -> {
			WetGround.prepare(group);
			WavingFoliage.prepare(group);
			RealisticWater.prepare(group);
		});
		dev.feintclient.core.client.render.TerrainMaterials.group = group;
	}
}