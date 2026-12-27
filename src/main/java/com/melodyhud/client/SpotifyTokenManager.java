
package com.melodyhud.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

public final class SpotifyTokenManager {

    private static final String TOKEN_URL =
            "https://accounts.spotify.com/api/token";

    private static final HttpClient HTTP =
            HttpClient.newHttpClient();

    private static volatile String accessToken = "";
    private static volatile String refreshToken = "";
    private static volatile Instant expiresAt = Instant.EPOCH;

    private SpotifyTokenManager() {}

    public static synchronized void setTokens(
            String access, String refresh, int expiresIn) {

        accessToken = access;
        refreshToken = refresh;
        expiresAt = Instant.now().plusSeconds(expiresIn);

        SpotifyClient.setAccessToken(accessToken);
    }

    public static String getAccessToken() {
        return accessToken;
    }

    public static boolean isAuthenticated() {
        return !accessToken.isBlank();
    }

    public static boolean isExpired() {
        return Instant.now().isAfter(expiresAt.minusSeconds(60));
    }

    public static CompletableFuture<Void> exchangeCode(
            String clientId,
            String code,
            String codeVerifier) {

        String body = form(
                "client_id", clientId,
                "grant_type", "authorization_code",
                "code", code,
                "redirect_uri", "http://127.0.0.1:8888/callback",
                "code_verifier", codeVerifier
        );

        return sendTokenRequest(body);
    }

    public static CompletableFuture<Void> refresh(
            String clientId) {

        if (refreshToken.isBlank()) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Refresh token missing")
            );
        }

        String body = form(
                "client_id", clientId,
                "grant_type", "refresh_token",
                "refresh_token", refreshToken
        );

        return sendTokenRequest(body);
    }

    private static CompletableFuture<Void> sendTokenRequest(
            String body) {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(TOKEN_URL))
                .header("Content-Type",
                        "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        return HTTP.sendAsync(
                request,
                HttpResponse.BodyHandlers.ofString()
        ).thenAccept(response -> {

            if (response.statusCode() < 200 ||
                    response.statusCode() >= 300) {

                throw new RuntimeException(
                        "Spotify token error: HTTP "
                                + response.statusCode()
                );
            }

            JsonObject json = JsonParser.parseString(
                    response.body()
            ).getAsJsonObject();

            String access = json.get("access_token").getAsString();

            String refresh = json.has("refresh_token")
                    ? json.get("refresh_token").getAsString()
                    : refreshToken;

            int expires = json.get("expires_in").getAsInt();

            setTokens(access, refresh, expires);
        });
    }

    private static String form(String... values) {
        StringBuilder result = new StringBuilder();

        for (int i = 0; i < values.length; i += 2) {
            if (result.length() > 0) {
                result.append("&");
            }

            result.append(encode(values[i]))
                    .append("=")
                    .append(encode(values[i + 1]));
        }

        return result.toString();
    }

    private static String encode(String value) {
        return URLEncoder.encode(
                value,
                StandardCharsets.UTF_8
        );
    }
}
