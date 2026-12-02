package dev.feintclient.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectUtil;

final class FeintVisuals {
    private static final int INK = 0xD906070B;
    private static final int SILVER = 0xFFF2F3F8;
    private static final int MUTED = 0xFF8B91A5;

    private static LocalPlayer trackedPlayer;
    private static boolean wasGrounded;

    private FeintVisuals() {}

    static void tick(Minecraft client) {
        var player = client.player;
        var level = client.level;
        if (player == null || level == null || player.isSpectator()) {
            trackedPlayer = null;
            return;
        }
        if (client.isPaused()) return;
        updateJumpEffects(player, level);
        int tick = player.tickCount;
        if (ClientSettings.enabled("trails") && tick % 4 == 0
                && Math.hypot(player.getX() - player.xo, player.getZ() - player.zo) > 0.045) {
            level.addParticle(ParticleTypes.WAX_OFF, player.xo, player.yo + 0.13, player.zo, 0, 0.015, 0);
        }
        if (ClientSettings.enabled("particles") && tick % 7 == 0) {
            var random = level.random;
            level.addParticle(ParticleTypes.WHITE_ASH, player.getX() + (random.nextDouble() - 0.5) * 8,
                player.getY() + 0.5 + random.nextDouble() * 3,
                player.getZ() + (random.nextDouble() - 0.5) * 8, 0, 0.015, 0);
        }
    }

    private static void updateJumpEffects(LocalPlayer player, ClientLevel level) {
        boolean grounded = player.onGround();
        if (player == trackedPlayer && grounded != wasGrounded && !player.isInWater()
                && ClientSettings.enabled("jump_fx")) {
            boolean tookOff = !grounded && player.getDeltaMovement().y > 0.13;
            if (grounded || tookOff) {
                double y = (grounded ? player.getY() : player.yo) + 0.12;
                for (int i = 0; i < 12; i++) {
                    double angle = i * Math.PI / 6;
                    double dx = Math.cos(angle);
                    double dz = Math.sin(angle);
                    level.addParticle(ParticleTypes.END_ROD, player.getX() + dx * 0.38, y,
                        player.getZ() + dz * 0.38, dx * 0.027, 0.01, dz * 0.027);
                }
            }
        }
        trackedPlayer = player;
        wasGrounded = grounded;
    }

    static void renderHud(GuiGraphics graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.options.hideGui || ClientSettings.enabled("screenshot_safe")) return;

        int nextY = 9;
        if (ClientSettings.enabled("watermark")) {
            label(graphics, client, "F E I N T", 8, nextY, SILVER);
            nextY += 15;
        }
        if (ClientSettings.enabled("coordinates") && !ClientSettings.enabled("streamer_mode")
                && !ClientSettings.enabled("redact_coordinates")) {
            var pos = client.player.blockPosition();
            label(graphics, client, "XYZ  " + pos.getX() + "  " + pos.getY() + "  " + pos.getZ(), 8, nextY, SILVER);
            nextY += 15;
        }
        if (ClientSettings.enabled("keystrokes")) {
            var keys = client.options;
            drawKey(graphics, client, keys.keyUp, 26, nextY, 16);
            drawKey(graphics, client, keys.keyLeft, 8, nextY + 18, 16);
            drawKey(graphics, client, keys.keyDown, 26, nextY + 18, 16);
            drawKey(graphics, client, keys.keyRight, 44, nextY + 18, 16);
            drawKey(graphics, client, keys.keyJump, 8, nextY + 36, 52);
            nextY += 54;
        }
        if (ClientSettings.enabled("effects")) {
            for (var effect : client.player.getActiveEffects()) {
                if (nextY + 15 >= graphics.guiHeight() / 2) break;
                String name = effect.getEffect().value().getDisplayName().getString();
                String duration = MobEffectUtil.formatDuration(effect, 1, client.level.tickRateManager().tickrate()).getString();
                label(graphics, client, name + "  " + duration, 8, nextY, MUTED);
                nextY += 15;
            }
        }
    }

    private static void label(GuiGraphics graphics, Minecraft client, String text, int x, int y, int color) {
        graphics.fill(x, y, x + client.font.width(text) + 10, y + 13, INK);
        graphics.fill(x, y, x + 1, y + 13, FeintUi.ACCENT);
        graphics.drawString(client.font, text, x + 5, y + 3, color, false);
    }

    private static void drawKey(GuiGraphics graphics, Minecraft client, KeyMapping key, int x, int y, int width) {
        boolean pressed = key.isDown();
        String name = client.font.plainSubstrByWidth(key.getTranslatedKeyMessage().getString(), width - 3);
        graphics.fill(x, y, x + width, y + 16, pressed ? SILVER : INK);
        graphics.drawCenteredString(client.font, name, x + width / 2, y + 4, pressed ? 0xFF0B0B0E : SILVER);
    }
}
