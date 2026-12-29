
package com.melodyhud.client;

import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import org.lwjgl.glfw.GLFW;

import java.util.concurrent.CompletableFuture;

public class TurntableScreen extends Screen {

    private String title = "Şarkı bekleniyor...";
    private String artist = "Windows medya sistemi";
    private boolean playing = false;

    private int position = 0;
    private int duration = 0;

    private float rotation = 0.0F;
    private float animationSpeed = 90.0F;
    private long animationEnd = 0;
    private long lastFrame = 0;

    private long lastRefresh = 0;
    private boolean loading = false;

    private static final int PINK = 0xFFFF7895;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFFB7A5A0;

    public TurntableScreen() {
        super(Component.literal("MelodyHUD Pikap"));
    }

    @Override
    protected void init() {
        lastFrame = System.nanoTime();
        refreshTrack();
    }

    @Override
    public void tick() {
        super.tick();

        long now = System.currentTimeMillis();

        if (now - lastRefresh >= 1500 && !loading) {
            refreshTrack();
        }
    }

    private void refreshTrack() {
        if (loading) return;

        loading = true;
        lastRefresh = System.currentTimeMillis();

        WindowsMediaClient.getCurrentlyPlaying()
                .whenComplete((data, error) -> {

                    Minecraft.getInstance().execute(() -> {
                        loading = false;

                        if (error != null || data == null) {
                            if (data == null && error == null) {
                                title = "Aktif müzik bulunamadı";
                                artist = "Bir müzik başlat";
                                playing = false;
                                position = 0;
                                duration = 0;
                            }
                            return;
                        }

                        title = getString(
                                data,
                                "title",
                                "Bilinmeyen şarkı"
                        );

                        artist = getString(
                                data,
                                "artist",
                                "Bilinmeyen sanatçı"
                        );

                        playing = data.has("playing")
                                && data.get("playing").getAsBoolean();

                        position = getInt(data, "position");
                        duration = getInt(data, "duration");
                    });
                });
    }

    private static String getString(
            JsonObject data,
            String key,
            String fallback
    ) {
        if (data.has(key) && !data.get(key).isJsonNull()) {
            return data.get(key).getAsString();
        }

        return fallback;
    }

    private static int getInt(JsonObject data, String key) {
        try {
            if (data.has(key) && !data.get(key).isJsonNull()) {
                return Math.max(0, data.get(key).getAsInt());
            }
        } catch (Exception ignored) {
        }

        return 0;
    }

    private void playPause() {
        WindowsMediaClient.togglePlayPause()
                .whenComplete((result, error) ->
                        Minecraft.getInstance().execute(this::refreshTrack)
                );
    }

    private void nextTrack() {
        animationSpeed = 1100.0F;
        animationEnd = System.currentTimeMillis() + 650;

        WindowsMediaClient.skipNext()
                .whenComplete((result, error) ->
                        Minecraft.getInstance().execute(this::refreshTrack)
                );
    }

    private void previousTrack() {
        animationSpeed = -1100.0F;
        animationEnd = System.currentTimeMillis() + 650;

        WindowsMediaClient.skipPrevious()
                .whenComplete((result, error) ->
                        Minecraft.getInstance().execute(this::refreshTrack)
                );
    }

