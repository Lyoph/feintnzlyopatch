package dev.feintclient.client;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

final class AuraSettings {
    static final String MODULE = "player_aura";

    enum Piece {
        WINGS("Wings", "Feathered", "Fallen Angel", "Bat", "Demon", "Butterfly"),
        HALO("Halo", "Silver", "Gold", "Crystal", "Light"),
        CROWN("Crown", "Royal", "Spiked", "Circlet"),
        FIRE_CROWN("Crown of Fire"),
        HORNS("Horns", "Devil", "Ram", "Dragon"),
        EARS("Ears", "Cat", "Bunny"),
        HAT("Conical Hat", "Straw", "Lacquered", "Gold"),
        CRYSTALS("Crystals", "Quartz", "Amethyst", "Crystal"),
        BLADES("Orbiting Blades", "Sword", "Energy"),
        GYROSCOPE("Gyroscope"),
        SHIELD("Shield Shell"),
        RUNES("Rune Circle"),
        SPIRITS("Spirits"),
        RIBBONS("Ribbons");

        final String label;
        final List<String> styles;
        final String key;

        Piece(String label, String... styles) {
            this.label = label;
            this.styles = List.of(styles);
            this.key = "aura." + name().toLowerCase(Locale.ROOT);
        }
    }

    static final List<Piece> PIECES = List.of(Piece.values());
    private static final float[] SCALES = {0.75f, 1f, 1.25f, 1.5f};
    private static final float[] SPEEDS = {0.5f, 1f, 1.5f, 2f};
    private static final EnumMap<Piece, Boolean> enabled = new EnumMap<>(Piece.class);
    private static final EnumMap<Piece, Integer> styles = new EnumMap<>(Piece.class);
    private static int scaleIndex = 1;
    private static int speedIndex = 1;

    private AuraSettings() {}

    static boolean enabled(Piece piece) {
        return enabled.getOrDefault(piece, piece == Piece.HALO);
    }

    static int style(Piece piece) {
        return styles.getOrDefault(piece, 0);
    }

    static boolean hasPieces() {
        for (Piece piece : PIECES) {
            if (enabled(piece)) return true;
        }
        return false;
    }

    static void toggle(Piece piece) {
        enabled.put(piece, !enabled(piece));
        ClientSettings.save();
    }

    static void cycleStyle(Piece piece) {
        if (piece.styles.isEmpty()) return;
        styles.put(piece, (style(piece) + 1) % piece.styles.size());
        ClientSettings.save();
    }

    static float scale() {
        return SCALES[scaleIndex];
    }

    static float speed() {
        return SPEEDS[speedIndex];
    }

    static void cycleScale() {
        scaleIndex = (scaleIndex + 1) % SCALES.length;
        ClientSettings.save();
    }

    static void cycleSpeed() {
        speedIndex = (speedIndex + 1) % SPEEDS.length;
        ClientSettings.save();
    }

    static void reset() {
        enabled.clear();
        styles.clear();
        scaleIndex = 1;
        speedIndex = 1;
    }

    static void load(Properties properties) {
        for (Piece piece : PIECES) {
            enabled.put(piece, Boolean.parseBoolean(properties.getProperty(piece.key, Boolean.toString(piece == Piece.HALO))));
            if (!piece.styles.isEmpty()) styles.put(piece, index(properties, piece.key + ".style", 0, piece.styles.size()));
        }
        scaleIndex = index(properties, "aura.size", 1, SCALES.length);
        speedIndex = index(properties, "aura.speed", 1, SPEEDS.length);
    }

    static void save(Properties properties) {
        for (Piece piece : PIECES) {
            properties.setProperty(piece.key, Boolean.toString(enabled(piece)));
            if (!piece.styles.isEmpty()) properties.setProperty(piece.key + ".style", Integer.toString(style(piece)));
        }
        properties.setProperty("aura.size", Integer.toString(scaleIndex));
        properties.setProperty("aura.speed", Integer.toString(speedIndex));
    }

    private static int index(Properties settings, String key, int fallback, int size) {
        try {
            int value = Integer.parseInt(settings.getProperty(key, ""));
            return value >= 0 && value < size ? value : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
