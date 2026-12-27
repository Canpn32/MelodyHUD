package com.melodyhud.client;

/** Thread-safe snapshot of the currently displayed track. */
public record TrackInfo(String title, String artist, String album, int progressSeconds,
                        int durationSeconds, boolean playing) {
    public static TrackInfo demo() {
        return new TrackInfo("Now Playing", "Connect Spotify to begin", "", 0, 0, false);
    }
}
