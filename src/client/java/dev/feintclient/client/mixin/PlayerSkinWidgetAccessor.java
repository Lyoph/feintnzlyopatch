package dev.feintclient.client.mixin;

import net.minecraft.client.gui.components.PlayerSkinWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerSkinWidget.class)
public interface PlayerSkinWidgetAccessor {
    @Accessor("rotationY")
    void feint$setRotationY(float rotationY);

    @Accessor("rotationY")
    float feint$getRotationY();
}
