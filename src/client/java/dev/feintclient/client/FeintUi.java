package dev.feintclient.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/**
 * Shared Feint look: "nocturne" palette (blue-black ink, silver type, pale starlight accent)
 * plus the four-point star used for toggles, cursors and background glints.
 */
public final class FeintUi {
    static final int BLACK = 0xFF050505;
    // Live palette, filled in by FeintTheme.apply()
    static int PANEL;
    static int SURFACE;
    static int HOVER;
    static int SELECTED;
    static int OUTLINE;
    static int SELECTED_EDGE;
    static int TEXT;
    static int MUTED;
    static int FAINT;
    static int ACCENT;
    static int ACCENT_DEEP;
    /** Text/knob colour drawn on top of the accent. */
    static int ON_ACCENT;
    /** RGB used for veils, halos and other soft light. */
    static int GLOW;
    static FeintTheme theme;

    static {
        FeintTheme.DEFAULT.apply();
    }

    static int accentRgb() {
        return ACCENT & 0xFFFFFF;
    }

    static int glowRgb() {
        return GLOW;
    }

    static int outlineRgb() {
        return OUTLINE & 0xFFFFFF;
    }

    private FeintUi() {}

    /** Plain ink backdrop used by secondary screens. */
    static void backdrop(GuiGraphics graphics, int width, int height) {
        graphics.fill(0, 0, width, height, BLACK);
        graphics.fillGradient(0, height / 2, width, height, 0x00000000, 0x12000000 | GLOW);
    }

    /** Title backdrop: two soft sheets of silk hanging from the screen edges, swaying slowly. */
    static void veils(GuiGraphics g, int width, int height, double time) {
        g.fill(0, 0, width, height, BLACK);
        g.fillGradient(0, height / 2, width, height, 0x00000000, 0x10000000 | GLOW);
        // Drawn on the screen-pixel grid: thin columns, each a vertical gradient between two sample rows,
        // so folds blend smoothly instead of stepping in GUI-pixel blocks.
        int d = density();
        int screenW = width * d;
        int screenH = height * d;
        int step = Math.max(2, d + 1);
        int rows = 40;
        double reachMax = width * 0.36;
        int glowRgb = GLOW;
        fine(g, d);
        for (int row = 0; row < rows; row++) {
            int y0 = row * screenH / rows;
            int y1 = (row + 1) * screenH / rows;
            double v0 = y0 / (double) screenH;
            double v1 = y1 / (double) screenH;
            for (int side = 0; side < 2; side++) {
                double reach0 = veilReach(v0, side, time, reachMax);
                double reach1 = veilReach(v1, side, time, reachMax);
                int limit = (int) (Math.max(reach0, reach1) * d);
                for (int i = 0; i < limit; i += step) {
                    double gx = i / (double) d;
                    int a0 = veilAlpha(v0, gx, side, time, reach0);
                    int a1 = veilAlpha(v1, gx, side, time, reach1);
                    if (a0 <= 1 && a1 <= 1) continue;
                    int x = side == 0 ? i : screenW - i - step;
                    g.fillGradient(x, y0, x + step, y1, (a0 << 24) | glowRgb, (a1 << 24) | glowRgb);
                }
            }
        }
        coarse(g);
        // soft vignette top and bottom
        g.fillGradient(0, 0, width, height / 6, 0x80000000, 0x00000000);
        g.fillGradient(0, height * 5 / 6, width, height, 0x00000000, 0x90000000);
    }

    /** How far (GUI px) a veil reaches in from its edge at height fraction v. */
    private static double veilReach(double v, int side, double time, double reachMax) {
        double sway = Math.sin(v * 3.3 + time * 0.31 + side * 1.9);
        return reachMax * (0.62 + 0.24 * sway + 0.1 * Math.sin(v * 7.1 - time * 0.22));
    }

    /** Veil opacity at GUI distance gx from the edge: soft folds that fade toward the centre. */
    private static int veilAlpha(double v, double gx, int side, double time, double reach) {
        if (gx >= reach) return 0;
        double bend = Math.sin(v * 4.4 + time * 0.42 + side * 2.3) * 3.1;
        double fold = 0.5 + 0.5 * Math.sin(gx * 0.105 + bend + side * 2.7);
        double fade = 1 - gx / reach;
        return (int) (Math.pow(fade, 1.6) * (8 + 34 * fold * fold));
    }

