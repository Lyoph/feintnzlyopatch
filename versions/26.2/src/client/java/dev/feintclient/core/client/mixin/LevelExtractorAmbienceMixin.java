package dev.feintclient.core.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.Ambience;

@Mixin(net.minecraft.client.renderer.extract.LevelExtractor.class)
public abstract class LevelExtractorAmbienceMixin {
	@Shadow
	@Final
	private LevelRenderState levelRenderState;

	// 26.x extracts the whole level state in LevelExtractor.extract: once it is done, the sky, weather and cloud colour
	// are all in the state and can be changed there.
	@Inject(method = "extract", at = @At("TAIL"))
	private void feint$ambience(CallbackInfo ci) {
		Ambience ambience = Ambience.active();
		if (ambience == null) {
			return;
		}
		feint$skyAndWeather(ambience);
		int colour = levelRenderState.cloudColor;
		if (ambience.clouds().equals("Hidden")) {
			levelRenderState.cloudColor = 0;
		} else if (ambience.clouds().equals("Custom") && colour >>> 24 != 0) {
			levelRenderState.cloudColor = ambience.cloudColor(colour);
		}
	}
	private void feint$skyAndWeather(Ambience ambience) {
		if (levelRenderState.skyRenderState.skybox == DimensionType.Skybox.OVERWORLD) {
			if (ambience.customSky()) {
				levelRenderState.skyRenderState.skyColor = ambience.skyColor();
			}
			levelRenderState.skyRenderState.starBrightness = Math.min(1,
					levelRenderState.skyRenderState.starBrightness * ambience.starMultiplier());
		}
		if (ambience.hideWeather()) {
			levelRenderState.weatherRenderState.rainColumns.clear();
			levelRenderState.weatherRenderState.snowColumns.clear();
			levelRenderState.weatherRenderState.intensity = 0;
		}
	}
}
