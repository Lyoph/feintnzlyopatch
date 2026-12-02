package dev.feintclient.client.mixin;

import java.util.function.IntSupplier;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.feintclient.client.FeintTransitions;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingOverlay.class)
abstract class FeintLoadingOverlayMixin {
    @Shadow private float currentProgress;
    @Unique private long feint$firstFrame = -1;

    @Inject(method = "registerTextures", at = @At("TAIL"))
    private static void feint$registerMark(TextureManager textures, CallbackInfo callback) {
        FeintTransitions.registerSplash(textures);
        dev.feintclient.client.FeintSplash.registerTextures(textures);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
    private int feint$blackBackground(IntSupplier original) {
        return FeintTransitions.SPLASH_BACKGROUND;
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V"))
    private void feint$drawSigil(GuiGraphics graphics, RenderPipeline pipeline, Identifier texture,
                                 int x, int y, float u, float v, int width, int height,
                                 int sourceWidth, int sourceHeight, int textureWidth, int textureHeight, int color) {
        long now = Util.getMillis();
        if (feint$firstFrame < 0) feint$firstFrame = now;
        dev.feintclient.client.FeintSplash.drawMark(graphics, color >>> 24, now - feint$firstFrame);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V"))
    private void feint$skipSecondLogoHalf(GuiGraphics graphics, RenderPipeline pipeline, Identifier texture,
                                          int x, int y, float u, float v, int width, int height,
                                          int sourceWidth, int sourceHeight, int textureWidth, int textureHeight, int color) {
    }

    @Inject(method = "drawProgressBar", at = @At("HEAD"), cancellable = true)
    private void feint$drawReloadProgress(GuiGraphics graphics, int minX, int minY, int maxX, int maxY,
                                          float opacity, CallbackInfo callback) {
        dev.feintclient.client.FeintSplash.drawProgress(graphics, currentProgress, opacity);
        callback.cancel();
    }
}
