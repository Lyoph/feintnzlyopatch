package dev.feintclient.client.mixin;

import dev.feintclient.client.ClientSettings;
import dev.feintclient.client.LocalTestSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
abstract class LocalTestPlayerSkinMixin {
    @Unique private static final ClientAsset.Texture FEINT_CAPE =
        new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath("feintclient", "cosmetics/sigil_cape"));

    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void feint$applyLocalSkin(CallbackInfoReturnable<PlayerSkin> callback) {
        var client = Minecraft.getInstance();
        if (client.player != (Object) this || !client.hasSingleplayerServer()) return;
        PlayerSkin skin = LocalTestSkin.get(client);
        if (skin != null) callback.setReturnValue(feint$applyCape(skin));
    }

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void feint$applyLocalCape(CallbackInfoReturnable<PlayerSkin> callback) {
        if (Minecraft.getInstance().player == (Object) this) {
            callback.setReturnValue(dev.feintclient.client.Appearance.resolve(feint$applyCape(callback.getReturnValue())));
        }
    }

    @Unique
    private static PlayerSkin feint$applyCape(PlayerSkin skin) {
        if (skin.cape() == FEINT_CAPE || !ClientSettings.enabled("capes")) return skin;
        return new PlayerSkin(skin.body(), FEINT_CAPE, skin.elytra(), skin.model(), skin.secure());
    }
}
