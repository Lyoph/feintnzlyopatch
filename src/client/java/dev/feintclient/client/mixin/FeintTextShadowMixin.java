package dev.feintclient.client.mixin;

import dev.feintclient.client.FeintNavigationTheme;
import net.minecraft.client.gui.render.state.GuiTextRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feint screens use flat type. Vanilla's drop shadow is offset by a whole GUI pixel, which at
 * GUI scale 2+ reads as a doubled, blurry outline next to the smooth Inter glyphs.
 */
@Mixin(GuiTextRenderState.class)
abstract class FeintTextShadowMixin {
    @Shadow @Final @Mutable public boolean dropShadow;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void feint$flatText(CallbackInfo callback) {
        if (dropShadow && FeintNavigationTheme.tooltips()) dropShadow = false;
    }
}
