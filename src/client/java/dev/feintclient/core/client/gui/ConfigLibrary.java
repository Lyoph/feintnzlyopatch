package dev.feintclient.core.client.gui;

import com.google.gson.JsonObject;

import java.util.concurrent.CompletableFuture;

/**
 * The online config library. Feint Client has no config server, so every call answers "unavailable" without touching the
 * network; configs are still shared with share codes (copy, paste, import), which work entirely offline.
 */
public final class ConfigLibrary {
	public static final int TITLE_MIN = 3;
	public static final int TITLE_MAX = 48;
	public static final int DESCRIPTION_MAX = 500;
	public static final int COMMENT_MAX = 300;

	private ConfigLibrary() {
	}
	public static CompletableFuture<JsonObject> browse(String query, String sort, int page, boolean mine) {
		return unavailable();
	}
	public static CompletableFuture<JsonObject> get(String code, boolean load) {
		return unavailable();
	}
	public static CompletableFuture<JsonObject> publish(String title, String description, String data, int modules) {
		return unavailable();
	}
	public static CompletableFuture<JsonObject> vote(String code, int value) {
		return unavailable();
	}
	public static CompletableFuture<JsonObject> comment(String code, String text) {
		return unavailable();
	}
	public static CompletableFuture<JsonObject> delete(String code) {
		return unavailable();
	}
	public static CompletableFuture<JsonObject> deleteComment(long id) {
		return unavailable();
	}
	public static String reason(JsonObject reply) {
		return "The online config library is not available in Feint Client. Share configs with config codes instead.";
	}
	private static CompletableFuture<JsonObject> unavailable() {
		JsonObject o = new JsonObject();
		o.addProperty("ok", false);
		o.addProperty("status", "unavailable");
		return CompletableFuture.completedFuture(o);
	}
	public static boolean ok(JsonObject reply) {
		return reply != null && reply.has("ok") && reply.get("ok").getAsBoolean();
	}
}
