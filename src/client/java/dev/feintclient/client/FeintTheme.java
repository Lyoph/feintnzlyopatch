package dev.feintclient.client;

/**
 * Colour presets for every Feint surface. Yin &amp; Yang (pure black and white) is the default;
 * the rest swap the accent while keeping the same ink-black surfaces.
 */
public enum FeintTheme {
    YIN_YANG("yin_yang", "Yin & Yang", "Pure black and white, nothing in between.",
        Surfaces.NEUTRAL, 0xFFF4F4F4, 0xFFAFAFAF, 0xFF0A0A0A, 0xD8D8D8),
    ALL_BLACK("all_black", "All Black", "Ink on ink with quiet grey highlights.",
        Surfaces.INK, 0xFF9A9A9A, 0xFF6A6A6A, 0xFF000000, 0x6A6A6A),
    PINK("pink", "Pink", "Soft rose highlights on black.",
        Surfaces.NEUTRAL, 0xFFFF7AB8, 0xFFC4528A, 0xFF16070F, 0xFF7AB8),
    PURPLE("purple", "Purple", "Violet glow, late-night energy.",
        Surfaces.NEUTRAL, 0xFFA98BFF, 0xFF7A5FD0, 0xFF0D0819, 0xA98BFF),
    RED("red", "Red", "Sharp crimson accents.",
        Surfaces.NEUTRAL, 0xFFFF5A5F, 0xFFC23A40, 0xFF170506, 0xFF5A5F),
    BLUE("blue", "Blue", "Clean electric blue.",
        Surfaces.NEUTRAL, 0xFF5AA2FF, 0xFF3A73C4, 0xFF050E19, 0x5AA2FF),
    GREEN("green", "Green", "Fresh mint on charcoal.",
        Surfaces.NEUTRAL, 0xFF54D68C, 0xFF35A066, 0xFF04140B, 0x54D68C),
    NOCTURNE("nocturne", "Nocturne", "The original Feint starlight blue.",
        Surfaces.NOCTURNE, 0xFFC8D4FF, 0xFF7F93E0, 0xFF0B0E18, 0x8E9CCF);

    public static final FeintTheme DEFAULT = YIN_YANG;

    private final String id;
    private final String label;
    private final String description;
    private final Surfaces surfaces;
    final int accent;
    final int accentDeep;
    final int onAccent;
    final int glow;

    FeintTheme(String id, String label, String description, Surfaces surfaces,
               int accent, int accentDeep, int onAccent, int glow) {
        this.id = id;
        this.label = label;
        this.description = description;
        this.surfaces = surfaces;
        this.accent = accent;
        this.accentDeep = accentDeep;
        this.onAccent = onAccent;
        this.glow = glow;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    public static FeintTheme byId(String id) {
        for (FeintTheme theme : values()) {
            if (theme.id.equals(id)) return theme;
        }
        return DEFAULT;
    }

    /** Copies this preset into the live palette used by every Feint screen. */
    void apply() {
        FeintUi.PANEL = surfaces.panel;
        FeintUi.SURFACE = surfaces.surface;
        FeintUi.HOVER = surfaces.hover;
        FeintUi.SELECTED = surfaces.selected;
        FeintUi.OUTLINE = surfaces.outline;
        FeintUi.TEXT = surfaces.text;
        FeintUi.MUTED = surfaces.muted;
        FeintUi.FAINT = surfaces.faint;
        FeintUi.ACCENT = accent;
        FeintUi.ACCENT_DEEP = accentDeep;
        FeintUi.ON_ACCENT = onAccent;
        FeintUi.GLOW = glow;
        FeintUi.SELECTED_EDGE = FeintUi.lerpColor(surfaces.outline, accent, this == YIN_YANG ? 0.32 : 0.45);
        FeintUi.theme = this;
    }

    private enum Surfaces {
        NEUTRAL(0xFF0B0B0B, 0xFF131313, 0xFF1A1A1A, 0xFF1F1F1F, 0xFF262626, 0xFFF2F2F2, 0xFF8C8C8C, 0xFF4E4E4E),
        INK(0xFF030303, 0xFF0A0A0A, 0xFF111111, 0xFF161616, 0xFF1C1C1C, 0xFFD6D6D6, 0xFF6E6E6E, 0xFF3A3A3A),
        NOCTURNE(0xFF0B0D13, 0xFF12151D, 0xFF1A1E29, 0xFF1F2433, 0xFF232838, 0xFFF2F3F8, 0xFF8B91A5, 0xFF4D5368);

        final int panel;
        final int surface;
        final int hover;
        final int selected;
        final int outline;
        final int text;
        final int muted;
        final int faint;

        Surfaces(int panel, int surface, int hover, int selected, int outline, int text, int muted, int faint) {
            this.panel = panel;
            this.surface = surface;
            this.hover = hover;
            this.selected = selected;
            this.outline = outline;
            this.text = text;
            this.muted = muted;
            this.faint = faint;
        }
    }
}