    // ------------------------------------------------------------------ type
    //
    // The Inter typeface ships at several rasterisation densities (font/ui_N.json, oversample N).
    // Minecraft samples glyphs with nearest filtering, so the sharpest result is one glyph texel per
    // screen pixel: we pick the density that matches the GUI scale times any extra zoom.

    private static final int[] FONT_DENSITIES = {1, 2, 3, 4, 5, 6, 8, 10, 12, 16};
    private static final FontDescription[] TYPEFACES = new FontDescription[FONT_DENSITIES.length];

    static {
        for (int i = 0; i < FONT_DENSITIES.length; i++) {
            TYPEFACES[i] = new FontDescription.Resource(
                Identifier.fromNamespaceAndPath("feintclient", "ui_" + FONT_DENSITIES[i]));
        }
    }

    private static FontDescription typeface(double zoom) {
        int needed = (int) Math.ceil(density() * zoom - 0.01);
        return TYPEFACES[pick(FONT_DENSITIES, needed)];
    }

    static Component text(String label) {
        return text(Component.literal(label));
    }

    static Component text(Component label) {
        return text(label, 1);
    }

    static Component text(Component label, double zoom) {
        FontDescription face = typeface(zoom);
        return label.copy().withStyle(style -> style.withFont(face));
    }

    static int width(Font font, String label) {
        return font.width(text(label));
    }

    static void label(GuiGraphics g, Font font, String label, int x, int y, int maxWidth, int color) {
        drawLabel(g, font, label, x, y, maxWidth, color, 1);
    }

    /** Text drawn at {@code zoom}× with glyphs rasterised for that size, so headings stay sharp. */
    static void scaledLabel(GuiGraphics g, Font font, String label, int x, int y, float zoom, int maxWidth, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(zoom, zoom);
        drawLabel(g, font, label, 0, 0, (int) (maxWidth / zoom), color, zoom);
        g.pose().popMatrix();
    }

    private static void drawLabel(GuiGraphics g, Font font, String label, int x, int y, int maxWidth, int color, double zoom) {
        if (maxWidth <= 0) return;
        Component value = text(Component.literal(label), zoom);
        if (font.width(value) <= maxWidth) {
            g.drawString(font, value, x, y, color, false);
            return;
        }
        var ellipsis = text(Component.literal("…"), zoom);
        int ellipsisWidth = font.width(ellipsis);
        if (maxWidth < ellipsisWidth) return;
        var shortened = Language.getInstance().getVisualOrder(font.substrByWidth(value, maxWidth - ellipsisWidth));
        g.drawString(font, shortened, x, y, color, false);
        g.drawString(font, ellipsis, x + font.width(shortened), y, color, false);
    }

    static void centered(GuiGraphics g, Font font, String label, int x, int y, int maxWidth, int color) {
        label(g, font, label, x - Math.min(width(font, label), maxWidth) / 2, y, maxWidth, color);
    }

    /** Draws wrapped body copy; returns the y below the last line. */
    static int paragraph(GuiGraphics g, Font font, String body, int x, int y, int maxWidth, int maxLines, int color) {
        var lines = font.split(text(body), Math.max(8, maxWidth));
        int count = Math.min(lines.size(), maxLines);
        for (int i = 0; i < count; i++) {
            g.drawString(font, lines.get(i), x, y, color, false);
            y += font.lineHeight + 2;
        }
        return y;
    }

    /** Index of the smallest size that is at least {@code needed}, or the largest available. */
    private static int pick(int[] sizes, int needed) {
        for (int i = 0; i < sizes.length; i++) {
            if (sizes[i] >= needed) return i;
        }
        return sizes.length - 1;
    }

    // ------------------------------------------------------------------ high-resolution primitives
    //
    // Layout stays in GUI units, but every shape below is rasterised on the real screen-pixel grid:
    // the pose is scaled by 1/density and coordinates are multiplied by density. Edges are
    // anti-aliased with 4x4 supersampling: four sub-rows per pixel row, exact coverage across.

