package dev.feintclient.aura.client.render;

/** 26.x vertex attributes are named; this maps 1.21.11's element constants to those names. */
public final class AuraFormats {
	private AuraFormats() {
	}

	public static String name(String element) {
		return switch (element) {
			case "POSITION" -> "Position";
			case "COLOR" -> "Color";
			case "UV0" -> "UV0";
			case "UV1" -> "UV1";
			case "UV2" -> "UV2";
			case "NORMAL" -> "Normal";
			case "LINE_WIDTH" -> "LineWidth";
			default -> throw new IllegalArgumentException(element);
		};
	}
}