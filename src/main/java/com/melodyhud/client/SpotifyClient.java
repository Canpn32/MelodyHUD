
package com.melodyhud.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

public final class SpotifyClient {

    private static final String API =
            "https://api.spotify.com/v1";

    private static final HttpClient HTTP =
            HttpClient.newHttpClient();

    private static volatile String accessToken = "";

    private SpotifyClient() {}

    public static void setAccessToken(String token) {
        accessToken = token == null ? "" : token;
    }

    public static boolean isConnected() {
        return !accessToken.isBlank();
    }

    private static HttpRequest.Builder request(String endpoint) {
        return HttpRequest.newBuilder()
                .uri(URI.create(API + endpoint))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json");
    }

    public static CompletableFuture<JsonObject> getCurrentlyPlaying() {
        HttpRequest request = request("/me/player/currently-playing")
                .GET()
                .build();

        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() == 204) {
                        return null;
                    }

                    checkResponse(response.statusCode(), response.body());

                    return JsonParser.parseString(response.body())
                            .getAsJsonObject();
                });
    }

    public static CompletableFuture<JsonObject> getPlaybackState() {
        HttpRequest request = request("/me/player")
                .GET()
                .build();

        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() == 204) return null;

                    checkResponse(response.statusCode(), response.body());

                    return JsonParser.parseString(response.body())
                            .getAsJsonObject();
                });
    }

    public static CompletableFuture<Void> playPause(boolean playing) {
        String endpoint = playing ? "/me/player/pause" : "/me/player/play";
        return sendControl(endpoint, "PUT");
    }

    public static CompletableFuture<Void> next() {
        return sendControl("/me/player/next", "POST");
    }

    public static CompletableFuture<Void> previous() {
        return sendControl("/me/player/previous", "POST");
    }

    public static CompletableFuture<Void> seek(int positionMs) {
        String endpoint = "/me/player/seek?position_ms="
                + Math.max(0, positionMs);

        return sendControl(endpoint, "PUT");
    }

    public static CompletableFuture<Void> setVolume(int volume) {
        int safeVolume = Math.max(0, Math.min(100, volume));

        return sendControl(
                "/me/player/volume?volume_percent=" + safeVolume,
                "PUT"
        );
    }

    private static CompletableFuture<Void> sendControl(
            String endpoint, String method) {

        HttpRequest request = request(endpoint)
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();

        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    checkResponse(response.statusCode(), response.body());
                    return null;
                });
    }

    private static void checkResponse(int status, String body) {
        if (status < 200 || status >= 300) {
            throw new RuntimeException(
                    "Spotify API error: HTTP " + status + " - " + body
            );
        }
    }

    public static CompletableFuture<JsonObject> searchTrack(String query) {
        String encoded = URLEncoder.encode(
                query, StandardCharsets.UTF_8);

        HttpRequest request = request(
                "/search?type=track&limit=5&q=" + encoded)
                .GET()
                .build();

        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    checkResponse(response.statusCode(), response.body());
                    return JsonParser.parseString(response.body())
                            .getAsJsonObject();
                });
    }
}
