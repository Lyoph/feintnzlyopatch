package dev.feintclient.client;

import java.io.IOException;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.slf4j.LoggerFactory;

public final class FeintTransitions {
    public static final int SPLASH_BACKGROUND = FeintUi.BLACK;
    private static final Identifier SPLASH_MARK = Identifier.fromNamespaceAndPath("feintclient", "startup-sigil");
    private static boolean splashReady;

    private FeintTransitions() {}

    static boolean includes(Screen screen) {
        return screen instanceof GenericMessageScreen || screen instanceof LevelLoadingScreen
            || screen instanceof ProgressScreen || screen instanceof ConnectScreen;
    }

    public static boolean isSavingScreen(Screen screen) {
        return screen instanceof GenericMessageScreen
            && screen.getTitle().getContents() instanceof TranslatableContents title
            && title.getKey().equals("menu.savingLevel");
    }

    static void backdrop(Screen screen, GuiGraphics graphics) {
        FeintUi.backdrop(graphics, screen.width, screen.height);
        int center = screen.height / 2;
        if (isSavingScreen(screen)) {
            mark(graphics, screen.width, Math.max(5, center - 68), 50);
            FeintUi.centered(graphics, Minecraft.getInstance().font, screen.getTitle().getString(),
                screen.width / 2, center - 3, screen.width - 24, FeintUi.TEXT);
            pulse(graphics, screen.width, center + 18);
        } else if (screen instanceof LevelLoadingScreen) {
            mark(graphics, screen.width, Math.max(4, center - 102), 42);
        } else if (screen instanceof ConnectScreen) {
            mark(graphics, screen.width, Math.max(4, center - 98), 42);
            pulse(graphics, screen.width, center - 29);
        } else if (screen instanceof ProgressScreen) {
            mark(graphics, screen.width, 13, 45);
        } else {
            mark(graphics, screen.width, Math.max(5, center - 68), 50);
            pulse(graphics, screen.width, center + 21);
        }
    }

    private static void mark(GuiGraphics graphics, int width, int y, int size) {
        FeintUi.emblem(graphics, (width - size) / 2, y, size);
    }

    static void pulse(GuiGraphics graphics, int screenWidth, int y) {
        int width = Math.min(100, screenWidth - 24);
        int x = (screenWidth - width) / 2;
        FeintUi.round(graphics, x, y, width, 3, 1, FeintUi.OUTLINE);
        int travel = width - 20;
        double position = (1 - Math.cos((Util.getMillis() % 1400) * (2 * Math.PI / 1400))) / 2;
        int start = x + (int) (travel * position);
        FeintUi.round(graphics, start, y, 20, 3, 1, FeintUi.ACCENT);
    }

    public static void registerSplash(TextureManager textures) {
        // The splash shows before resource packs load, so the mark is read straight from the jar.
        // 512px vector render + linear filtering keeps it smooth at any GUI scale.
        try (var stream = FeintTransitions.class.getResourceAsStream("/assets/feintclient/textures/gui/mark_512.png")) {
            if (stream == null) return;
            NativeImage image = NativeImage.read(stream);
            textures.register(SPLASH_MARK, new DynamicTexture(() -> "Feint startup sigil", image) {
                {
                    sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                }
            });
            splashReady = true;
        } catch (IOException error) {
            LoggerFactory.getLogger(FeintTransitions.class).warn("Could not load the Feint startup sigil", error);
        }
    }

    public static void splashMark(GuiGraphics graphics, int opacity, long elapsedMillis) {
        if (!splashReady || opacity == 0) return;
        int size = Math.min(96, graphics.guiHeight() / 2);
        int x = (graphics.guiWidth() - size) / 2;
        int y = (graphics.guiHeight() - size) / 2 - 8;
        double phase = Math.clamp(elapsedMillis / 520.0, 0, 1);
        int reveal = Math.max(1, (int) Math.ceil(size * (1 - (1 - phase) * (1 - phase))));
        int middle = graphics.guiWidth() / 2;
        graphics.enableScissor(middle - (reveal + 1) / 2, y, middle + (reveal + 1) / 2, y + size);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SPLASH_MARK, x, y, 0, 0,
            size, size, size, size, size, size, (opacity << 24) | 0xFFFFFF);
        graphics.disableScissor();
    }

    public static void splashProgress(GuiGraphics graphics, float progress, float opacity) {
        int size = Math.min(96, graphics.guiHeight() / 2);
        int width = Math.min(118, graphics.guiWidth() - 24);
        int x = (graphics.guiWidth() - width) / 2;
        int y = (graphics.guiHeight() + size) / 2 + 5;
        progressBar(graphics, x, y, width, 3, progress, opacity);
    }

    public static void progressBar(GuiGraphics graphics, int x, int y, int width, int height,
                                   float progress, float opacity) {
        int alpha = (int) (255 * Math.clamp(opacity, 0, 1)) << 24;
        if (alpha == 0) return;
        FeintUi.round(graphics, x, y, width, height, 1, alpha | FeintUi.outlineRgb());
        int fill = Math.round(width * Math.clamp(progress, 0, 1));
        if (fill > 0) FeintUi.round(graphics, x, y, fill, height, 1, alpha | FeintUi.accentRgb());
    }
}
