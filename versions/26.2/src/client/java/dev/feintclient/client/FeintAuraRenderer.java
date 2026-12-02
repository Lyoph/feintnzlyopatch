package dev.feintclient.client;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.feintclient.aura.client.cosmetic.aura.*;
import dev.feintclient.aura.client.render.Fx;
import dev.feintclient.aura.setting.ModeSetting;
import dev.feintclient.aura.setting.Setting;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

final class FeintAuraRenderer {
    private static final Scene WORLD = new Scene();
    private static final Preview BACK = new Preview(false);
    private static final Preview FRONT = new Preview(true);

    static boolean visible() { return ClientSettings.enabled("korblox") || ClientSettings.enabled(AuraSettings.MODULE) && AuraSettings.hasPieces(); }
    static double time() { return net.minecraft.util.Util.getMillis() * .001; }

    private static final class Piece implements AuraPiece.Host {
        final List<ModeSetting> modes = new ArrayList<>();
        final AuraPiece shape;
        Piece(Function<AuraPiece.Host, AuraPiece> make) { shape = make.apply(this); }
        public <S extends Setting<?>> S add(S setting) {
            if (setting instanceof ModeSetting mode) modes.add(mode);
            return setting;
        }
        public void group(String title) {}
        void style(String name) {
            for (var mode : modes) {
                if (!(mode.name().endsWith(" style") || mode.name().endsWith(" finish"))) continue;
                for (String option : mode.options()) {
                    if (option.equalsIgnoreCase(name)) { mode.set(option); return; }
                }
            }
        }
    }

    private static final class Scene {
        final Fx fx = new Fx();
        final EnumMap<AuraSettings.Piece, Piece> pieces = new EnumMap<>(AuraSettings.Piece.class);
        double previous = Double.NaN;
        double phase;
        Scene() {
            pieces.put(AuraSettings.Piece.WINGS, new Piece(WingsPiece::new));
            pieces.put(AuraSettings.Piece.HALO, new Piece(HaloPiece::new));
            pieces.put(AuraSettings.Piece.CROWN, new Piece(CrownPiece::new));
            pieces.put(AuraSettings.Piece.FIRE_CROWN, new Piece(CrownOfFirePiece::new));
            pieces.put(AuraSettings.Piece.HORNS, new Piece(HornsPiece::new));
            pieces.put(AuraSettings.Piece.EARS, new Piece(EarsPiece::new));
            pieces.put(AuraSettings.Piece.HAT, new Piece(HatPiece::new));
            pieces.put(AuraSettings.Piece.CRYSTALS, new Piece(CrystalsPiece::new));
            pieces.put(AuraSettings.Piece.BLADES, new Piece(BladesPiece::new));
            pieces.put(AuraSettings.Piece.GYROSCOPE, new Piece(GyroscopePiece::new));
            pieces.put(AuraSettings.Piece.SHIELD, new Piece(ShieldPiece::new));
            pieces.put(AuraSettings.Piece.RUNES, new Piece(RunesPiece::new));
            pieces.put(AuraSettings.Piece.SPIRITS, new Piece(SpiritsPiece::new));
            pieces.put(AuraSettings.Piece.RIBBONS, new Piece(RibbonsPiece::new));

        }
        void draw(RenderTarget target, Matrix4f pose, Vec3 origin, Quaternionf camera, Player player, float partial, double now) {
            double dt = Double.isNaN(previous) ? .016 : Math.clamp(now - previous, 0, .1);
            previous = now;
            phase += dt * AuraSettings.speed();
            fx.begin(target, pose, origin, camera);
            var ctx = new AuraContext(fx, player, partial, phase, dt, AuraSettings.scale(), AuraSettings.speed(), true);
            BlockOutfit.draw(ctx);
            if (ClientSettings.enabled(AuraSettings.MODULE)) for (var id : AuraSettings.PIECES) {
                if (!AuraSettings.enabled(id)) continue;
                var piece = pieces.get(id);
                if (!id.styles.isEmpty()) piece.style(id.styles.get(AuraSettings.style(id)));
                piece.shape.draw(ctx);
            }
            fx.finish();
        }
    }

