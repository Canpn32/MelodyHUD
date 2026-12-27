
package com.melodyhud.client;

import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;

public final class SpotifyAuth {

    private static final String REDIRECT_URI =
            "http://127.0.0.1:8888/callback";

    private static final String AUTH_URL =
            "https://accounts.spotify.com/authorize";

    private static final String SCOPES =
            "user-read-currently-playing user-read-playback-state " +
            "user-modify-playback-state";

    private static HttpServer server;

    private static String codeVerifier;
    private static String state;

    private SpotifyAuth() {}

    public static CompletableFuture<String> login(String clientId) {
        CompletableFuture<String> result = new CompletableFuture<>();

        try {
            codeVerifier = randomString(64);
            state = randomString(32);

            String challenge = Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(codeVerifier.getBytes(StandardCharsets.UTF_8))
                    );

            server = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", 8888), 0
            );

            server.createContext("/callback", exchange -> {
                String query = exchange.getRequestURI().getRawQuery();

                String receivedState = getParameter(query, "state");
                String code = getParameter(query, "code");
                String error = getParameter(query, "error");

                String response;

                if (error != null) {
                    response = "Spotify authorization failed. You can close this window.";
                    result.completeExceptionally(new IOException(error));
                } else if (code == null || !state.equals(receivedState)) {
                    response = "Invalid Spotify authorization response.";
                    result.completeExceptionally(new IOException("Invalid OAuth state"));
                } else {
                    response = "MelodyHUD connected! You can close this window.";
                    result.complete(code);
                }

                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set(
                        "Content-Type", "text/plain; charset=UTF-8"
                );
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();

                stopServer();
            });

            server.start();

            String url = AUTH_URL
                    + "?client_id=" + encode(clientId)
                    + "&response_type=code"
                    + "&redirect_uri=" + encode(REDIRECT_URI)
                    + "&code_challenge_method=S256"
                    + "&code_challenge=" + encode(challenge)
                    + "&state=" + encode(state)
                    + "&scope=" + encode(SCOPES);

            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(url));
            } else {
                throw new IOException("Cannot open browser automatically.");
            }

        } catch (Exception exception) {
            stopServer();
            result.completeExceptionally(exception);
        }

        return result;
    }

    private static String randomString(int length) {
        byte[] bytes = new byte[length];
        new SecureRandom().nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String getParameter(String query, String key) {
        if (query == null) return null;

        for (String part : query.split("&")) {
            String[] pair = part.split("=", 2);

            if (pair.length == 2 &&
                    URLDecoder.decode(pair[0], StandardCharsets.UTF_8).equals(key)) {
                return URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            }
        }

        return null;
    }

    private static synchronized void stopServer() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }
}
