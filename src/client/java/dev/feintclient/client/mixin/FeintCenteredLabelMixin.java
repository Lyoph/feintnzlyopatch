package dev.feintclient.client.mixin;

import dev.feintclient.client.FeintNavigationTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GuiGraphics.class)
abstract class FeintCenteredLabelMixin {
    @ModifyVariable(
        method = "drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V",
        at = @At("HEAD"), argsOnly = true)
    private Component feint$centeredTypeface(Component label) {
        return FeintNavigationTheme.label(label);
    }
}
