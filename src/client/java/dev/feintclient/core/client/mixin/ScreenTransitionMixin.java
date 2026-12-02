package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.client.HudModule;
import dev.feintclient.core.client.modules.client.MenuModule;
import dev.feintclient.core.client.render.ScreenTransition;

@Mixin(Screen.class)
public abstract class ScreenTransitionMixin {
	@Unique
	private float feint$progress = 1;

	@Inject(method = "renderWithTooltipAndSubtitles", at = @At("HEAD"))
	private void feint$begin(GuiGraphics g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		Screen screen = (Screen) (Object) this;
		boolean menu = net.minecraft.client.Minecraft.getInstance().level == null;
		feint$progress = menu && MenuModule.transitions() ? ScreenTransition.progress(screen, MenuModule.transitionMillis()) : 1;
		if (feint$progress >= 1) {
			return;
		}
		float cx = g.guiWidth() / 2f;
		float cy = g.guiHeight() / 2f;
		float scale = 0.975f + 0.025f * feint$progress;
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(cx, cy);
		pose.scale(scale, scale);
		pose.translate(-cx, -cy);
		pose.translate(0, (1 - feint$progress) * 12);
	}

	@Inject(method = "renderWithTooltipAndSubtitles", at = @At("RETURN"))
	private void feint$end(GuiGraphics g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (feint$progress >= 1) {
			return;
		}
		g.pose().popMatrix();
		int wash = Math.round((1 - feint$progress) * 46) << 24 | HudModule.GOLD & 0xFFFFFF;
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), wash);
	}
}
