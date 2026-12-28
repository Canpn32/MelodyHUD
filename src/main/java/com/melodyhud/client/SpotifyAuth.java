
package com.melodyhud.client;

import net.minecraft.Util;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class SpotifyAuth {

    private static final String REDIRECT_URI =
            "http://127.0.0.1:8888/callback";

    private static String codeVerifier;
    private static String state;

    private static HttpServer server;

    private SpotifyAuth() {}

    public static synchronized String getCodeVerifier() {
        return codeVerifier;
    }

    public static synchronized CompletableFuture<String> authorize(
            String clientId
    ) {
        CompletableFuture<String> result = new CompletableFuture<>();

        try {
            if (clientId == null || clientId.isBlank()) {
                throw new IllegalArgumentException("Client ID boş olamaz.");
            }

            if (server != null) {
                stopServer();
            }

            codeVerifier = generateRandomString(64);
            state = generateRandomString(32);

            String challenge = generateCodeChallenge(codeVerifier);

            server = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", 8888),
                    0
            );

            server.createContext("/callback", exchange ->
                    handleCallback(exchange, result)
            );

            server.start();

            String url = "https://accounts.spotify.com/authorize"
                    + "?client_id=" + encode(clientId)
                    + "&response_type=code"
                    + "&redirect_uri=" + encode(REDIRECT_URI)
                    + "&code_challenge_method=S256"
                    + "&code_challenge=" + encode(challenge)
                    + "&state=" + encode(state)
                    + "&scope=" + encode(
                    "user-read-playback-state "
                    + "user-modify-playback-state "
                    + "user-read-currently-playing"
            );

            // Minecraft'ın kendi bağlantı açma sistemi.
            Util.getPlatform().openUri(url);

        } catch (Exception e) {
            stopServer();
            result.completeExceptionally(e);
        }

        return result;
    }

    private static void handleCallback(
            HttpExchange exchange,
            CompletableFuture<String> result
    ) throws IOException {

        try {
            String query = exchange.getRequestURI().getRawQuery();

            Map<String, String> params = parseQuery(query);

            String receivedState = params.get("state");
            String code = params.get("code");
            String error = params.get("error");

            if (error != null) {
                sendResponse(exchange,
                        "Spotify yetkilendirmesi reddedildi.");
                result.completeExceptionally(
                        new RuntimeException(error)
                );
                return;
            }

            if (receivedState == null
                    || !receivedState.equals(state)) {

                sendResponse(exchange,
                        "Güvenlik doğrulaması başarısız.");
                result.completeExceptionally(
                        new SecurityException("OAuth state uyuşmuyor.")
                );
                return;
            }

            if (code == null || code.isBlank()) {
                sendResponse(exchange,
                        "Spotify giriş kodu alınamadı.");
                result.completeExceptionally(
                        new RuntimeException("Authorization code missing.")
                );
                return;
            }

            sendResponse(exchange,
                    "MelodyHUD bağlantısı başarılı! Oyuna dönebilirsin.");

            result.complete(code);

        } catch (Exception e) {
            result.completeExceptionally(e);
        } finally {
            stopServer();
        }
    }

    private static Map<String, String> parseQuery(String query) {
        java.util.Map<String, String> map =
                new java.util.HashMap<>();

        if (query == null || query.isBlank()) {
            return map;
        }

        for (String part : query.split("&")) {
            String[] pair = part.split("=", 2);

            String key = URLDecoder.decode(
                    pair[0],
                    StandardCharsets.UTF_8
            );

            String value = pair.length > 1
                    ? URLDecoder.decode(
                            pair[1],
                            StandardCharsets.UTF_8
                    )
                    : "";

            map.put(key, value);
        }

        return map;
    }

    private static void sendResponse(
            HttpExchange exchange,
            String message
    ) throws IOException {

        byte[] response = (
                "<html><meta charset='UTF-8'>"
                + "<body style='font-family:sans-serif;"
                + "background:#171717;color:white;"
                + "text-align:center;padding:50px'>"
                + "<h2>" + message + "</h2>"
                + "<p>Bu sekmeyi kapatabilirsin.</p>"
                + "</body></html>"
        ).getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "text/html; charset=UTF-8"
        );

        exchange.sendResponseHeaders(200, response.length);

        try (var output = exchange.getResponseBody()) {
            output.write(response);
        }
    }

    private static String generateRandomString(int length) {
        byte[] bytes = new byte[length];

        new SecureRandom().nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    private static String generateCodeChallenge(String verifier)
            throws Exception {

        MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

        byte[] hash = digest.digest(
                verifier.getBytes(StandardCharsets.US_ASCII)
        );

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(hash);
    }

    private static String encode(String value) {
        return URLEncoder.encode(
                value,
                StandardCharsets.UTF_8
        );
    }

    private static synchronized void stopServer() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }
}
