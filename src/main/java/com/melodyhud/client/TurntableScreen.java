
package com.melodyhud.client;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import com.mojang.math.Axis;
import org.lwjgl.glfw.GLFW;

public class TurntableScreen extends Screen {

    private String title = "Şarkı bekleniyor...";
    private String artist = "Windows medya sistemi";

    private boolean playing;
    private boolean loading;
    private boolean dragging;

    private int position;
    private int duration;

    private float rotation;
    private float tonearmAngle = 0;

    private long lastRefresh;
    private long lastFrame;
    private long spinUntil;
    private float spinSpeed = 90;

    private float scale = 1;

    private static final int PIVOT_X = 112;
    private static final int PIVOT_Y = -135;

    private static final double TONEARM_LENGTH = 103.0;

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

        if (!loading && System.currentTimeMillis() - lastRefresh > 1500) {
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

                            title = readString(data, "title", "Bilinmeyen şarkı");
                            artist = readString(data, "artist", "Bilinmeyen sanatçı");
                            playing = data.has("playing")
                                    && data.get("playing").getAsBoolean();

                            position = readInt(data, "position");
                            duration = readInt(data, "duration");
                        }));
    }

    private static String readString(JsonObject data, String key, String fallback) {
        try {
            return data.has(key) ? data.get(key).getAsString() : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static int readInt(JsonObject data, String key) {
        try {
            return data.has(key) ? Math.max(0, data.get(key).getAsInt()) : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private void playPause() {
        WindowsMediaClient.togglePlayPause()
                .whenComplete((r, e) ->
                        Minecraft.getInstance().execute(this::refreshTrack));
    }

    private void nextTrack() {
        spinSpeed = 1300;
        spinUntil = System.currentTimeMillis() + 650;

        WindowsMediaClient.skipNext()
                .whenComplete((r, e) ->
                        Minecraft.getInstance().execute(this::refreshTrack));
    }

    private void previousTrack() {
        spinSpeed = -1300;
        spinUntil = System.currentTimeMillis() + 650;

        WindowsMediaClient.skipPrevious()
                .whenComplete((r, e) ->
                        Minecraft.getInstance().execute(this::refreshTrack));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.fill(0, 0, width, height, 0xE8101016);

        int cx = width / 2;
        int cy = height / 2;

        scale = Math.min(1.0F,
                Math.min((width - 30) / 380.0F, (height - 30) / 410.0F));
        scale = Math.max(0.55F, scale);

        long now = System.nanoTime();
        float delta = Math.min(0.05F,
                (now - lastFrame) / 1_000_000_000.0F);
        lastFrame = now;

        if (playing) {
            if (System.currentTimeMillis() < spinUntil) {
                rotation += spinSpeed * delta;
            } else {
                spinSpeed = 90;
                rotation += 90 * delta;
            }
        }

        rotation %= 360;

        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(scale, scale, 1);

        drawPlayer(g);
        drawRecord(g);
        drawTonearm(g);
        drawInformation(g);
        drawControls(g, (mouseX - cx) / scale, (mouseY - cy) / scale);

        g.pose().popPose();
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawPlayer(GuiGraphics g) {
        g.fill(-170, -165, 170, 45, 0xFF17100C);
        g.fill(-165, -160, 165, 39, 0xFF75401F);
        g.fill(-158, -153, 158, 32, 0xFFD18A35);

        ellipse(g, -5, -62, 130, 85, 0xFF241C19);
        ellipse(g, -5, -65, 124, 79, 0xFF4B403A);
        ellipse(g, -5, -66, 119, 75, 0xFF19191E);

        g.fill(-165, 31, 165, 39, 0xFF82401F);
        g.fill(-145, 34, 140, 37, 0xFF4D291B);

        g.fill(105, -145, 137, -113, 0xFF39251C);
        g.fill(110, -140, 132, -118, 0xFFB8B1A8);
        g.fill(115, -135, 127, -123, 0xFF49434A);
    }

    private void drawRecord(GuiGraphics g) {
        g.pose().pushPose();

        g.pose().translate(-5, -66, 0);
        g.pose().scale(1, 0.64F, 1);
        g.pose().mulPose(Axis.ZP.rotationDegrees(rotation));

        circle(g, 0, 0, 100, 0xFF080808);
        circle(g, 0, 0, 94, 0xFF17171D);
        circle(g, 0, 0, 88, 0xFF292830);
        circle(g, 0, 0, 82, 0xFF111116);
        circle(g, 0, 0, 75, 0xFF292830);
        circle(g, 0, 0, 68, 0xFF111116);
        circle(g, 0, 0, 58, 0xFF292830);
        circle(g, 0, 0, 48, 0xFF111116);

        circle(g, 0, 0, 34, 0xFF080808);
        circle(g, 0, 0, 30, 0xFFFF6B9F);
        circle(g, 0, 0, 23, 0xFFE95F98);
        circle(g, 0, 0, 4, 0xFF17171D);

        g.pose().popPose();
    }

    private double getNeedleX() {
        return PIVOT_X - Math.sin(Math.toRadians(tonearmAngle))
                * TONEARM_LENGTH;
    }

    private double getNeedleY() {
        return PIVOT_Y + Math.cos(Math.toRadians(tonearmAngle))
                * TONEARM_LENGTH;
    }

    private void drawTonearm(GuiGraphics g) {
        g.pose().pushPose();

        g.pose().translate(PIVOT_X, PIVOT_Y, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(tonearmAngle));

        g.fill(-5, -4, 5, 8, 0xFFB8B1A8);
        g.fill(-3, 7, 3, 18, 0xFF49434A);

        g.fill(-3, 18, 3, 102, 0xFF302D2B);
        g.fill(-2, 18, 2, 102, 0xFFD0C7BA);

        g.fill(-10, 96, 10, 110, 0xFF29242A);
        g.fill(-8, 97, 7, 102, 0xFFFF8296);
        g.fill(-7, 102, 7, 108, 0xFFCE456B);
        g.fill(-2, 108, 2, 115, 0xFFFFE5D5);

        g.pose().popPose();

        g.fill(PIVOT_X - 11, PIVOT_Y - 11,
                PIVOT_X + 11, PIVOT_Y + 11, 0xFFB8B1A8);
        g.fill(PIVOT_X - 6, PIVOT_Y - 6,
                PIVOT_X + 6, PIVOT_Y + 6, 0xFF49434A);
        g.fill(PIVOT_X - 2, PIVOT_Y - 2,
                PIVOT_X + 2, PIVOT_Y + 2, 0xFFFF8296);
    }

    private void drawInformation(GuiGraphics g) {
        g.drawCenteredString(font, trim(title, 42), 0, 75, 0xFFFFFFFF);
        g.drawCenteredString(font, trim(artist, 42), 0, 90, 0xFFB7A5A0);

        int x = -125;
        int y = 115;
        int w = 250;

        g.fill(x, y, x + w, y + 3, 0xFF49434A);

        if (duration > 0) {
            int filled = Mth.clamp(w * position / duration, 0, w);
            g.fill(x, y, x + filled, y + 3, 0xFFFF79B0);
        }

        g.drawString(font, time(position), x, y + 8, 0xFFB7A5A0);
        String end = time(duration);
        g.drawString(font, end, x + w - font.width(end), y + 8, 0xFFB7A5A0);
    }

    private void drawControls(GuiGraphics g, double mx, double my) {
        int y = 175;

        drawPrevious(g, -50, y, mx, my);
        drawPlay(g, 0, y, mx, my);
        drawNext(g, 50, y, mx, my);
    }

    private void drawPrevious(GuiGraphics g, int x, int y, double mx, double my) {
        boolean hover = inside(mx, my, x - 17, y - 17, 34, 34);

        g.fill(x - 17, y - 17, x + 17, y + 17,
                hover ? 0xFF593344 : 0xFF29232D);

        // Sol üçgen
        for (int row = 0; row < 16; row++) {
            int start = x + 5 - row / 2;
            int end = x + 6;

            g.fill(start, y - 8 + row, end, y - 7 + row,
                    hover ? 0xFFFF79B0 : 0xFFFFFFFF);
        }

        // Dikey çizgi
        g.fill(x - 9, y - 9, x - 6, y + 9, 0xFFFFFFFF);
    }

    private void drawNext(GuiGraphics g, int x, int y, double mx, double my) {
        boolean hover = inside(mx, my, x - 17, y - 17, 34, 34);

        g.fill(x - 17, y - 17, x + 17, y + 17,
                hover ? 0xFF593344 : 0xFF29232D);

        // Sağ üçgen
        for (int row = 0; row < 16; row++) {
            int start = x - 6;
            int end = x - 5 + row / 2;

            g.fill(start, y - 8 + row, end, y - 7 + row,
                    hover ? 0xFFFF79B0 : 0xFFFFFFFF);
        }

        // Dikey çizgi
        g.fill(x + 6, y - 9, x + 9, y + 9, 0xFFFFFFFF);
    }

    private void drawPlay(GuiGraphics g, int x, int y, double mx, double my) {
        boolean hover = inside(mx, my, x - 20, y - 20, 40, 40);

        g.fill(x - 20, y - 20, x + 20, y + 20,
                hover ? 0xFFFF91BB : 0xFFB94D70);

        if (playing) {
            g.fill(x - 8, y - 10, x - 2, y + 10, 0xFFFFFFFF);
            g.fill(x + 3, y - 10, x + 9, y + 10, 0xFFFFFFFF);
        } else {
            triangle(g, x, y, true, 0xFFFFFFFF);
        }
    }

    private void triangle(GuiGraphics g, int x, int y,
                          boolean right, int color) {
        for (int row = -10; row <= 10; row += 2) {
            int inset = Math.abs(row);

            if (right) {
                g.fill(x - 8 + inset, y + row,
                        x + 9 - inset, y + row + 2, color);
            } else {
                g.fill(x - 9 + inset, y + row,
                        x + 8 - inset, y + row + 2, color);
            }
        }
    }

    private boolean inside(double mx, double my,
                           int x, int y, int w, int h) {
        return mx >= x && mx <= x + w
                && my >= y && my <= y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        double mx = (mouseX - width / 2.0) / scale;
        double my = (mouseY - height / 2.0) / scale;

        double needleX = getNeedleX();
        double needleY = getNeedleY();

        double dx = mx - needleX;
        double dy = my - needleY;

        if ((dx * dx) / (13.0 * 13.0)
                + (dy * dy) / (12.0 * 12.0) <= 1.0) {
            dragging = true;
            moveTonearm(mx, my);
            return true;
        }

        int y = 175;

        if (inside(mx, my, -67, y - 17, 34, 34)) {
            previousTrack();
            return true;
        }

        if (inside(mx, my, -20, y - 20, 40, 40)) {
            playPause();
            return true;
        }

        if (inside(mx, my, 33, y - 17, 34, 34)) {
            nextTrack();
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void moveTonearm(double mx, double my) {
        double angle = Math.toDegrees(Math.atan2(
                mx - PIVOT_X,
                my - PIVOT_Y
        ));

        tonearmAngle = Mth.clamp((float) angle, -110.0F, 110.0F);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        if (dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            double mx = (mouseX - width / 2.0) / scale;
            double my = (mouseY - height / 2.0) / scale;

            moveTonearm(mx, my);
            return true;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && dragging) {
            dragging = false;
            return true;
        }

        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void circle(GuiGraphics g, int x, int y,
                        int r, int color) {
        for (int row = -r; row <= r; row += 2) {
            int half = (int) (r * Math.sqrt(
                    Math.max(0, 1 - (double) row * row / (r * r))
            ));

            g.fill(x - half, y + row, x + half, y + row + 2, color);
        }
    }

    private void ellipse(GuiGraphics g, int x, int y,
                         int rx, int ry, int color) {
        for (int row = -ry; row <= ry; row += 2) {
            int half = (int) (rx * Math.sqrt(
                    Math.max(0, 1 - (double) row * row / (ry * ry))
            ));

            g.fill(x - half, y + row, x + half, y + row + 2, color);
        }
    }

    private String time(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private String trim(String text, int max) {
        if (text == null) return "";
        return text.length() <= max
                ? text
                : text.substring(0, max - 1) + "…";
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_B || key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }

        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
