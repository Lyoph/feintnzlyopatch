package dev.feintclient.client.mixin;

import dev.feintclient.client.FeintTransitions;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
abstract class FeintLevelLoadingMixin {
    @Inject(method = "drawProgressBar", at = @At("HEAD"), cancellable = true)
    private void feint$drawLevelProgress(GuiGraphics graphics, int x, int y, int width, int height,
                                         float progress, CallbackInfo callback) {
        FeintTransitions.progressBar(graphics, x, y, width, height, progress, 1);
        callback.cancel();
    }

    @ModifyArg(method = "renderChunks", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"), index = 4)
    private static int feint$silverChunkMap(int color) {
        int red = color >> 16 & 255;
        int green = color >> 8 & 255;
        int blue = color & 255;
        int grey = (red * 21 + green * 72 + blue * 7) / 100;
        return 0xFF000000 | grey * 0x010101;
    }
}
