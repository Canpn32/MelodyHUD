
package com.melodyhud.client;

import java.awt.Desktop;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

public final class SpotifyAuth {

    private static final String REDIRECT_URI =
            "http://127.0.0.1:8888/callback";

    private static String codeVerifier;
    private static String state;
    private static HttpServer server;

    private SpotifyAuth() {}

    public static String getCodeVerifier() {
        return codeVerifier;
    }

    public static CompletableFuture<String> authorize(String clientId) {
        CompletableFuture<String> result = new CompletableFuture<>();

        try {
            codeVerifier = generateRandomString(64);
            state = generateRandomString(32);

            String challenge = generateCodeChallenge(codeVerifier);

            server = HttpServer.create(
                    new java.net.InetSocketAddress("127.0.0.1", 8888), 0
            );

            server.createContext("/callback", exchange -> {
                handleCallback(exchange, result);
            });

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

            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(url));
            } else {
                throw new IllegalStateException(
                        "Tarayıcı otomatik açılamadı. URL: " + url
                );
            }

        } catch (Exception e) {
            stopServer();
            result.completeExceptionally(e);
        }

        return result;
    }

    private static void handleCallback(
            HttpExchange exchange,
            CompletableFuture<String> result
    ) {
        try {
            String query = exchange.getRequestURI().getRawQuery();

            if (query == null) {
                throw new IllegalStateException("Spotify callback boş.");
            }

            String receivedState = getParameter(query, "state");
            String code = getParameter(query, "code");
            String error = getParameter(query, "error");

            if (error != null) {
                throw new IllegalStateException(
                        "Spotify yetkilendirme hatası: " + error
                );
            }

            if (receivedState == null || !receivedState.equals(state)) {
                throw new SecurityException("State doğrulaması başarısız.");
            }

            if (code == null || code.isBlank()) {
                throw new IllegalStateException(
                        "Spotify yetkilendirme kodu alınamadı."
                );
            }

            sendResponse(
                    exchange,
                    "Spotify bağlantısı başarılı! Bu pencereyi kapatabilirsin."
            );

            result.complete(code);

        } catch (Exception e) {
            try {
                sendResponse(exchange, "Spotify bağlantısı başarısız.");
            } catch (Exception ignored) {}

            result.completeExceptionally(e);

        } finally {
            stopServer();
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

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        byte[] hash = digest.digest(
                verifier.getBytes(StandardCharsets.US_ASCII)
        );

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(hash);
    }

    private static String getParameter(String query, String name) {
        for (String part : query.split("&")) {
            String[] pair = part.split("=", 2);

            if (pair.length == 2
                    && URLDecoder.decode(
                        pair[0], StandardCharsets.UTF_8
                    ).equals(name)) {

                return URLDecoder.decode(
                        pair[1], StandardCharsets.UTF_8
                );
            }
        }

        return null;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static void sendResponse(
            HttpExchange exchange,
            String message
    ) throws Exception {

        byte[] bytes = (
                "<html><meta charset='UTF-8'><body>"
                + "<h2>" + message + "</h2>"
                + "</body></html>"
        ).getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type", "text/html; charset=UTF-8"
        );

        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static void stopServer() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }
}
