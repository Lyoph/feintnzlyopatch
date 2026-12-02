package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Streamproof draws its clean GUI by pointing the game renderer's main target at the clean frame for a moment. */
@Mixin(GameRenderer.class)
public interface GameRendererTargetAccessor {
	@Mutable
	@Accessor("mainRenderTarget")
	void feintcore$setMainTarget(RenderTarget target);

	@Accessor("featureRenderDispatcher")
	FeatureRenderDispatcher feintcore$features();
}