
package com.melodyhud.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public final class SpotifyConfig {

    private static final Path CONFIG_PATH = Paths.get(
            System.getProperty("user.home"),
            ".melodyhud",
            "spotify.properties"
    );

    private static final Properties PROPERTIES = new Properties();

    private static String clientId = "";

    private SpotifyConfig() {}

    public static synchronized void load() {
        PROPERTIES.clear();

        if (Files.exists(CONFIG_PATH)) {
            try (InputStream input = Files.newInputStream(CONFIG_PATH)) {
                PROPERTIES.load(input);
                clientId = PROPERTIES.getProperty("client_id", "");
            } catch (IOException exception) {
                System.err.println("[MelodyHUD] Config could not be loaded: "
                        + exception.getMessage());
            }
        }
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());

            PROPERTIES.setProperty("client_id", clientId);

            try (OutputStream output = Files.newOutputStream(CONFIG_PATH)) {
                PROPERTIES.store(output, "MelodyHUD Spotify Configuration");
            }
        } catch (IOException exception) {
            System.err.println("[MelodyHUD] Config could not be saved: "
                    + exception.getMessage());
        }
    }

    public static synchronized String getClientId() {
        return clientId;
    }

    public static synchronized void setClientId(String value) {
        clientId = value == null ? "" : value.trim();
        save();
    }

    public static synchronized boolean isConfigured() {
        return !clientId.isBlank();
    }

    public static Path getConfigPath() {
        return CONFIG_PATH;
    }
}
