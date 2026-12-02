package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.RealisticWater;
import dev.feintclient.core.client.modules.render.WavingFoliage;
import dev.feintclient.core.client.modules.render.WetGround;

/** Reuses vanilla chunk draw groups with Feint's terrain pipelines (Wet Ground, Waving Foliage, Realistic Water). */
@Mixin(ChunkSectionsToRender.class)
public abstract class ChunkSectionsMaterialMixin {
	/** Picks Feint's pipeline for {@code original}, or returns it. Wet Ground uses the foliage vertex shader, so it goes first. */
	private static RenderPipeline feint$select(ChunkSectionLayerGroup group, RenderPipeline original) {
		RenderPipeline selected = WetGround.pipeline(group, original);
		if (selected == original) {
			selected = WavingFoliage.pipeline(group, original);
		}
		if (selected == original) {
			selected = RealisticWater.pipeline(group, original);
		}
		return selected;
	}

	private static void feint$bind(RenderPass pass, RenderPipeline selected) {
		if (!WetGround.bind(pass, selected) && !RealisticWater.bind(pass, selected)) {
			WavingFoliage.bind(pass, selected);
		}
	}

	@Inject(method = "renderGroup", at = @At("HEAD"))
	private void feint$prepareMaterial(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo ci) {
		WetGround.prepare(group);
		WavingFoliage.prepare(group);
		RealisticWater.prepare(group);
	}

	@Redirect(method = "renderGroup", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
	private void feint$materialPipeline(RenderPass pass, RenderPipeline original,
			ChunkSectionLayerGroup group, GpuSampler sampler) {
		RenderPipeline selected = feint$select(group, original);
		pass.setPipeline(selected);
		feint$bind(pass, selected);
	}
}