    /** Screen pixels per GUI pixel (the current GUI scale). */
    static int density() {
        return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
    }

    /** Hairline thickness in screen pixels: about half a GUI pixel, never less than one. */
    private static int hair(int d) {
        return Math.max(1, (d + 1) / 2);
    }

    private static void fine(GuiGraphics g, int d) {
        g.pose().pushMatrix();
        g.pose().scale(1f / d, 1f / d);
    }

    private static void coarse(GuiGraphics g) {
        g.pose().popMatrix();
    }

    public static void round(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
        int d = density();
        fine(g, d);
        roundRaw(g, x * d, y * d, w * d, h * d, radius * d, color);
        coarse(g);
    }

    static void surface(GuiGraphics g, int x, int y, int w, int h, int radius, int border, int fill) {
        int d = density();
        int b = hair(d);
        fine(g, d);
        roundRaw(g, x * d, y * d, w * d, h * d, radius * d, border);
        roundRaw(g, x * d + b, y * d + b, w * d - b * 2, h * d - b * 2, radius * d - b, fill);
        coarse(g);
    }

    /** Horizontal hairline from x1 to x2 at GUI row y. */
    static void hline(GuiGraphics g, int x1, int x2, int y, int color) {
        int d = density();
        fine(g, d);
        g.fill(x1 * d, y * d, x2 * d, y * d + hair(d), color);
        coarse(g);
    }

    /** Vertical hairline from y1 to y2 at GUI column x. */
    static void vline(GuiGraphics g, int x, int y1, int y2, int color) {
        int d = density();
        fine(g, d);
        g.fill(x * d, y1 * d, x * d + hair(d), y2 * d, color);
        coarse(g);
    }

    /** One horizontal span of a shape, evaluated at a (fractional) raw y. */
    @FunctionalInterface
    private interface Span {
        /** Writes [left, right) into out and returns true, or returns false when the row is empty. */
        boolean at(double y, double[] out);
    }

    private static final double[] SUB_ROWS = {0.125, 0.375, 0.625, 0.875};
    private static final double[] SPAN_OUT = new double[2];
    private static final double[] SUB_L = new double[4];
    private static final double[] SUB_R = new double[4];

    /**
     * Rasterises one raw pixel row of a shape with 4 vertical sub-samples and exact horizontal
     * coverage. Interior pixels go out as a single fill; only edge pixels are blended individually.
     */
    private static void aaRow(GuiGraphics g, int y, Span shape, int color) {
        double minL = Double.MAX_VALUE;
        double maxR = -Double.MAX_VALUE;
        double maxL = -Double.MAX_VALUE;
        double minR = Double.MAX_VALUE;
        int hits = 0;
        for (int k = 0; k < 4; k++) {
            if (shape.at(y + SUB_ROWS[k], SPAN_OUT) && SPAN_OUT[1] > SPAN_OUT[0]) {
                SUB_L[k] = SPAN_OUT[0];
                SUB_R[k] = SPAN_OUT[1];
                minL = Math.min(minL, SUB_L[k]);
                maxR = Math.max(maxR, SUB_R[k]);
                maxL = Math.max(maxL, SUB_L[k]);
                minR = Math.min(minR, SUB_R[k]);
                hits++;
            } else {
                SUB_L[k] = Double.NaN;
                maxL = Double.MAX_VALUE; // an empty sub-row means no pixel in this row is fully covered
                minR = -Double.MAX_VALUE;
            }
        }
        if (hits == 0) return;
        int alpha = color >>> 24;
        int rgb = color & 0xFFFFFF;
        int from = (int) Math.floor(minL);
        int to = (int) Math.ceil(maxR);
        if (maxL < minR && Math.ceil(maxL) < Math.floor(minR)) {
            int fullL = (int) Math.ceil(maxL);
            int fullR = (int) Math.floor(minR);
            g.fill(fullL, y, fullR, y + 1, color);
            edgePixels(g, y, from, fullL, alpha, rgb);
            edgePixels(g, y, fullR, to, alpha, rgb);
        } else {
            edgePixels(g, y, from, to, alpha, rgb);
        }
    }