    static void renderWorld(LevelRenderContext ctx) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (!visible() || player == null || !player.isAlive() || player.isSpectator() || player.isInvisible()
                || mc.options.getCameraType().isFirstPerson()) return;
        var camera = ctx.levelState().cameraRenderState;
        var view = new Matrix4f(RenderSystem.getModelViewMatrixCopy()).mul(ctx.poseStack().last().pose());
        // From 26.3 the level is drawn in one long render pass that no other GPU work may interrupt; the aura then
        // draws as soon as it closes (on 26.2 at once).
        var target = mc.gameRenderer.mainRenderTarget();
        var pos = camera.pos;
        var orientation = new Quaternionf(camera.orientation);
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double now = time();
        dev.feintclient.core.client.compat.Gpu.outsidePass(() -> WORLD.draw(target, view, pos, orientation, player, partial, now));
    }

    private static final class Preview extends AbstractTexture {
        final boolean front;
        final Scene scene = new Scene();
        final Identifier id;
        ProjectionMatrixBuffer projection;
        final Projection ortho = new Projection();
        TextureTarget target;
        Preview(boolean front) {
            this.front = front;
            id = Identifier.fromNamespaceAndPath("feintclient", "aura_preview_" + (front ? "front" : "back"));
        }
        void prepare(int width, int height) {
            if (target == null) {
                target = new TextureTarget(id.toString(), width, height, true, com.mojang.blaze3d.GpuFormat.RGBA8_UNORM);
                projection = new ProjectionMatrixBuffer(id.toString());
                Minecraft.getInstance().getTextureManager().register(id, this);
                sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            } else if (target.width != width || target.height != height) {
                target.resize(width, height);
            }
            texture = target.getColorTexture();
            textureView = target.getColorTextureView();
        }
        @Override public void close() {
            if (target != null) {
                target.destroyBuffers();
                projection.close();
                target = null;
                texture = null;
                textureView = null;
            }
        }
    }

    static void renderPreview(GuiGraphicsExtractor graphics, int centerX, int floorY, int height, float yaw,
                              double opacity, boolean front, double now) {
        if (opacity < .02 || height < 1) return;
        var layer = front ? FRONT : BACK;
        int w = height * 2, h = height * 3 / 2;
        int resolution = Math.clamp(Minecraft.getInstance().getWindow().getGuiScale(), 1, 3);
        layer.prepare(w * resolution, h * resolution);
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(layer.target.getColorTexture(), new org.joml.Vector4f(0, 0, 0, 0), layer.target.getDepthTexture(), 0);
        float unit = height / 2.12f;
        var rotation = new Quaternionf().rotationY((float)Math.toRadians(yaw));
        var pose = new Matrix4f().translation(w / 2f, h - height / 8f, 0).scale(unit, -unit, unit).rotate(rotation);
        RenderSystem.backupProjectionMatrix();
        try {
            layer.ortho.setupOrtho(front ? -4096 : 0, front ? 0 : 4096, w, h, false);
            RenderSystem.setProjectionMatrix(layer.projection.getBuffer(layer.ortho), ProjectionType.ORTHOGRAPHIC);
            layer.scene.draw(layer.target, pose, Vec3.ZERO, new Quaternionf(rotation).conjugate(), null, 0, now);
        } finally { RenderSystem.restoreProjectionMatrix(); }
        graphics.nextStratum();
        int tint = ((int)(255 * opacity) << 24) | 0xffffff;
        graphics.blit(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, layer.id, centerX - w / 2, floorY - h + height / 8,
            0, 0, w, h, w, h, tint);
        graphics.nextStratum();
    }
}
