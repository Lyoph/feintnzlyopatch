package dev.feintclient.client.mixin;

import dev.feintclient.client.ClientSettings;
import net.minecraft.client.gui.Gui;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Gui.class)
abstract class FeintCrosshairMixin {
    @Unique private static final Identifier FEINT_CROSSHAIR =
        Identifier.fromNamespaceAndPath("feintclient", "hud/feint_crosshair");

    @ModifyArg(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"), index = 1)
    private Identifier feint$useCrosshair(Identifier original) {
        return ClientSettings.enabled("custom_crosshair") ? FEINT_CROSSHAIR : original;
    }
}
