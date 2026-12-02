package dev.feintclient.client.mixin;

import dev.feintclient.client.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
@Mixin(net.minecraft.client.gui.components.PlayerTabOverlay.class)
abstract class FeintDisplayAliasMixin {
    @Inject(method="getNameForDisplay",at=@At("RETURN"),cancellable=true)
    private void feint$name(PlayerInfo info,CallbackInfoReturnable<Component> result) {
        var mc=net.minecraft.client.Minecraft.getInstance();
        if (mc.player!=null && mc.player.getUUID().equals(info.getProfile().id())) {
            String alias=Appearance.alias();
            if (!alias.isBlank()) result.setReturnValue(Component.literal(alias).withStyle(result.getReturnValue().getStyle()));
        }
    }
}
