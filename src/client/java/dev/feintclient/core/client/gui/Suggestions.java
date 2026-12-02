package dev.feintclient.core.client.gui;

import dev.feintclient.core.FeintCore;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;

/**
 * The in-menu suggestion box. Nothing is sent anywhere: each suggestion is appended to
 * {@code config/feintcore/suggestions.txt} so it can be read and forwarded by hand.
 */
public final class Suggestions {
	public static final int MIN_LENGTH = 15;
	public static final int MAX_LENGTH = 1500;
	private static final long COOLDOWN_MS = 5_000;

	private static long lastSent;
	private Suggestions() {
	}
	public static long cooldownSeconds() {
		long left = COOLDOWN_MS - (System.currentTimeMillis() - lastSent);
		return left <= 0 ? 0 : (left + 999) / 1000;
	}

	public static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve(FeintCore.MOD_ID).resolve("suggestions.txt");
	}

	/** Saves the suggestion locally. Completes with null on success, or a message saying what went wrong. */
	public static CompletableFuture<String> send(String text) {
		lastSent = System.currentTimeMillis();
		String body = text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) : text;
		String entry = "[" + LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "]\n" + body.strip() + "\n\n";
		try {
			Path file = file();
			Files.createDirectories(file.getParent());
			Files.writeString(file, entry, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
			return CompletableFuture.completedFuture(null);
		} catch (IOException e) {
			return CompletableFuture.completedFuture("Could not save it: " + e.getMessage());
		}
	}
}
