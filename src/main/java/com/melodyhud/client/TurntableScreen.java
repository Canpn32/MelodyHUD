
package com.melodyhud.client;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import org.joml.Quaternionf;

public class TurntableScreen extends Screen {

    private String title = "Şarkı bekleniyor...";
    private String artist = "Windows medya sistemi";

    private boolean playing = false;
    private boolean loading = false;

    private int position = 0;
    private int duration = 0;

    private float rotation = 0;
    private float animationSpeed = 90;

    private long animationEnd = 0;
    private long lastFrame = 0;
    private long lastRefresh = 0;

    private static final int PINK = 0xFFFF7895;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFFB7A5A0;

    public TurntableScreen() {
        super(Component.literal("MelodyHUD"));
    }

    @Override
    protected void init() {
        lastFrame = System.nanoTime();
        refreshTrack();
    }

    @Override
    public void tick() {
        super.tick();

        if (System.currentTimeMillis() - lastRefresh >= 1500 && !loading) {
            refreshTrack();
        }
    }

    private void refreshTrack() {
        if (loading) return;

        loading = true;
        lastRefresh = System.currentTimeMillis();

        WindowsMediaClient.getCurrentlyPlaying()
                .whenComplete((data, error) ->
                        Minecraft.getInstance().execute(() -> {
                            loading = false;

                            if (error != null || data == null) {
                                title = "Aktif müzik bulunamadı";
                                artist = "Bir müzik başlat";
                                playing = false;
                                position = 0;
                                duration = 0;
                                return;
                            }

                            title = getString(data, "title", "Bilinmeyen şarkı");
                            artist = getString(data, "artist", "Bilinmeyen sanatçı");
                            playing = data.has("playing")
                                    && data.get("playing").getAsBoolean();

                            position = getInt(data, "position");
                            duration = getInt(data, "duration");
                        }));
    }

