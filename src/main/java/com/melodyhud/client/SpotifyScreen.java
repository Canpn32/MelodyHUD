

package com.melodyhud.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class SpotifyScreen extends Screen {

    private String status = "Windows medya sistemi hazır.";
    private boolean connected = false;

    public SpotifyScreen() {
        super(Component.literal("MelodyHUD"));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        this.addRenderableWidget(
                net.minecraft.client.gui.components.Button.builder(
                        Component.literal("Medya bağlantısını test et"),
                        button -> testConnection()
                ).bounds(centerX - 100, centerY - 20, 200, 20).build()
        );

        this.addRenderableWidget(
                net.minecraft.client.gui.components.Button.builder(
                        Component.literal("Kapat"),
                        button -> this.onClose()
                ).bounds(centerX - 100, centerY + 15, 200, 20).build()
        );
    }

    private void testConnection() {
        status = "Windows medya sistemi kontrol ediliyor...";

        WindowsMediaClient.getCurrentlyPlaying()
                .thenAccept(result -> {
                    if (result == null) {
                        status = "Aktif medya bulunamadı.";
                        connected = false;
                    } else {
                        status = "Medya bilgisi başarıyla alındı!";
                        connected = true;
                    }
                })
                .exceptionally(error -> {
                    status = "Bağlantı hatası: " + error.getMessage();
                    connected = false;
                    return null;
                });
    }

    @Override
    public void render(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        this.renderBackground(graphics);

        graphics.drawCenteredString(
                this.font,
                "MelodyHUD",
                this.width / 2,
                this.height / 2 - 75,
                0xFFFF80AB
        );

        graphics.drawCenteredString(
                this.font,
                "Windows medya bağlantısı",
                this.width / 2,
                this.height / 2 - 50,
                0xFFFFFFFF
        );

        graphics.drawCenteredString(
                this.font,
                status,
                this.width / 2,
                this.height / 2 + 55,
                connected ? 0xFF55FF55 : 0xFFFFFFFF
        );

        super.render(graphics, mouseX, mouseY, partialTick);
    }
}

