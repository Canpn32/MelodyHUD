
package com.melodyhud.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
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

                    $stream.Dispose()
                }
            }
            catch {
                [Console]::Error.WriteLine("MELODY_ARTWORK_ERROR:" + $_.Exception.ToString())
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

        }
        catch {
            [Console]::Error.WriteLine("MELODY_ERROR:" + $_.Exception.ToString())
            exit 1
        }
        """;

    private static final String CONTROL_SCRIPT = """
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
                [Console]::Out.WriteLine("MELODY_CONTROL:false")
                exit 0
            }

            $action = "__ACTION__"
            $result = $false

            switch ($action) {
                "playpause" {
                    $result = Wait-WinRT $session.TryTogglePlayPauseAsync() ([bool])
                }
                "next" {
                    $result = Wait-WinRT $session.TrySkipNextAsync() ([bool])
                }
                "previous" {
                    $result = Wait-WinRT $session.TrySkipPreviousAsync() ([bool])
                }
                default {
                    throw "Bilinmeyen medya komutu: $action"
                }
            }

            [Console]::Out.WriteLine("MELODY_CONTROL:" + $result.ToString().ToLower())

        }
        catch {
            [Console]::Error.WriteLine("MELODY_CONTROL_ERROR:" + $_.Exception.ToString())
            exit 1
        }
        """;

    private WindowsMediaClient() {
    }

    public static CompletableFuture<JsonObject> getCurrentlyPlaying() {
        return CompletableFuture.supplyAsync(() -> {

            Process process = null;

            try {
                String encodedScript = Base64.getEncoder().encodeToString(
                        SCRIPT.getBytes(StandardCharsets.UTF_16LE)
                );

                process = new ProcessBuilder(
                        "powershell.exe",
                        "-NoLogo",
                        "-NoProfile",
                        "-NonInteractive",
                        "-EncodedCommand",
                        encodedScript
                ).redirectErrorStream(true).start();

                Process currentProcess = process;

                CompletableFuture<String> outputFuture =
                        CompletableFuture.supplyAsync(() -> {
                            try {
                                return new String(
                                        currentProcess.getInputStream().readAllBytes(),
                                        StandardCharsets.UTF_8
                                );
                            } catch (IOException e) {
                                throw new RuntimeException(e);
                            }
                        });

                boolean finished = process.waitFor(30, TimeUnit.SECONDS);

                if (!finished) {
                    process.destroyForcibly();
                    throw new RuntimeException(
                            "Windows medya isteği 30 saniyede tamamlanmadı."
                    );
                }

                String output = outputFuture.get(5, TimeUnit.SECONDS);

                String jsonLine = null;
                StringBuilder diagnostics = new StringBuilder();

                for (String line : output.split("\\R")) {
                    if (line.startsWith("MELODY_JSON:")) {
                        jsonLine = line.substring("MELODY_JSON:".length()).trim();
                    } else if (!line.isBlank()) {
                        diagnostics.append(line).append('\n');
                    }
                }

                System.err.println(
                        "[MelodyHUD] Windows medya tanılama:\n" + diagnostics
                );

                if (process.exitValue() != 0) {
                    throw new RuntimeException(
                            "PowerShell hatası:\n" + diagnostics
                    );
                }

                if (jsonLine == null || jsonLine.isBlank()) {
                    if (diagnostics.toString().contains("NO_SESSION")) {
                        return null;
                    }

                    throw new RuntimeException(
                            "Medya JSON sonucu alınamadı:\n" + diagnostics
                    );
                }

                JsonObject result =
                        JsonParser.parseString(jsonLine).getAsJsonObject();

                String artwork = result.has("artwork")
                        ? result.get("artwork").getAsString()
                        : "";

                System.out.println(
                        "[MelodyHUD] Alınan albüm kapağı Base64 uzunluğu: "
                                + artwork.length()
                );

                return result;

            } catch (Exception e) {

                if (process != null && process.isAlive()) {
                    process.destroyForcibly();
                }

                Throwable cause = e;

                while (cause.getCause() != null) {
                    cause = cause.getCause();
                }

                throw new RuntimeException(
                        "Windows medya bilgisi okunamadı: "
                                + cause.getMessage(),
                        e
                );
            }
        });
    }

    public static CompletableFuture<Boolean> togglePlayPause() {
        return runControl("playpause");
    }

    public static CompletableFuture<Boolean> skipNext() {
        return runControl("next");
    }

    public static CompletableFuture<Boolean> skipPrevious() {
        return runControl("previous");
    }

    private static CompletableFuture<Boolean> runControl(String action) {
        return CompletableFuture.supplyAsync(() -> {

            Process process = null;

            try {
                String script = CONTROL_SCRIPT.replace("__ACTION__", action);

                String encodedScript = Base64.getEncoder().encodeToString(
                        script.getBytes(StandardCharsets.UTF_16LE)
                );

                process = new ProcessBuilder(
                        "powershell.exe",
                        "-NoLogo",
                        "-NoProfile",
                        "-NonInteractive",
                        "-EncodedCommand",
                        encodedScript
                ).redirectErrorStream(true).start();

                Process currentProcess = process;

                CompletableFuture<String> outputFuture =
                        CompletableFuture.supplyAsync(() -> {
                            try {
                                return new String(
                                        currentProcess.getInputStream().readAllBytes(),
                                        StandardCharsets.UTF_8
                                );
                            } catch (IOException e) {
                                throw new RuntimeException(e);
                            }
                        });

                boolean finished = process.waitFor(15, TimeUnit.SECONDS);

                if (!finished) {
                    process.destroyForcibly();
                    throw new RuntimeException(
                            "Medya kontrol isteği zaman aşımına uğradı."
                    );
                }

                String output = outputFuture.get(5, TimeUnit.SECONDS);

                if (process.exitValue() != 0) {
                    throw new RuntimeException(
                            "Windows medya kontrol hatası:\n" + output
                    );
                }

                for (String line : output.split("\\R")) {
                    if (line.startsWith("MELODY_CONTROL:")) {
                        return Boolean.parseBoolean(
                                line.substring("MELODY_CONTROL:".length()).trim()
                        );
                    }
                }

                throw new RuntimeException(
                        "Windows medya kontrolünden sonuç alınamadı:\n" + output
                );

            } catch (Exception e) {

                if (process != null && process.isAlive()) {
                    process.destroyForcibly();
                }

                Throwable cause = e;

                while (cause.getCause() != null) {
                    cause = cause.getCause();
                }

                throw new RuntimeException(
                        "Medya komutu gönderilemedi: " + cause.getMessage(),
                        e
                );
            }
        });
    }
}
