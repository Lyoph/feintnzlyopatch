package dev.feintclient.client;

import java.io.IOException;
import java.nio.file.Files;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.slf4j.LoggerFactory;

public final class LocalTestSkin {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("feintclient", "local-test-skin");
    private static boolean checked;
    private static PlayerSkin skin;

    private LocalTestSkin() {}

    public static PlayerSkin get(Minecraft client) {
        if (!checked) {
            checked = true;
            load(client);
        }
        return skin;
    }

    private static void load(Minecraft client) {
        var game = client.gameDirectory.toPath();
        var file = game.resolve("config").resolve("feint-local-skin.png");
        if (!Files.isRegularFile(game.resolve("local-uuid")) || !Files.isRegularFile(file)) return;

        try {
            if (Files.size(file) > 128 * 1024) throw new IOException("Expected a 64 × 64 skin PNG");
            try (var input = Files.newInputStream(file)) {
                NativeImage image = NativeImage.read(input);
                if (image.getWidth() != 64 || image.getHeight() != 64) {
                    image.close();
                    throw new IOException("Expected a 64 × 64 skin PNG");
                }

                PlayerModelType model = transparentStrip(image, 54, 20) && transparentStrip(image, 46, 52)
                    ? PlayerModelType.SLIM : PlayerModelType.WIDE;
                DynamicTexture texture = new DynamicTexture(() -> "Feint local test skin", image);
                client.getTextureManager().register(TEXTURE, texture);
                skin = new PlayerSkin(new ClientAsset.ResourceTexture(TEXTURE, TEXTURE), null, null, model, false);
            }
        } catch (IOException | RuntimeException error) {
            LoggerFactory.getLogger(LocalTestSkin.class).warn("Could not load the local Feint skin", error);
        }
    }

    private static boolean transparentStrip(NativeImage image, int x, int y) {
        for (int offset = 0; offset < 12; offset++) {
            if ((image.getPixel(x, y + offset) >>> 24) != 0
                    || (image.getPixel(x + 1, y + offset) >>> 24) != 0) return false;
        }
        return true;
    }
}
