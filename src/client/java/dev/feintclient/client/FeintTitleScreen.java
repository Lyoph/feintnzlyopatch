package dev.feintclient.client;

import java.util.function.Supplier;

import dev.feintclient.client.mixin.PlayerSkinWidgetAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Feint title screen: the mark and wordmark over a short centred menu, the player on the right.
 */
public final class FeintTitleScreen extends Screen {
    private static final double REVEAL_SECONDS = 0.9;
    private final long openedAt = System.nanoTime();
    private long previewStartedAt;
    private Supplier<PlayerSkin> skin;
    private PlayerSkinWidget preview;
    private int centerX;
    private int headerY;
    private int markSize;
    private int wordmarkWidth;
    private int previewX;
    private int previewY;
    private int previewWidth;
    private int previewHeight;

    public FeintTitleScreen() {
        super(Component.literal("Feint Client"));
    }

    @Override
    protected void init() {
        if (skin == null) {
            PlayerSkin local = LocalTestSkin.get(minecraft);
            var lookup = minecraft.getSkinManager().createLookup(minecraft.getGameProfile(), true);
            skin = () -> Appearance.resolve(local != null ? local : lookup.get());
        }

        centerX = width / 2;
        markSize = Math.clamp(height / 7, 22, 40);
        wordmarkWidth = Math.clamp(width / 7, 76, 112);
        int wordmarkHeight = Math.max(1, wordmarkWidth * 36 / 421);
        int step = Math.clamp((height - 120) / 6, 14, 18);
        int headerHeight = markSize + 10 + wordmarkHeight + 22;
        headerY = Math.max(8, (height - 14 - headerHeight - step * 5) / 2);

        int entryW = 140;
        int x = centerX - entryW / 2;
        int y = headerY + headerHeight;
        addEntry(x, y, entryW, step, true, "Singleplayer", () -> minecraft.setScreen(new SelectWorldScreen(this)));
        var multiplayer = addEntry(x, y += step, entryW, step, true, "Multiplayer",
            () -> minecraft.setScreen(new JoinMultiplayerScreen(this)));
        multiplayer.active = minecraft.allowsMultiplayer();
        addEntry(x, y += step, entryW, step, false, "Modules", () -> minecraft.setScreen(new FeintModulesScreen(this)));
        addEntry(x, y += step, entryW, step, false, "Options",
            () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)));
        addEntry(x, y + step, entryW, step, false, "Quit", () -> minecraft.setScreen(new FeintExitScreen()));

        previewX = width * 78 / 100;
        previewWidth = Math.clamp(width / 4, 54, 130);
        previewHeight = Math.clamp(height / 2, 42, 150);
        if (FeintAuraRenderer.visible()) {
            int available = Math.min(width - previewX - 5, previewX - centerX - 36);
            previewHeight = Math.min(previewHeight, Math.max(30, (int)(available / AuraSettings.scale())));
        }
        previewY = (height - previewHeight) / 2 + 4;
        preview = new PlayerSkinWidget(previewWidth, previewHeight, minecraft.getEntityModels(), skin);
        ((PlayerSkinWidgetAccessor) preview).feint$setRotationY(24);
        preview.setX(previewX - previewWidth / 2);
        preview.setY(previewY);
        addWidget(preview);
    }

    private FeintMenuEntry addEntry(int x, int y, int w, int step, boolean primary, String label, Runnable action) {
        return addRenderableWidget(new FeintMenuEntry(x, y, w, step - 1, primary, Component.literal(label),
            button -> action.run()));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        FeintUi.veils(graphics, width, height, (System.nanoTime() - openedAt) / 1_000_000_000.0);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        FeintUi.emblem(graphics, centerX - markSize / 2, headerY, markSize);
        FeintUi.wordmark(graphics, centerX - wordmarkWidth / 2, headerY + markSize + 10, wordmarkWidth, 235);
        renderPlayer(graphics, mouseX, mouseY, delta);

        int footY = height - 14;
        FeintUi.label(graphics, font, FeintClient.versionLabel(), 10, footY, width / 2, FeintUi.FAINT);
        String hint = "Right Shift for modules";
        int hintW = FeintUi.width(font, hint);
        FeintUi.label(graphics, font, hint, width - 10 - hintW, footY, hintW, FeintUi.FAINT);
        super.render(graphics, mouseX, mouseY, delta);
    }

    private void renderPlayer(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (previewStartedAt == 0 && minecraft.getOverlay() == null) previewStartedAt = System.nanoTime();
        double time = previewStartedAt == 0 ? 0 : (System.nanoTime() - previewStartedAt) / 1_000_000_000.0;
        double progress = ClientSettings.enabled("gui_animation") ? Math.clamp(time / REVEAL_SECONDS, 0, 1) : 1;
        double eased = progress * progress * (3 - 2 * progress);

        // soft floor shadow
        int shadowW = previewWidth * 2 / 3;
        int floorY = previewY + previewHeight - 4;
        FeintUi.round(graphics, previewX - shadowW / 2, floorY - 3, shadowW, 7, 3, ((int) (70 * eased) << 24));
        FeintUi.round(graphics, previewX - shadowW / 3, floorY - 2, shadowW * 2 / 3, 4, 2, ((int) (70 * eased) << 24));

        boolean auraVisible = FeintAuraRenderer.visible();
        boolean masked = ClientSettings.enabled("streamer_mode") || ClientSettings.enabled("mask_identity");
        String alias=Appearance.alias();
        String name = masked ? "Hidden" : alias.isBlank() ? minecraft.getUser().getName() : alias;
        int nameColor = ((int) (255 * eased) << 24) | (FeintUi.MUTED & 0xFFFFFF);
        if (eased > 0.05) FeintUi.centered(graphics, font, name, previewX, Math.max(4, previewY - (auraVisible ? 28 : 12)), 140, nameColor);

        double auraTime = FeintAuraRenderer.time();
        float yaw = ((PlayerSkinWidgetAccessor) preview).feint$getRotationY();
        if (auraVisible) FeintAuraRenderer.renderPreview(graphics, previewX, floorY, previewHeight, yaw, eased, false, auraTime);
        if (progress >= 1) {
            preview.render(graphics, mouseX, mouseY, delta);
            if (auraVisible) FeintAuraRenderer.renderPreview(graphics, previewX, floorY, previewHeight, yaw, eased, true, auraTime);
            return;
        }
        // reveal: the player is uncovered top to bottom behind a soft edge
        int feather = Math.clamp(previewHeight / 9, 5, 15);
        int edge = previewY + (int) Math.round((previewHeight + feather) * eased);
        int visibleBottom = Math.min(edge, preview.getBottom());
        if (visibleBottom <= previewY) return;
        graphics.enableScissor(preview.getX(), previewY, preview.getRight(), visibleBottom);
        preview.render(graphics, mouseX, mouseY, delta);
        if (auraVisible) FeintAuraRenderer.renderPreview(graphics, previewX, floorY, previewHeight, yaw, eased, true, auraTime);
        graphics.disableScissor();
        graphics.nextStratum();
        int fadeTop = Math.max(previewY, edge - feather);
        if (fadeTop < visibleBottom) {
            int endAlpha = 250 * (visibleBottom - fadeTop) / feather;
            graphics.fillGradient(preview.getX(), fadeTop, preview.getRight(), visibleBottom,
                0x00000000, endAlpha << 24 | (FeintUi.BLACK & 0xFFFFFF));
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
