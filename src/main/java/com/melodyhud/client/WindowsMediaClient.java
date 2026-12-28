
package com.melodyhud.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class WindowsMediaClient {

    private static final String POWERSHELL =
            "powershell.exe";

    private static final String SCRIPT =
            "Add-Type -AssemblyName System.Runtime.WindowsRuntime; " +
            "$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]; " +
            "$manager = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync().GetAwaiter().GetResult(); " +
            "$session = $manager.GetCurrentSession(); " +
            "if ($null -eq $session) { exit 0 }; " +
            "$props = $session.TryGetMediaPropertiesAsync().GetAwaiter().GetResult(); " +
            "$info = @{ title=$props.Title; artist=$props.Artist; album=$props.AlbumTitle }; " +
            "$info | ConvertTo-Json -Compress";

    private WindowsMediaClient() {}

    public static CompletableFuture<JsonObject> getCurrentlyPlaying() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Process process = new ProcessBuilder(
                        POWERSHELL,
                        "-NoProfile",
                        "-NonInteractive",
                        "-Command",
                        SCRIPT
                ).redirectErrorStream(true).start();

                boolean finished = process.waitFor(
                        5, TimeUnit.SECONDS
                );

                if (!finished) {
                    process.destroyForcibly();
                    throw new RuntimeException(
                            "Windows medya isteği zaman aşımına uğradı."
                    );
                }

                StringBuilder output = new StringBuilder();

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                process.getInputStream(),
                                StandardCharsets.UTF_8
                        ))) {

                    String line;

                    while ((line = reader.readLine()) != null) {
                        output.append(line);
                    }
                }

                if (process.exitValue() != 0) {
                    throw new RuntimeException(
                            "Windows medya sistemi hata verdi: " + output
                    );
                }

                if (output.toString().isBlank()) {
                    return null;
                }

                return JsonParser.parseString(
                        output.toString()
                ).getAsJsonObject();

            } catch (Exception e) {
                throw new RuntimeException(
                        "Windows medya bilgisi okunamadı.", e
                );
            }
        });
    }
}
