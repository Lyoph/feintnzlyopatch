package dev.feintclient.core.client.gui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * The online config library at feint.nz (/api/configs, see the website's server/configs.js). Browsing and loading need no
 * account. Publishing, voting, commenting and removing prove the player's Minecraft account the way a server does: the
 * site hands out a one-time id, the game tells Mojang it is joining that id (the account token only ever goes to Mojang),
 * and the site checks with Mojang and returns a sign-in token, kept for 30 days in config/feintcore/library-token.json.
 * Every call completes with a JSON reply, never exceptionally: {"ok": false, "message": ...} when something went wrong.
 */
public final class ConfigLibrary {
	public static final int TITLE_MIN = 3;
	public static final int TITLE_MAX = 48;
	public static final int DESCRIPTION_MAX = 500;
	public static final int COMMENT_MAX = 300;

	private static final String BASE = System.getProperty("feint.library", "https://feint.nz") + "/api/configs";
	private static final String MOJANG_JOIN = "https://sessionserver.mojang.com/session/minecraft/join";
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL).build();
	private static final Object TOKEN_LOCK = new Object();
	/** The sign-in token and the account it belongs to. */
	private static volatile String token;
	private static volatile String tokenOwner;

	private ConfigLibrary() {
	}

	public static CompletableFuture<JsonObject> browse(String query, String sort, int page, boolean mine) {
		String path = "?q=" + enc(query) + "&sort=" + enc(sort) + "&page=" + page + (mine ? "&mine=1" : "");
		return mine ? signedIn("GET", path, null) : send("GET", path, null, currentToken());
	}
	public static CompletableFuture<JsonObject> get(String code, boolean load) {
		return send("GET", "/" + enc(code) + (load ? "?load=1" : ""), null, currentToken());
	}
	public static CompletableFuture<JsonObject> publish(String title, String description, String data, int modules) {
		JsonObject body = new JsonObject();
		body.addProperty("title", title);
		body.addProperty("description", description);
		body.addProperty("data", data);
		body.addProperty("modules", modules);
		return signedIn("POST", "", body);
	}
	public static CompletableFuture<JsonObject> vote(String code, int value) {
		JsonObject body = new JsonObject();
		body.addProperty("value", value);
		return signedIn("POST", "/" + enc(code) + "/vote", body);
	}
	public static CompletableFuture<JsonObject> comment(String code, String text) {
		JsonObject body = new JsonObject();
		body.addProperty("text", text);
		return signedIn("POST", "/" + enc(code) + "/comments", body);
	}
	public static CompletableFuture<JsonObject> delete(String code) {
		return signedIn("POST", "/" + enc(code) + "/delete", new JsonObject());
	}
	public static CompletableFuture<JsonObject> deleteComment(long id) {
		return signedIn("POST", "/comments/" + id + "/delete", new JsonObject());
	}

	public static String reason(JsonObject reply) {
		if (reply != null && reply.has("message") && !reply.get("message").isJsonNull()) {
			return reply.get("message").getAsString();
		}
		return "The config library didn't answer. Try again.";
	}
	public static boolean ok(JsonObject reply) {
		return reply != null && reply.has("ok") && reply.get("ok").getAsBoolean();
	}

	// ------------------------------------------------------------------ requests

	/** A request that needs a signed-in player: signs in first if needed, and once more if the token was refused. */
	private static CompletableFuture<JsonObject> signedIn(String method, String path, JsonObject body) {
		return signIn(false).thenCompose(t -> t == null ? CompletableFuture.completedFuture(failure(lastSignInError))
				: send(method, path, body, t).thenCompose(r -> !"signed-out".equals(str(r, "error")) ? CompletableFuture.completedFuture(r)
						: signIn(true).thenCompose(t2 -> t2 == null ? CompletableFuture.completedFuture(failure(lastSignInError))
								: send(method, path, body, t2))));
	}

	private static CompletableFuture<JsonObject> send(String method, String path, JsonObject body, String bearer) {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(BASE + path)).timeout(Duration.ofSeconds(15))
				.header("Accept", "application/json").header("User-Agent", "Feint Client");
		if (bearer != null) {
			request.header("Authorization", "Bearer " + bearer);
		}
		if ("POST".equals(method)) {
			request.header("Content-Type", "application/json")
					.POST(HttpRequest.BodyPublishers.ofString(body == null ? "{}" : body.toString(), StandardCharsets.UTF_8));
		} else {
			request.GET();
		}
		return HTTP.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
				.thenApply(ConfigLibrary::parse)
				.exceptionally(e -> failure("Couldn't reach the config library. Check your connection and try again."));
	}

	private static JsonObject parse(HttpResponse<String> response) {
		try {
			JsonObject reply = JsonParser.parseString(response.body()).getAsJsonObject();
			if (!reply.has("ok")) {
				reply.addProperty("ok", false);
			}
			return reply;
		} catch (RuntimeException e) {
			return failure(response.statusCode() == 413 ? "That config is too big to publish."
					: "The config library had a problem (" + response.statusCode() + "). Try again soon.");
		}
	}

	// ------------------------------------------------------------------ signing in

	private static volatile String lastSignInError = "Sign in with a Microsoft account to do that.";

	/** The saved token for the account that's playing, if there is one. */
	private static String currentToken() {
		User user = Minecraft.getInstance().getUser();
		String owner = user == null || user.getProfileId() == null ? null : user.getProfileId().toString();
		synchronized (TOKEN_LOCK) {
			if (token == null || !java.util.Objects.equals(owner, tokenOwner)) {
				readSaved(owner);
			}
			return owner != null && owner.equals(tokenOwner) ? token : null;
		}
	}

	/** The sign-in token (null if signing in failed; lastSignInError says why). {@code fresh} ignores the saved one. */
	private static CompletableFuture<String> signIn(boolean fresh) {
		if (!fresh) {
			String saved = currentToken();
			if (saved != null) {
				return CompletableFuture.completedFuture(saved);
			}
		}
		User user = Minecraft.getInstance().getUser();
		String access = user == null ? null : user.getAccessToken();
		if (user == null || user.getProfileId() == null || access == null || access.isBlank() || access.length() < 32) {
			lastSignInError = "Publishing, voting and commenting need a Microsoft account. Sign in with one in the launcher.";
			return CompletableFuture.completedFuture(null);
		}
		String owner = user.getProfileId().toString();
		return send("POST", "/auth/start", new JsonObject(), null).thenCompose(start -> {
			if (!ok(start)) {
				lastSignInError = reason(start);
				return CompletableFuture.completedFuture(null);
			}
			String serverId = str(start, "serverId");
			JsonObject join = new JsonObject();
			join.addProperty("accessToken", access);
			join.addProperty("selectedProfile", owner.replace("-", ""));
			join.addProperty("serverId", serverId);
			HttpRequest request = HttpRequest.newBuilder(URI.create(MOJANG_JOIN)).timeout(Duration.ofSeconds(15))
					.header("Content-Type", "application/json")
					.POST(HttpRequest.BodyPublishers.ofString(join.toString(), StandardCharsets.UTF_8)).build();
			return HTTP.sendAsync(request, HttpResponse.BodyHandlers.discarding()).handle((response, error) -> {
				if (error != null) {
					lastSignInError = "Couldn't reach Mojang to check your account. Try again soon.";
					return false;
				}
				if (response.statusCode() / 100 != 2) {
					lastSignInError = response.statusCode() == 403
							? "Mojang turned down your account's sign-in. Restart the game from the launcher and try again."
							: "Mojang couldn't check your account right now (" + response.statusCode() + "). Try again soon.";
					return false;
				}
				return true;
			}).thenCompose(joined -> {
				if (!joined) {
					return CompletableFuture.completedFuture(null);
				}
				JsonObject finish = new JsonObject();
				finish.addProperty("name", user.getName());
				finish.addProperty("serverId", serverId);
				return send("POST", "/auth/finish", finish, null).thenApply(r -> {
					if (!ok(r)) {
						lastSignInError = reason(r);
						return null;
					}
					String fresh2 = str(r, "token");
					synchronized (TOKEN_LOCK) {
						token = fresh2;
						tokenOwner = owner;
						writeSaved(owner, fresh2);
					}
					return fresh2;
				});
			});
		});
	}

	private static Path savedFile() {
		return FabricLoader.getInstance().getConfigDir().resolve("feintcore").resolve("library-token.json");
	}

	private static void readSaved(String owner) {
		token = null;
		tokenOwner = null;
		try {
			JsonObject saved = JsonParser.parseString(Files.readString(savedFile())).getAsJsonObject();
			if (owner != null && owner.equals(str(saved, "account"))) {
				token = str(saved, "token");
				tokenOwner = owner;
			}
		} catch (Exception ignored) {
			// no saved sign-in yet
		}
	}

	private static void writeSaved(String owner, String value) {
		try {
			JsonObject saved = new JsonObject();
			saved.addProperty("account", owner);
			saved.addProperty("token", value);
			Files.createDirectories(savedFile().getParent());
			Files.writeString(savedFile(), saved.toString());
		} catch (Exception ignored) {
			// it's kept in memory for this session either way
		}
	}

	// ------------------------------------------------------------------ small helpers

	private static JsonObject failure(String message) {
		JsonObject o = new JsonObject();
		o.addProperty("ok", false);
		o.addProperty("message", message);
		return o;
	}

	private static String str(JsonObject o, String key) {
		return o != null && o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
	}

	private static String enc(String s) {
		return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
	}
}
