
package com.melodyhud.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class SpotifyScreen extends Screen {

    private EditBox clientIdField;
    private String status = "Spotify hesabını bağla.";

    public SpotifyScreen() {
        super(Component.literal("MelodyHUD"));
    }

    @Override
    protected void init() {
        int center = this.width / 2;

        clientIdField = new EditBox(
                this.font,
                center - 100,
                this.height / 2 - 35,
                200,
                20,
                Component.literal("Spotify Client ID")
        );

        clientIdField.setHint(
                Component.literal("Spotify Client ID")
        );

        addRenderableWidget(clientIdField);

        addRenderableWidget(
                Button.builder(
                        Component.literal("Spotify'a Bağlan"),
                        button -> connectSpotify()
                ).bounds(
                        center - 100,
                        this.height / 2,
                        200,
                        20
                ).build()
        );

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
        String clientId = clientIdField.getValue().trim();

        if (clientId.isBlank()) {
            status = "Önce Spotify Client ID gir.";
            return;
        }

        status = "Spotify bağlantısı başlatılıyor...";

        SpotifyLogin.connect(clientId).whenComplete((result, error) -> {
            Minecraft.getInstance().execute(() -> {
                if (error == null) {
                    status = "Spotify bağlantısı başarılı!";
                } else {
                    status = "Bağlantı başarısız: "
                            + error.getMessage();
                }
            });
        });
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
                this.font,
                "MELODYHUD",
                this.width / 2,
                this.height / 2 - 85,
                0xFFFF8296
        );

        graphics.drawCenteredString(
                this.font,
                status,
                this.width / 2,
                this.height / 2 + 88,
                0xFFFFFFFF
        );

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
