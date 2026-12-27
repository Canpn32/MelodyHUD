
package com.melodyhud.client;

import java.util.concurrent.CompletableFuture;

public final class SpotifyLogin {

    private SpotifyLogin() {}

    public static CompletableFuture<Void> connect(String clientId) {

        return SpotifyAuth.authorize(clientId)
                .thenCompose(code -> {
                    String verifier = SpotifyAuth.getCodeVerifier();

                    if (verifier == null || verifier.isBlank()) {
                        return CompletableFuture.failedFuture(
                                new IllegalStateException(
                                        "Spotify PKCE doğrulayıcısı bulunamadı."
                                )
                        );
                    }

                    return SpotifyTokenManager.exchangeCode(
                            clientId,
                            code,
                            verifier
                    );
                });
    }
}
