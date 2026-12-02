package dev.feintclient.client.mixin;

import dev.feintclient.client.FeintTransitions;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GenericMessageScreen.class)
abstract class FeintSavingScreenMixin {
    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void feint$skipVanillaSavingBox(CallbackInfo callback) {
        var screen = (GenericMessageScreen) (Object) this;
        if (FeintTransitions.isSavingScreen(screen)) callback.cancel();
    }
}