    private static void edgePixels(GuiGraphics g, int y, int from, int to, int alpha, int rgb) {
        for (int px = from; px < to; px++) {
            double cover = 0;
            for (int k = 0; k < 4; k++) {
                if (Double.isNaN(SUB_L[k])) continue;
                cover += Math.max(0, Math.min(px + 1, SUB_R[k]) - Math.max(px, SUB_L[k]));
            }
            int a = (int) Math.round(alpha * cover / 4);
            if (a > 0) g.fill(px, y, px + 1, y + 1, (a << 24) | rgb);
        }
    }

    /** White anti-aliased discs (alpha is coverage, linear filtered), tinted when drawn. */
    private static final int[] CIRCLE_SIZES = {8, 16, 32, 64, 128, 256, 512};
    private static final Identifier[] CIRCLE = new Identifier[CIRCLE_SIZES.length];

    static {
        for (int i = 0; i < CIRCLE_SIZES.length; i++) {
            CIRCLE[i] = Identifier.fromNamespaceAndPath("feintclient", "textures/gui/circle_" + CIRCLE_SIZES[i] + ".png");
        }
    }

    /** The smallest circle texture at least {@code diameter} pixels across (or the largest). */
    private static int circleSize(int diameter) {
        for (int i = 0; i < CIRCLE_SIZES.length; i++) {
            if (CIRCLE_SIZES[i] >= diameter) return i;
        }
        return CIRCLE_SIZES.length - 1;
    }

