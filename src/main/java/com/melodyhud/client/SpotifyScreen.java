
package com.melodyhud.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.concurrent.CompletionException;

public class SpotifyScreen extends Screen {

    private EditBox clientIdField;
    private Button connectButton;

    private String status = "Spotify hesabını bağla.";
    private boolean connecting = false;

    public SpotifyScreen() {
        super(Component.literal("MelodyHUD"));
    }

    @Override
    protected void init() {
        int center = this.width / 2;

        clientIdField = new EditBox(
                this.font,
                center - 110,
                this.height / 2 - 35,
                220,
                20,
                Component.literal("Spotify Client ID")
        );

        clientIdField.setHint(
                Component.literal("Client ID buraya")
        );

        addRenderableWidget(clientIdField);

        connectButton = Button.builder(
                Component.literal("Spotify'a Bağlan"),
                button -> connectSpotify()
        ).bounds(
                center - 100,
                this.height / 2,
                200,
                20
        ).build();

        addRenderableWidget(connectButton);

        addRenderableWidget(
                Button.builder(
                        Component.literal("Müzik Kartını Göster / Gizle"),
                        button -> ClientHud.toggleVisible()
                ).bounds(
                        center - 100,
                        this.height / 2 + 28,
                        200,
                        20
                ).build()
        );

        addRenderableWidget(
                Button.builder(
                        Component.literal("Kapat"),
                        button -> onClose()
                ).bounds(
                        center - 100,
                        this.height / 2 + 56,
                        200,
                        20
                ).build()
        );
    }

    private void connectSpotify() {

        if (connecting) return;

        String clientId = clientIdField.getValue().trim();

        if (clientId.isBlank()) {
            status = "Client ID bos olamaz!";
            return;
        }

        connecting = true;
        connectButton.active = false;
        status = "Spotify baglantisi baslatiliyor...";

        try {
            SpotifyLogin.connect(clientId)
                    .whenComplete((result, error) -> {

                        Minecraft.getInstance().execute(() -> {
                            connecting = false;
                            connectButton.active = true;

                            if (error == null) {
                                status = "Spotify baglantisi basarili!";
                            } else {
                                Throwable cause = error;

                                while (cause.getCause() != null
                                        && (cause instanceof CompletionException
                                        || cause.getCause() != null)) {
                                    cause = cause.getCause();
                                    if (cause == null) break;
                                }

                                status = "HATA: " +
                                        (cause == null
                                                ? error.getMessage()
                                                : cause.getClass().getSimpleName()
                                                + ": " + cause.getMessage());
                            }
                        });
                    });

        } catch (Throwable error) {
            connecting = false;
            connectButton.active = true;

            status = "HATA: " + error.getClass().getSimpleName()
                    + ": " + error.getMessage();
        }
    }

    @Override
    public void render(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        renderBackground(graphics);

        graphics.drawCenteredString(
                font,
                "MELODYHUD",
                width / 2,
                height / 2 - 85,
                0xFFFF8296
        );

        graphics.drawCenteredString(
                font,
                "SPOTIFY CONNECTION",
                width / 2,
                height / 2 - 58,
                0xFFFFFFFF
        );

        graphics.drawCenteredString(
                font,
                status,
                width / 2,
                height / 2 + 90,
                0xFFFF8296
        );

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