    private static String getString(JsonObject data, String key, String fallback) {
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
                        Minecraft.getInstance().execute(this::refreshTrack));
    }

    private void nextTrack() {
        animationSpeed = 1100;
        animationEnd = System.currentTimeMillis() + 650;

        WindowsMediaClient.skipNext()
                .whenComplete((result, error) ->
                        Minecraft.getInstance().execute(this::refreshTrack));
    }

    private void previousTrack() {
        animationSpeed = -1100;
        animationEnd = System.currentTimeMillis() + 650;

        WindowsMediaClient.skipPrevious()
                .whenComplete((result, error) ->
                        Minecraft.getInstance().execute(this::refreshTrack));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);

        int cx = width / 2;
        int cy = height / 2;

        long now = System.currentTimeMillis();
        long nanoNow = System.nanoTime();

        float delta = Math.min(
                0.05F,
                (nanoNow - lastFrame) / 1_000_000_000.0F
        );

        lastFrame = nanoNow;

        if (playing) {
            if (now < animationEnd) {
                rotation += animationSpeed * delta;
            } else {
                animationSpeed = 90;
                rotation += animationSpeed * delta;
            }
        }

        rotation %= 360;

        g.fill(0, 0, width, height, 0xE8101016);

        int x = cx - 170;
        int y = cy - 135;

        drawPerspectiveTurntable(g, x, y);

        int vinylX = x + 145;
        int vinylY = y + 91;

        g.pose().pushPose();
        g.pose().translate(vinylX, vinylY, 0);
        g.pose().mulPose(
                new Quaternionf().rotationZ(
                        (float) Math.toRadians(rotation)
                )
        );

        drawVinyl(g, -100, -78);

        g.pose().popPose();

        drawTonearm(g, x, y);

        int infoY = y + 218;

        g.drawCenteredString(font, trim(title, 42), cx, infoY, WHITE);
        g.drawCenteredString(font, trim(artist, 42), cx, infoY + 14, MUTED);

        int barWidth = 250;
        int barX = cx - barWidth / 2;
        int barY = infoY + 34;

        g.fill(barX, barY, barX + barWidth, barY + 3, 0xFF49434A);

        if (duration > 0) {
            int filled = Mth.clamp(barWidth * position / duration, 0, barWidth);
            g.fill(barX, barY, barX + filled, barY + 3, PINK);
        }

        g.drawString(font, formatTime(position), barX, barY + 7, MUTED);
        g.drawString(
                font,
                formatTime(duration),
                barX + barWidth - font.width(formatTime(duration)),
                barY + 7,
                MUTED
        );

        int controlsY = barY + 35;

        drawPrevious(g, cx - 48, controlsY, mouseX, mouseY);
        drawPlayPause(g, cx, controlsY, mouseX, mouseY);
        drawNext(g, cx + 48, controlsY, mouseX, mouseY);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawPerspectiveTurntable(GuiGraphics g, int x, int y) {
        g.fill(x + 15, y, x + 325, y + 8, 0xFF080808);
        g.fill(x, y + 18, x + 340, y + 190, 0xFF080808);
        g.fill(x + 15, y + 190, x + 325, y + 210, 0xFF080808);

        g.fill(x + 8, y + 8, x + 332, y + 185, 0xFF75401F);
        g.fill(x + 16, y + 16, x + 324, y + 176, 0xFFD18A35);

        g.fill(x + 16, y + 16, x + 324, y + 22, 0xFF9D5928);
        g.fill(x + 16, y + 22, x + 22, y + 174, 0xFF9D5928);
        g.fill(x + 318, y + 22, x + 324, y + 174, 0xFF9D5928);

        g.fill(x + 110, y + 8, x + 230, y + 17, 0xFF69351F);

        g.fill(x + 8, y + 177, x + 332, y + 190, 0xFFAD612B);
        g.fill(x + 8, y + 190, x + 332, y + 205, 0xFF82401F);
        g.fill(x + 20, y + 193, x + 105, y + 202, 0xFF69351F);
        g.fill(x + 175, y + 193, x + 300, y + 202, 0xFF69351F);

        g.fill(x + 38, y + 32, x + 252, y + 158, 0xFF7D4B2D);

        drawPixelEllipse(g, x + 145, y + 91, 101, 77, 0xFF080808);
        drawPixelEllipse(g, x + 145, y + 90, 97, 73, 0xFFFFFF83);
        drawPixelEllipse(g, x + 145, y + 89, 92, 69, 0xFF277A65);
        drawPixelEllipse(g, x + 145, y + 87, 87, 65, 0xFF31866F);

        g.fill(x + 39, y + 133, x + 69, y + 163, 0xFF174F49);
        g.fill(x + 46, y + 125, x + 61, y + 155, 0xFF31866F);
        g.fill(x + 48, y + 140, x + 65, y + 149, 0xFFB9B5D6);

        g.fill(x + 272, y + 38, x + 307, y + 166, 0xFF080808);
        g.fill(x + 278, y + 44, x + 301, y + 159, 0xFFB8B1CF);
        g.fill(x + 278, y + 44, x + 301, y + 54, 0xFFD9D0EE);
        g.fill(x + 278, y + 146, x + 301, y + 159, 0xFFD9D0EE);

        g.fill(x + 302, y + 52, x + 309, y + 145, 0xFF70402A);
    }

    private void drawPixelEllipse(
            GuiGraphics g,
            int cx,
            int cy,
            int rx,
            int ry,
            int color
    ) {
        for (int row = -ry; row <= ry; row += 2) {
            double normalized = (double) row / ry;
            int halfWidth = (int) (
                    rx * Math.sqrt(Math.max(0, 1 - normalized * normalized))
            );

            g.fill(
                    cx - halfWidth,
                    cy + row,
                    cx + halfWidth,
                    cy + row + 2,
                    color
            );
        }
    }

    private void drawVinyl(GuiGraphics g, int x, int y) {
        // Daha yuvarlak plak dış halkası
        drawPixelEllipse(g, x + 100, y + 78, 100, 78, 0xFF101015);
        drawPixelEllipse(g, x + 100, y + 78, 94, 73, 0xFF31866F);

        // Plak kanalları
        drawPixelEllipse(g, x + 100, y + 78, 86, 66, 0xFF287561);
        drawPixelEllipse(g, x + 100, y + 78, 80, 61, 0xFF31866F);
        drawPixelEllipse(g, x + 100, y + 78, 68, 52, 0xFF287561);
        drawPixelEllipse(g, x + 100, y + 78, 62, 47, 0xFF31866F);

        // Yuvarlak orta etiket
        drawPixelEllipse(g, x + 100, y + 78, 37, 30, 0xFF164E4C);
        drawPixelEllipse(g, x + 100, y + 78, 32, 26, 0xFF66EBDD);

        // Mil deliği
        g.fill(x + 97, y + 75, x + 103, y + 81, 0xFF164E4C);

        // Plak üzerindeki ışık çizgileri
        g.fill(x + 24, y + 30, x + 42, y + 33, 0xFF72A99B);
        g.fill(x + 158, y + 119, x + 176, y + 122, 0xFF72A99B);
    }

    private void drawTonearm(GuiGraphics g, int x, int y) {
        g.fill(x + 278, y + 37, x + 302, y + 52, 0xFF080808);
        g.fill(x + 280, y + 39, x + 300, y + 49, 0xFFD9D0EE);

        g.fill(x + 285, y + 49, x + 297, y + 139, 0xFF080808);
        g.fill(x + 289, y + 52, x + 293, y + 138, 0xFFB8B1CF);

        g.fill(x + 272, y + 137, x + 309, y + 171, 0xFF080808);
        g.fill(x + 278, y + 143, x + 303, y + 164, 0xFFB8B1CF);
        g.fill(x + 278, y + 143, x + 303, y + 151, 0xFFD9D0EE);
        g.fill(x + 287, y + 164, x + 294, y + 174, 0xFF080808);
    }

    private void drawPrevious(GuiGraphics g, int x, int y, int mx, int my) {
        boolean hover = inside(mx, my, x - 17, y - 17, 34, 34);

        g.fill(x - 17, y - 17, x + 17, y + 17,
                hover ? 0xFF593344 : 0xFF29232D);

        int c = hover ? PINK : WHITE;

        g.fill(x - 9, y - 8, x - 6, y + 9, c);
        g.fill(x - 5, y - 8, x + 4, y, c);
        g.fill(x - 5, y, x + 4, y + 8, c);
        g.fill(x + 4, y - 8, x + 12, y, c);
        g.fill(x + 4, y, x + 12, y + 8, c);
    }

    private void drawPlayPause(GuiGraphics g, int x, int y, int mx, int my) {
        boolean hover = inside(mx, my, x - 20, y - 20, 40, 40);

        g.fill(x - 20, y - 20, x + 20, y + 20,
                hover ? 0xFFFF7895 : 0xFFB94D70);

        if (playing) {
            g.fill(x - 8, y - 10, x - 2, y + 10, WHITE);
            g.fill(x + 3, y - 10, x + 9, y + 10, WHITE);
        } else {
            g.fill(x - 7, y - 11, x - 2, y + 11, WHITE);
            g.fill(x - 2, y - 8, x + 5, y + 8, WHITE);
            g.fill(x + 5, y - 4, x + 11, y + 4, WHITE);
        }
    }

    private void drawNext(GuiGraphics g, int x, int y, int mx, int my) {
        boolean hover = inside(mx, my, x - 17, y - 17, 34, 34);

        g.fill(x - 17, y - 17, x + 17, y + 17,
                hover ? 0xFF593344 : 0xFF29232D);

        int c = hover ? PINK : WHITE;

        g.fill(x + 6, y - 8, x + 9, y + 9, c);
        g.fill(x - 12, y - 8, x - 4, y, c);
        g.fill(x - 12, y, x - 4, y + 8, c);
        g.fill(x - 4, y - 8, x + 5, y, c);
        g.fill(x - 4, y, x + 5, y + 8, c);
    }

    private boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        int cx = width / 2;
        int controlsY = height / 2 + 152;

        if (inside(mouseX, mouseY, cx - 65, controlsY - 17, 34, 34)) {
            previousTrack();
            return true;
        }

        if (inside(mouseX, mouseY, cx - 20, controlsY - 20, 40, 40)) {
            playPause();
            return true;
        }

        if (inside(mouseX, mouseY, cx + 31, controlsY - 17, 34, 34)) {
            nextTrack();
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private String formatTime(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private String trim(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_B || keyCode == GLFW.GLFW_KEY_ESCAPE) {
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
