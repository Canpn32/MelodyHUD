

package com.melodyhud.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public final class SpotifyConfig {

    private static final Path CONFIG_DIR =
            Paths.get(System.getProperty("user.home"), ".melodyhud");

    private static final Path CONFIG_FILE =
            CONFIG_DIR.resolve("spotify.properties");

    private static String clientId = "";

    private SpotifyConfig() {}

    public static synchronized void load() {
        Properties properties = new Properties();

        if (Files.exists(CONFIG_FILE)) {
            try (InputStream input = Files.newInputStream(CONFIG_FILE)) {
                properties.load(input);
                clientId = properties.getProperty("client_id", "");
            } catch (IOException e) {
                System.err.println("MelodyHUD config okunamadi: " + e.getMessage());
            }
        }
    }

    public static synchronized String getClientId() {
        if (clientId.isBlank()) {
            load();
        }
        return clientId;
    }

    public static synchronized void setClientId(String value) {
        clientId = value == null ? "" : value.trim();
        save();
    }

    private static synchronized void save() {
        Properties properties = new Properties();
        properties.setProperty("client_id", clientId);

        try {
            Files.createDirectories(CONFIG_DIR);

            try (OutputStream output = Files.newOutputStream(CONFIG_FILE)) {
                properties.store(output, "MelodyHUD Spotify Settings");
            }
        } catch (IOException e) {
            System.err.println("MelodyHUD config kaydedilemedi: " + e.getMessage());
        }
    }
}