    @Override
    public void render(
            GuiGraphics g,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        this.renderBackground(g);

        int centerX = width / 2;
        int centerY = height / 2;

        long now = System.currentTimeMillis();
        long nanoNow = System.nanoTime();

        float delta = Math.min(
                0.05F,
                (nanoNow - lastFrame) / 1_000_000_000.0F
        );

        lastFrame = nanoNow;

        if (now < animationEnd) {
            rotation += animationSpeed * delta;
        } else if (playing) {
            rotation += 90.0F * delta;
            animationSpeed = 90.0F;
        }

        rotation %= 360.0F;

        // Arka plan
        g.fill(0, 0, width, height, 0xE8101016);

        // Başlık
        g.drawCenteredString(
                font,
                "MELODYHUD",
                centerX,
                centerY - 145,
                PINK
        );

        g.drawCenteredString(
                font,
                "TURNTABLE",
                centerX,
                centerY - 130,
                MUTED
        );

        // Pikap gövdesi
        int bodyX = centerX - 150;
        int bodyY = centerY - 105;

        drawTurntable(g, bodyX, bodyY);

        // Dönen plak
        int vinylCenterX = bodyX + 105;
        int vinylCenterY = bodyY + 91;

        g.pose().pushPose();

        g.pose().translate(vinylCenterX, vinylCenterY, 0);
        g.pose().mulPose(
                org.joml.Quaternionf.rotationAxis(
                        (float) Math.toRadians(rotation),
                        0,
                        0,
                        1
                )
        );

        drawVinyl(g, -55, -55);

        g.pose().popPose();

        // Pikap kolu: plak çizildikten sonra çizilir.
        drawTonearm(g, bodyX, bodyY);

        // Şarkı bilgileri
        g.drawCenteredString(
                font,
                trim(title, 42),
                centerX,
                bodyY + 190,
                WHITE
        );

        g.drawCenteredString(
                font,
                trim(artist, 42),
                centerX,
                bodyY + 204,
                MUTED
        );

        // İlerleme çubuğu
        int barWidth = 240;
        int barX = centerX - barWidth / 2;
        int barY = bodyY + 226;

        g.fill(
                barX,
                barY,
                barX + barWidth,
                barY + 3,
                0xFF49434A
        );

        if (duration > 0) {
            int filled = Mth.clamp(
                    barWidth * position / duration,
                    0,
                    barWidth
            );

            g.fill(
                    barX,
                    barY,
                    barX + filled,
                    barY + 3,
                    PINK
            );
        }

        g.drawString(
                font,
                formatTime(position),
                barX,
                barY + 8,
                MUTED
        );

        g.drawString(
                font,
                formatTime(duration),
                barX + barWidth - font.width(formatTime(duration)),
                barY + 8,
                MUTED
        );

        // Görsel medya kontrolleri
        int controlsY = bodyY + 255;

        drawPreviousIcon(g, centerX - 48, controlsY, mouseX, mouseY);
        drawPlayPauseIcon(g, centerX, controlsY, mouseX, mouseY);
        drawNextIcon(g, centerX + 48, controlsY, mouseX, mouseY);

        g.drawCenteredString(
                font,
                "B: Kapat",
                centerX,
                controlsY + 30,
                0xFF777780
        );

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawTurntable(
            GuiGraphics g,
            int x,
            int y
    ) {
        // Gölge
        g.fill(x - 5, y + 8, x + 305, y + 174, 0x99000000);

        // Kahverengi dış kasa
        g.fill(x, y, x + 300, y + 165, 0xFF352116);
        g.fill(x + 4, y + 4, x + 296, y + 161, 0xFF75472C);
        g.fill(x + 8, y + 8, x + 292, y + 157, 0xFF98613D);

        // Ahşap detaylar
        g.fill(x + 12, y + 9, x + 288, y + 13, 0xFFB47A52);
        g.fill(x + 12, y + 151, x + 288, y + 155, 0xFF56331F);
        g.fill(x + 14, y + 17, x + 18, y + 145, 0xFFAC7048);
        g.fill(x + 280, y + 17, x + 284, y + 145, 0xFF70432B);

        // Tabla
        g.fill(x + 27, y + 20, x + 184, y + 160, 0xFF29262A);
        g.fill(x + 31, y + 24, x + 180, y + 156, 0xFF4C454A);

        // Plak altlığı
        g.fill(x + 39, y + 31, x + 171, y + 151, 0xFF17171D);

        // Sağ taraftaki kontrol bölümü
        g.fill(x + 208, y + 22, x + 281, y + 145, 0xFF563522);
        g.fill(x + 213, y + 27, x + 276, y + 140, 0xFF70452D);

        // Dekoratif kontrol düğmeleri
        g.fill(x + 229, y + 42, x + 245, y + 58, 0xFF30231C);
        g.fill(x + 233, y + 46, x + 241, y + 54, PINK);

        g.fill(x + 253, y + 42, x + 269, y + 58, 0xFF30231C);
        g.fill(x + 257, y + 46, x + 265, y + 54, 0xFFD7C3AD);

        // Küçük gösterge
        g.fill(x + 228, y + 82, x + 270, y + 85, 0xFF38251C);
        g.fill(x + 228, y + 82, x + 250, y + 85, PINK);
    }

    private void drawVinyl(
            GuiGraphics g,
            int x,
            int y
    ) {
        // Plak dış silueti
        g.fill(x + 20, y, x + 90, y + 3, 0xFF393943);
        g.fill(x + 9, y + 3, x + 101, y + 9, 0xFF17171D);
        g.fill(x + 4, y + 9, x + 106, y + 18, 0xFF17171D);
        g.fill(x + 1, y + 18, x + 109, y + 35, 0xFF17171D);
        g.fill(x, y + 35, x + 110, y + 75, 0xFF17171D);
        g.fill(x + 1, y + 75, x + 109, y + 92, 0xFF17171D);
        g.fill(x + 4, y + 92, x + 106, y + 101, 0xFF17171D);
        g.fill(x + 9, y + 101, x + 101, y + 107, 0xFF17171D);
        g.fill(x + 20, y + 107, x + 90, y + 110, 0xFF393943);

        // Plak kanalları
        g.fill(x + 13, y + 10, x + 97, y + 12, 0xFF34343D);
        g.fill(x + 6, y + 22, x + 104, y + 24, 0xFF34343D);
        g.fill(x + 3, y + 35, x + 107, y + 37, 0xFF34343D);
        g.fill(x + 3, y + 72, x + 107, y + 74, 0xFF34343D);
        g.fill(x + 6, y + 86, x + 104, y + 88, 0xFF34343D);
        g.fill(x + 13, y + 98, x + 97, y + 100, 0xFF34343D);

        // Pembe merkez etiketi
        g.fill(x + 39, y + 39, x + 71, y + 71, 0xFFFF6B83);
        g.fill(x + 34, y + 44, x + 76, y + 66, 0xFFFF8296);
        g.fill(x + 43, y + 43, x + 67, y + 67, 0xFFCE456B);

        // Merkez deliği
        g.fill(x + 53, y + 53, x + 57, y + 57, 0xFF17171D);

        // Dönüşü belli eden parlak çizgi
        g.fill(x + 15, y + 30, x + 23, y + 32, 0xFF777782);
        g.fill(x + 88, y + 79, x + 96, y + 81, 0xFF777782);
    }

    private void drawTonearm(
            GuiGraphics g,
            int x,
            int y
    ) {
        // Kol dayanağı
        g.fill(x + 226, y + 14, x + 267, y + 23, 0xFF30231C);
        g.fill(x + 231, y + 16, x + 262, y + 20, 0xFFD0C7BA);

        // Metal kol
        g.fill(x + 245, y + 20, x + 249, y + 39, 0xFFE0D7C9);
        g.fill(x + 239, y + 38, x + 247, y + 46, 0xFFE0D7C9);
        g.fill(x + 233, y + 45, x + 241, y + 53, 0xFFD0C7BA);
        g.fill(x + 227, y + 52, x + 235, y + 60, 0xFFE0D7C9);
        g.fill(x + 220, y + 59, x + 228, y + 67, 0xFFE0D7C9);

        // İğne başlığı
        g.fill(x + 211, y + 64, x + 229, y + 78, 0xFF29242A);
        g.fill(x + 213, y + 66, x + 226, y + 70, PINK);
        g.fill(x + 216, y + 70, x + 224, y + 76, 0xFFCE456B);

        // İğne ucu
        g.fill(x + 218, y + 76, x + 221, y + 83, 0xFFFFE5D5);
    }

    private void drawPreviousIcon(
            GuiGraphics g,
            int x,
            int y,
            int mouseX,
            int mouseY
    ) {
        boolean hover = inside(mouseX, mouseY, x - 15, y - 12, 30, 30);
        int color = hover ? PINK : WHITE;

        g.fill(x - 10, y - 9, x - 7, y + 10, color);

        g.fill(x - 5, y - 8, x + 5, y, color);
        g.fill(x - 5, y, x + 5, y + 8, color);

        g.fill(x + 5, y - 8, x + 15, y, color);
        g.fill(x + 5, y, x + 15, y + 8, color);
    }

    private void drawPlayPauseIcon(
            GuiGraphics g,
            int x,
            int y,
            int mouseX,
            int mouseY
    ) {
        boolean hover = inside(mouseX, mouseY, x - 17, y - 15, 34, 34);
        int color = hover ? PINK : WHITE;

        if (playing) {
            g.fill(x - 8, y - 9, x - 2, y + 10, color);
            g.fill(x + 3, y - 9, x + 9, y + 10, color);
        } else {
            g.fill(x - 7, y - 10, x - 7, y + 11, color);
            g.fill(x - 6, y - 9, x + 1, y + 9, color);
            g.fill(x + 1, y - 7, x + 8, y + 7, color);
            g.fill(x + 8, y - 4, x + 12, y + 4, color);
        }
    }

    private void drawNextIcon(
            GuiGraphics g,
            int x,
            int y,
            int mouseX,
            int mouseY
    ) {
        boolean hover = inside(mouseX, mouseY, x - 15, y - 12, 30, 30);
        int color = hover ? PINK : WHITE;

        g.fill(x + 7, y - 9, x + 10, y + 10, color);

        g.fill(x - 15, y - 8, x - 5, y, color);
        g.fill(x - 15, y, x - 5, y + 8, color);

        g.fill(x - 5, y - 8, x + 5, y, color);
        g.fill(x - 5, y, x + 5, y + 8, color);
    }

    private boolean inside(
            double mouseX,
            double mouseY,
            int x,
            int y,
            int w,
            int h
    ) {
        return mouseX >= x && mouseX <= x + w
                && mouseY >= y && mouseY <= y + h;
    }

    @Override
    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int button
    ) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        int centerX = width / 2;
        int bodyY = height / 2 - 105;
        int controlsY = bodyY + 255;

        if (inside(mouseX, mouseY, centerX - 63, controlsY - 12, 30, 30)) {
            previousTrack();
            return true;
        }

        if (inside(mouseX, mouseY, centerX - 17, controlsY - 15, 34, 34)) {
            playPause();
            return true;
        }

        if (inside(mouseX, mouseY, centerX + 33, controlsY - 12, 30, 30)) {
            nextTrack();
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private String formatTime(int seconds) {
        int minutes = seconds / 60;
        int remaining = seconds % 60;

        return String.format("%d:%02d", minutes, remaining);
    }

    private String trim(String text, int max) {
        if (text == null) return "";

        return text.length() <= max
                ? text
                : text.substring(0, max - 1) + "…";
    }

    @Override
    public boolean keyPressed(
            int keyCode,
            int scanCode,
            int modifiers
    ) {
        if (keyCode == GLFW.GLFW_KEY_B
                || keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
