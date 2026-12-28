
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
        [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
        $OutputEncoding = New-Object System.Text.UTF8Encoding($false)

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

                $generic = $method.MakeGenericMethod($resultType)
                $task = $generic.Invoke($null, @($operation))
                return $task.GetAwaiter().GetResult()
            }

            $managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]
            $manager = Wait-WinRT $managerType::RequestAsync() $managerType

            $session = $manager.GetCurrentSession()

            if ($null -eq $session) {
                [Console]::Out.WriteLine("MELODY_STATUS:NO_SESSION")
                exit 0
            }

            $propsType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType=WindowsRuntime]
            $props = Wait-WinRT $session.TryGetMediaPropertiesAsync() $propsType

            $playback = $session.GetPlaybackInfo()
            $timeline = $session.GetTimelineProperties()

            $artwork = ''
            $artworkSize = 0

            try {
                if ($null -ne $props.Thumbnail) {
                    $streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType=WindowsRuntime]
                    $stream = Wait-WinRT $props.Thumbnail.OpenReadAsync() $streamType

                    if ($stream.Size -gt 0 -and $stream.Size -le 2097152) {
                        $size = [uint32]$stream.Size

                        $readerType = [Windows.Storage.Streams.DataReader, Windows.Storage.Streams, ContentType=WindowsRuntime]
                        $reader = $readerType::new($stream.GetInputStreamAt(0))

                        [void](Wait-WinRT $reader.LoadAsync($size) ([uint32]))

                        $bytes = New-Object byte[] $size
                        $reader.ReadBytes($bytes)

                        $artworkSize = $bytes.Length
                        $artwork = [Convert]::ToBase64String($bytes)

                        $reader.Dispose()
                    }
                }
            } catch {
                [Console]::Error.WriteLine("MELODY_ARTWORK_ERROR:" + $_.Exception.Message)
                $artwork = ''
            }

            [Console]::Error.WriteLine("MELODY_ARTWORK_SIZE:" + $artworkSize)

            $result = @{
                title = [string]$props.Title
                artist = [string]$props.Artist
                album = [string]$props.AlbumTitle
                source = [string]$session.SourceAppUserModelId
                playing = ($playback.PlaybackStatus.ToString() -eq 'Playing')
                position = [math]::Max(0, [int]$timeline.Position.TotalSeconds)
                duration = [math]::Max(0, [int]$timeline.EndTime.TotalSeconds)
                artwork = $artwork
            }

            $json = ConvertTo-Json -InputObject $result -Compress -Depth 4
            [Console]::Out.WriteLine("MELODY_JSON:" + $json)

        } catch {
            [Console]::Error.WriteLine("MELODY_ERROR:" + $_.Exception.ToString())
            exit 1
        }
        """;

    private WindowsMediaClient() {
    }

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

                        } else if (!line.isBlank()) {
                            errors.append(line).append('\n');
                        }
                    }
                }

                System.err.println(
                        "[MelodyHUD] Windows medya tanılama:\n" + errors
                );

                if (process.exitValue() != 0) {
                    throw new RuntimeException(errors.toString());
                }

                if (jsonLine == null || jsonLine.isBlank()) {
                    if (errors.toString().contains("NO_SESSION")) {
                        return null;
                    }

                    throw new RuntimeException(
                            "Medya JSON sonucu alınamadı: " + errors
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
