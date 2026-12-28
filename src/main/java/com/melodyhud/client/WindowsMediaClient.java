
package com.melodyhud.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class WindowsMediaClient {

    private static final String SCRIPT =
            "try { " +
            "Add-Type -AssemblyName System.Runtime.WindowsRuntime -ErrorAction Stop; " +
            "$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]; " +
            "$manager = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync().GetAwaiter().GetResult(); " +
            "$session = $manager.GetCurrentSession(); " +
            "if ($null -eq $session) { Write-Output 'NO_SESSION'; exit 0 }; " +
            "$props = $session.TryGetMediaPropertiesAsync().GetAwaiter().GetResult(); " +
            "$info = @{ title=$props.Title; artist=$props.Artist; album=$props.AlbumTitle }; " +
            "$info | ConvertTo-Json -Compress " +
            "} catch { Write-Error $_.Exception.ToString(); exit 1 }";

    private WindowsMediaClient() {}

    public static CompletableFuture<JsonObject> getCurrentlyPlaying() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Process process = new ProcessBuilder(
                        "powershell.exe",
                        "-NoProfile",
                        "-ExecutionPolicy", "Bypass",
                        "-Command",
                        SCRIPT
                ).redirectErrorStream(true).start();

                boolean finished = process.waitFor(10, TimeUnit.SECONDS);

                if (!finished) {
                    process.destroyForcibly();
                    throw new RuntimeException("PowerShell zaman aşımına uğradı.");
                }

                StringBuilder output = new StringBuilder();

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                process.getInputStream(),
                                StandardCharsets.UTF_8
                        ))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        output.append(line).append("\n");
                    }
                }

                String result = output.toString().trim();

                if (process.exitValue() != 0) {
                    throw new RuntimeException(result);
                }

                if (result.isBlank() || result.equals("NO_SESSION")) {
                    return null;
                }

                return JsonParser.parseString(result).getAsJsonObject();

            } catch (Exception e) {
                throw new RuntimeException(
                        "Windows medya bilgisi okunamadı: " +
                        e.getMessage(), e
                );
            }
        });
    }
}