    /** Rounded rectangle in raw (screen-pixel) units with anti-aliased corners. */
    private static void roundRaw(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
        if (w <= 0 || h <= 0) return;
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        if (r == 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        if (r >= 4) {
            // Corners from the anti-aliased circle texture: 3 fills and 4 quads, whatever the radius. Rasterising
            // the corners row by row cost one quad per edge pixel, which made big circles (the title screen's glow)
            // thousands of quads a frame.
            int i = circleSize(r * 2);
            int n = CIRCLE_SIZES[i];
            int half = n / 2;
            Identifier tex = CIRCLE[i];
            g.fill(x, y + r, x + w, y + h - r, color);
            g.fill(x + r, y, x + w - r, y + r, color);
            g.fill(x + r, y + h - r, x + w - r, y + h, color);
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0, 0, r, r, half, half, n, n, color);
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x + w - r, y, half, 0, r, r, half, half, n, n, color);
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y + h - r, 0, half, r, r, half, half, n, n, color);
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x + w - r, y + h - r, half, half, r, r, half, half, n, n, color);
            return;
        }
        g.fill(x, y + r, x + w, y + h - r, color);
        double topCentre = y + r;
        double bottomCentre = y + h - r;
        Span corners = (yy, out) -> {
            double dy = yy < topCentre ? topCentre - yy : yy > bottomCentre ? yy - bottomCentre : 0;
            if (dy >= r) return false;
            double inset = r - Math.sqrt(r * r - dy * dy);
            out[0] = x + inset;
            out[1] = x + w - inset;
            return true;
        };
        for (int row = y; row < y + r; row++) aaRow(g, row, corners, color);
        for (int row = y + h - r; row < y + h; row++) aaRow(g, row, corners, color);
    }

    /**
     * Four-point concave star, the Feint glyph. Arms taper like the logo:
     * half-width at distance d from the centre is r * (1 - d/r)^2.4.
     */
    static void sparkle(GuiGraphics g, int cx, int cy, int r, int color) {
        if (r <= 0) return;
        int d = density();
        double c = cx * d + d / 2.0;
        double mid = cy * d + d / 2.0;
        double radius = r * d + d / 2.0;
        Span star = (yy, out) -> {
            double t = 1 - Math.abs(yy - mid) / radius;
            if (t <= 0) return false;
            double hw = Math.max(0.35, radius * Math.pow(t, 2.4));
            out[0] = c - hw;
            out[1] = c + hw;
            return true;
        };
        fine(g, d);
        for (int y = (int) Math.floor(mid - radius); y < Math.ceil(mid + radius); y++) aaRow(g, y, star, color);
        coarse(g);
    }

    /** Diagonal hairline cross (close glyph) of half-size r. */
    static void cross(GuiGraphics g, int cx, int cy, int r, int color) {
        int d = density();
        double c = cx * d + d / 2.0;
        double mid = cy * d + d / 2.0;
        double reach = r * d + d / 2.0;
        double hw = hair(d) * 0.75;
        Span down = (yy, out) -> {
            double dy = yy - mid;
            if (Math.abs(dy) > reach) return false;
            out[0] = c + dy - hw;
            out[1] = c + dy + hw;
            return true;
        };
        Span up = (yy, out) -> {
            double dy = yy - mid;
            if (Math.abs(dy) > reach) return false;
            out[0] = c - dy - hw;
            out[1] = c - dy + hw;
            return true;
        };
        fine(g, d);
        for (int y = (int) Math.floor(mid - reach); y < Math.ceil(mid + reach); y++) {
            aaRow(g, y, down, color);
            aaRow(g, y, up, color);
        }
        coarse(g);
    }

    /** Thin ring, with optional gaps where the star arms cross (like the logo). */
    static void ring(GuiGraphics g, int cx, int cy, int r, int color, boolean gapped) {
        ellipseStroke(g, cx, cy, r, r, color, gapped);
    }

    /** Thin ellipse outline. */
    static void ellipse(GuiGraphics g, int cx, int cy, int rx, int ry, int color) {
        ellipseStroke(g, cx, cy, rx, ry, color, false);
    }

    /** Hairline ellipse drawn as an annulus (left and right arcs per row) on the screen-pixel grid. */
    private static void ellipseStroke(GuiGraphics g, int cx, int cy, int rx, int ry, int color, boolean gapped) {
        if (rx <= 0 || ry <= 0) return;
        int d = density();
        double h = hair(d);
        double ox = cx * d + d / 2.0;
        double oy = cy * d + d / 2.0;
        double outerX = rx * d + h / 2;
        double outerY = ry * d + h / 2;
        double innerX = Math.max(0, rx * d - h / 2);
        double innerY = Math.max(0, ry * d - h / 2);
        double gapX = gapped ? outerX * 0.16 : 0;
        double gapY = gapped ? outerY * 0.16 : 0;
        Span left = (yy, out) -> annulus(yy, oy, outerX, outerY, innerX, innerY, gapX, gapY, gapped, out, ox, -1);
        Span right = (yy, out) -> annulus(yy, oy, outerX, outerY, innerX, innerY, gapX, gapY, gapped, out, ox, 1);
        fine(g, d);
        for (int y = (int) Math.floor(oy - outerY); y < Math.ceil(oy + outerY); y++) {
            aaRow(g, y, left, color);
            aaRow(g, y, right, color);
        }
        coarse(g);
    }

    private static boolean annulus(double yy, double oy, double outerX, double outerY, double innerX, double innerY,
                                   double gapX, double gapY, boolean gapped, double[] out, double ox, int side) {
        double dy = yy - oy;
        if (Math.abs(dy) >= outerY) return false;
        if (gapped && Math.abs(dy) < gapY) return false;
        double outerHalf = outerX * Math.sqrt(1 - (dy * dy) / (outerY * outerY));
        double innerHalf = Math.abs(dy) < innerY ? innerX * Math.sqrt(1 - (dy * dy) / (innerY * innerY)) : 0;
        double inner = Math.max(innerHalf, gapX);
        if (inner >= outerHalf) return false;
        if (side < 0) {
            out[0] = ox - outerHalf;
            out[1] = ox - inner;
        } else {
            out[0] = ox + inner;
            out[1] = ox + outerHalf;
        }
        return true;
    }

    /** Horizontal glow that fades from maxAlpha at the left edge to nothing at the right. */
    static void glow(GuiGraphics g, int x, int y, int w, int h, int rgb, int maxAlpha) {
        int d = density();
        int width = w * d;
        fine(g, d);
        for (int i = 0; i < width; i += 2) {
            double t = 1 - i / (double) width;
            int alpha = (int) (maxAlpha * t * t);
            if (alpha <= 0) break;
            g.fill(x * d + i, y * d, x * d + Math.min(i + 2, width), (y + h) * d, (alpha << 24) | rgb);
        }
        coarse(g);
    }

    // ------------------------------------------------------------------ artwork
    //
    // Logo, wordmark and yin-yang are vector renders shipped at up to 4x resolution. GUI textures get
    // no mipmaps, so each is drawn from the variant closest to its on-screen size (never shrinking
    // more than 2:1) to stay smooth without shimmering.

    private static final int[] MARK_SIZES = {64, 128, 256, 512, 1024};
    private static final int[] WORDMARK_WIDTHS = {421, 842, 1684};
    private static final int[] YIN_YANG_SIZES = {32, 64, 128, 256, 512};
    private static final Identifier[] MARKS = art("mark_", MARK_SIZES);
    private static final Identifier[] WORDMARKS = art("wordmark_", WORDMARK_WIDTHS);
    private static final Identifier[] YIN_YANGS = art("yinyang_", YIN_YANG_SIZES);
    private static final Identifier[] YIN_YANGS_LIGHT = art("yinyang_light_", YIN_YANG_SIZES);

    private static Identifier[] art(String prefix, int[] sizes) {
        Identifier[] ids = new Identifier[sizes.length];
        for (int i = 0; i < sizes.length; i++) {
            ids[i] = Identifier.fromNamespaceAndPath("feintclient", "textures/gui/" + prefix + sizes[i] + ".png");
        }
        return ids;
    }

    /**
     * Taijitu (yin-yang) rotated by {@code angle}. With an opaque {@code dark} the disc is solid
     * black and white; with a transparent {@code dark} only the light half is drawn, tinted {@code light}.
     */
    public static void yinYang(GuiGraphics g, int cx, int cy, int r, double angle, int light, int dark) {
        if (r <= 1) return;
        boolean solid = (dark >>> 24) != 0;
        int i = pick(YIN_YANG_SIZES, r * 2 * density());
        int n = YIN_YANG_SIZES[i];
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate((float) angle);
        g.blit(RenderPipelines.GUI_TEXTURED, solid ? YIN_YANGS[i] : YIN_YANGS_LIGHT[i], -r, -r, 0, 0,
            r * 2, r * 2, n, n, n, n, light);
        g.pose().popMatrix();
    }

    /** Small yin-yang badge with a light rim so the dark half reads on black. */
    static void yinYangBadge(GuiGraphics g, int cx, int cy, int r, double angle) {
        int d = density();
        fine(g, d);
        int rim = hair(d);
        roundRaw(g, (cx - r) * d - rim, (cy - r) * d - rim, r * 2 * d + rim * 2, r * 2 * d + rim * 2, r * d + rim, 0xFFE6E6E6);
        coarse(g);
        yinYang(g, cx, cy, r, angle, 0xFFFFFFFF, 0xFF0A0A0A);
    }

    static void emblem(GuiGraphics g, int x, int y, int size) {
        emblem(g, x, y, size, 255);
    }

    static void emblem(GuiGraphics g, int x, int y, int size, int opacity) {
        int i = pick(MARK_SIZES, size * density());
        int n = MARK_SIZES[i];
        g.blit(RenderPipelines.GUI_TEXTURED, MARKS[i], x, y, 0, 0, size, size, n, n, n, n, (opacity << 24) | 0xFFFFFF);
    }

    /** "FEINT CLIENT" letter-spaced wordmark (421:36). */
    static int wordmark(GuiGraphics g, int x, int y, int width, int opacity) {
        int height = Math.max(1, width * 36 / 421);
        int i = pick(WORDMARK_WIDTHS, width * density());
        int tw = WORDMARK_WIDTHS[i];
        int th = tw * 36 / 421;
        g.blit(RenderPipelines.GUI_TEXTURED, WORDMARKS[i], x, y, 0, 0, width, height, tw, th, tw, th,
            (opacity << 24) | 0xFFFFFF);
        return height;
    }

    static int lerpColor(int a, int b, double t) {
        t = Math.clamp(t, 0, 1);
        int r = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int ca = (a >>> shift) & 0xFF;
            int cb = (b >>> shift) & 0xFF;
            r |= ((int) Math.round(ca + (cb - ca) * t) & 0xFF) << shift;
        }
        return r;
    }

    static double seconds() {
        return System.nanoTime() / 1_000_000_000.0;
    }
}
