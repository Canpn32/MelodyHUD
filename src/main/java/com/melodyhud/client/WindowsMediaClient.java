
package com.melodyhud.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class WindowsMediaClient {

    private static final String SCRIPT = """
        $ErrorActionPreference = 'Stop'
        [Console]::OutputEncoding = [System.Text.Encoding]::UTF8

        try {
            Add-Type -AssemblyName System.Runtime.WindowsRuntime

            function Wait-WinRT($operation, $resultType) {
                $method = [System.WindowsRuntimeSystemExtensions].GetMethods() |
                    Where-Object {
                        $_.Name -eq 'AsTask' -and
                        $_.IsGenericMethod -and
                        $_.GetParameters().Count -eq 1
                    } |
                    Select-Object -First 1

                if ($null -eq $method) {
                    throw 'AsTask metodu bulunamadı.'
                }

                $generic = $method.MakeGenericMethod($resultType)
                $task = $generic.Invoke($null, @($operation))

                return $task.GetAwaiter().GetResult()
            }

            $managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]

            $managerOperation = $managerType::RequestAsync()
            $manager = Wait-WinRT $managerOperation $managerType

            if ($null -eq $manager) {
                Write-Output 'NO_MANAGER'
                exit 0
            }

            $session = $manager.GetCurrentSession()

            if ($null -eq $session) {
                Write-Output 'NO_SESSION'
                exit 0
            }

            $propsType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType=WindowsRuntime]

            $propsOperation = $session.TryGetMediaPropertiesAsync()
            $props = Wait-WinRT $propsOperation $propsType

            $playback = $session.GetPlaybackInfo()
            $timeline = $session.GetTimelineProperties()

            $result = @{
                title = [string]$props.Title
                artist = [string]$props.Artist
                album = [string]$props.AlbumTitle
                source = [string]$session.SourceAppUserModelId
                playing = ($playback.PlaybackStatus.ToString() -eq 'Playing')
                position = [math]::Max(0, [int]$timeline.Position.TotalSeconds)
                duration = [math]::Max(0, [int]$timeline.EndTime.TotalSeconds)
            }

            $json = ConvertTo-Json -InputObject $result -Compress -Depth 4
            [Console]::Out.WriteLine("MELODY_JSON:" + $json)

        } catch {
            [Console]::Error.WriteLine("MELODY_ERROR:" + $_.Exception.ToString())
            exit 1
        }
        """;

    private WindowsMediaClient() {}

    public static CompletableFuture<JsonObject> getCurrentlyPlaying() {

        return CompletableFuture.supplyAsync(() -> {

            try {
                String encodedScript = Base64.getEncoder().encodeToString(
                    SCRIPT.getBytes(StandardCharsets.UTF_16LE)
                );

                Process process = new ProcessBuilder(
                    "powershell.exe",
                    "-NoProfile",
                    "-NonInteractive",
                    "-EncodedCommand",
                    encodedScript
                ).redirectErrorStream(true).start();

                boolean finished = process.waitFor(15, TimeUnit.SECONDS);

                if (!finished) {
                    process.destroyForcibly();
                    throw new RuntimeException(
                        "Windows medya isteği zaman aşımına uğradı."
                    );
                }

                String jsonLine = null;
                StringBuilder errors = new StringBuilder();

                try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                        process.getInputStream(),
                        StandardCharsets.UTF_8
                    )
                )) {

                    String line;

                    while ((line = reader.readLine()) != null) {

                        if (line.startsWith("MELODY_JSON:")) {
                            jsonLine = line.substring(
                                "MELODY_JSON:".length()
                            ).trim();
                        } else if (line.startsWith("MELODY_ERROR:")) {
                            errors.append(line).append('\n');
                        } else if (!line.isBlank()) {
                            errors.append(line).append('\n');
                        }
                    }
                }

                if (process.exitValue() != 0) {
                    throw new RuntimeException(errors.toString());
                }

                if (jsonLine == null || jsonLine.isBlank()) {
                    if (errors.toString().contains("NO_SESSION")) {
                        return null;
                    }

                    throw new RuntimeException(
                        "PowerShell JSON sonucu döndürmedi: " + errors
                    );
                }

                return JsonParser.parseString(jsonLine).getAsJsonObject();

            } catch (Exception e) {
                throw new RuntimeException(
                    "Windows medya bilgisi okunamadı: " + e.getMessage(),
                    e
                );
            }
        });
    }
}
