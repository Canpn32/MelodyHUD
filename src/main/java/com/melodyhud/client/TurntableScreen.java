
package com.melodyhud.client;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

public class TurntableScreen extends Screen {

    private String title = "Şarkı bekleniyor...";
    private String artist = "Windows medya sistemi";

    private boolean playing;
    private boolean loading;
    private boolean draggingTonearm;

    private int position;
    private int duration;

    private float rotation;
    private float animationSpeed = 90;

    // İğnenin açısı: 55 bekleme, yaklaşık 163 plak merkezi.
    private float tonearmAngle = 55;

    private long animationEnd;
    private long lastFrame;
    private long lastRefresh;

    private float uiScale = 1;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFFB7A5A0;
    private static final int PINK = 0xFFFF79B0;

    private static final float ARM_PIVOT_X = 120;
    private static final float ARM_PIVOT_Y = -134;
    private static final float ARM_LENGTH = 155;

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
                        Minecraft.getInstance().execute(this::refreshTrack));
    }

    private void nextTrack() {
        animationSpeed = 1200;
        animationEnd = System.currentTimeMillis() + 650;

        WindowsMediaClient.skipNext()
                .whenComplete((result, error) ->
                        Minecraft.getInstance().execute(this::refreshTrack));
    }

    private void previousTrack() {
        animationSpeed = -1200;
        animationEnd = System.currentTimeMillis() + 650;

        WindowsMediaClient.skipPrevious()
                .whenComplete((result, error) ->
                        Minecraft.getInstance().execute(this::refreshTrack));
    }

    @Override
    public void render(
            GuiGraphics g,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        renderBackground(g);
        g.fill(0, 0, width, height, 0xE8101016);

        int cx = width / 2;
        int cy = height / 2;

        uiScale = Math.min(
                1.0F,
                Math.min(
                        (width - 24) / 380.0F,
                        (height - 24) / 410.0F
                )
        );

        uiScale = Math.max(0.55F, uiScale);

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

        int localMouseX = Math.round((mouseX - cx) / uiScale);
        int localMouseY = Math.round((mouseY - cy) / uiScale);

        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(uiScale, uiScale, 1);

        drawTurntable(g);
        drawTrackInfo(g);

        drawControls(g, localMouseX, localMouseY);

        g.pose().popPose();

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawTurntable(GuiGraphics g) {
        int x = -170;
        int y = -180;

        // Dış kasa
        g.fill(x + 14, y, x + 326, y + 8, 0xFF080808);
        g.fill(x, y + 15, x + 340, y + 205, 0xFF080808);
        g.fill(x + 12, y + 205, x + 328, y + 220, 0xFF080808);

        // Ahşap gövde
        g.fill(x + 8, y + 8, x + 332, y + 205, 0xFF75401F);
        g.fill(x + 15, y + 15, x + 325, y + 190, 0xFFD18A35);

        g.fill(x + 15, y + 15, x + 325, y + 22, 0xFF9D5928);
        g.fill(x + 15, y + 22, x + 22, y + 184, 0xFF9D5928);
        g.fill(x + 318, y + 22, x + 325, y + 184, 0xFF9D5928);

        // Ön panel
        g.fill(x + 8, y + 190, x + 332, y + 205, 0xFFAD612B);
        g.fill(x + 8, y + 205, x + 332, y + 218, 0xFF82401F);

        g.fill(x + 20, y + 207, x + 105, y + 214, 0xFF69351F);
        g.fill(x + 175, y + 207, x + 300, y + 214, 0xFF69351F);

        // Tabla
        g.fill(x + 32, y + 27, x + 263, y + 173, 0xFF78462B);

        // Plak altlığı
        drawEllipse(g, x + 145, y + 96, 103, 76, 0xFF080808);
        drawEllipse(g, x + 145, y + 94, 98, 71, 0xFFFFFF83);
        drawEllipse(g, x + 145, y + 92, 94, 68, 0xFF287A65);

        // Küçük kontrol
        g.fill(x + 37, y + 132, x + 69, y + 164, 0xFF174F49);
        g.fill(x + 44, y + 126, x + 62, y + 155, 0xFF31866F);
        g.fill(x + 48, y + 140, x + 65, y + 149, 0xFFB9B5D6);

        // Plak
        drawVinyl(g, x + 145, y + 92);

        // İğne plak yüzeyinin üstünde çizilir.
        drawTonearm(g);
    }

    private void drawVinyl(GuiGraphics g, int centerX, int centerY) {
        drawEllipse(g, centerX, centerY, 94, 68, 0xFF080808);
        drawEllipse(g, centerX, centerY, 89, 64, 0xFF17171D);

        g.pose().pushPose();

        g.pose().translate(centerX, centerY, 0);
        g.pose().scale(1.0F, 0.72F, 1.0F);

        g.pose().mulPose(
                new Quaternionf().rotationZ(
                        (float) Math.toRadians(rotation)
                )
        );

        // Siyah plak kanalları
        drawCircle(g, 0, 0, 83, 0xFF202027);
        drawCircle(g, 0, 0, 79, 0xFF101015);
        drawCircle(g, 0, 0, 73, 0xFF24242A);
        drawCircle(g, 0, 0, 68, 0xFF111116);
        drawCircle(g, 0, 0, 62, 0xFF222229);
        drawCircle(g, 0, 0, 57, 0xFF101015);
        drawCircle(g, 0, 0, 51, 0xFF222229);

        // Yansımalar
        g.fill(-70, -2, -35, 1, 0xFF45434D);
        g.fill(38, 22, 73, 25, 0xFF45434D);
        g.fill(-15, -67, 22, -64, 0xFF34323B);

        // Pembe etiket
        drawCircle(g, 0, 0, 34, 0xFF080808);
        drawCircle(g, 0, 0, 30, 0xFFFF79B0);
        drawCircle(g, 0, 0, 24, 0xFFE95F9A);

        g.fill(-13, -15, 10, -12, 0xFFFFA9CB);
        g.fill(-3, -3, 4, 4, 0xFF17171D);

        g.pose().popPose();
    }

    private void drawCircle(
            GuiGraphics g,
            int cx,
            int cy,
            int radius,
            int color
    ) {
        drawEllipse(g, cx, cy, radius, radius, color);
    }

    private void drawEllipse(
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
                    rx * Math.sqrt(
                            Math.max(0, 1 - normalized * normalized)
                    )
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

    // İğne artık döndürülebilir.
    private void drawTonearm(GuiGraphics g) {
        // Sabit pivot
        g.fill(108, -146, 132, -122, 0xFF080808);
        g.fill(112, -142, 128, -126, 0xFFD9D0EE);

        g.pose().pushPose();

        g.pose().translate(ARM_PIVOT_X, ARM_PIVOT_Y, 0);

        g.pose().mulPose(
                new Quaternionf().rotationZ(
                        (float) Math.toRadians(tonearmAngle - 90)
                )
        );

        // Metal kol
        g.fill(-7, 0, 7, 143, 0xFF080808);
        g.fill(-3, 5, 3, 137, 0xFFB8B1CF);
        g.fill(-3, 5, 3, 15, 0xFFD9D0EE);

        // İğne başlığı
        g.fill(-19, 135, 19, 166, 0xFF080808);
        g.fill(-13, 141, 13, 159, 0xFFB8B1CF);
        g.fill(-13, 141, 13, 149, 0xFFD9D0EE);
        g.fill(-4, 159, 4, 170, 0xFF080808);

        g.pose().popPose();
    }

    private float getTonearmEndX() {
        return ARM_PIVOT_X
                + (float) Math.cos(Math.toRadians(tonearmAngle)) * ARM_LENGTH;
    }

    private float getTonearmEndY() {
        return ARM_PIVOT_Y
                + (float) Math.sin(Math.toRadians(tonearmAngle)) * ARM_LENGTH;
    }

    private boolean isNearTonearm(double x, double y) {
        float endX = getTonearmEndX();
        float endY = getTonearmEndY();

        double dx = endX - ARM_PIVOT_X;
        double dy = endY - ARM_PIVOT_Y;

        double lengthSquared = dx * dx + dy * dy;

        double t = (
                (x - ARM_PIVOT_X) * dx
                + (y - ARM_PIVOT_Y) * dy
        ) / lengthSquared;

        t = Math.max(0, Math.min(1, t));

        double closestX = ARM_PIVOT_X + t * dx;
        double closestY = ARM_PIVOT_Y + t * dy;

        double distanceX = x - closestX;
        double distanceY = y - closestY;

        return distanceX * distanceX + distanceY * distanceY <= 16 * 16;
    }

    private void updateTonearmFromMouse(double mouseX, double mouseY) {
        double dx = mouseX - ARM_PIVOT_X;
        double dy = mouseY - ARM_PIVOT_Y;

        float angle = (float) Math.toDegrees(Math.atan2(dy, dx));

        tonearmAngle = Mth.clamp(angle, 55, 165);
    }

    private void drawTrackInfo(GuiGraphics g) {
        g.drawCenteredString(font, trim(title, 42), 0, 72, WHITE);
        g.drawCenteredString(font, trim(artist, 42), 0, 87, MUTED);

        int barWidth = 250;
        int barX = -barWidth / 2;
        int barY = 112;

        g.fill(barX, barY, barX + barWidth, barY + 3, 0xFF49434A);

        if (duration > 0) {
            int filled = Mth.clamp(
                    barWidth * position / duration,
                    0,
                    barWidth
            );

            g.fill(barX, barY, barX + filled, barY + 3, PINK);
        }

        g.drawString(font, formatTime(position), barX, barY + 8, MUTED);

        String endTime = formatTime(duration);

        g.drawString(
                font,
                endTime,
                barX + barWidth - font.width(endTime),
                barY + 8,
                MUTED
        );
    }

    private void drawControls(
            GuiGraphics g,
            int mouseX,
            int mouseY
    ) {
        int y = 170;

        drawPrevious(g, -48, y, mouseX, mouseY);
        drawPlayPause(g, 0, y, mouseX, mouseY);
        drawNext(g, 48, y, mouseX, mouseY);
    }

    // Kare bloklar yerine basamaklı üçgen oklar.
    private void drawLeftArrow(GuiGraphics g, int x, int y, int color) {
        g.fill(x - 14, y - 9, x - 11, y + 10, color);

        for (int row = -9; row <= 9; row += 3) {
            int inset = Math.abs(row);

            g.fill(
                    x - 9 + inset,
                    y + row,
                    x + 9,
                    y + row + 3,
                    color
            );
        }
    }

    private void drawRightArrow(GuiGraphics g, int x, int y, int color) {
        for (int row = -9; row <= 9; row += 3) {
            int inset = Math.abs(row);

            g.fill(
                    x - 9,
                    y + row,
                    x + 9 - inset,
                    y + row + 3,
                    color
            );
        }

        g.fill(x + 11, y - 9, x + 14, y + 10, color);
    }

    private void drawPrevious(
            GuiGraphics g,
            int x,
            int y,
            int mx,
            int my
    ) {
        boolean hover = inside(mx, my, x - 17, y - 17, 34, 34);

        g.fill(
                x - 17, y - 17, x + 17, y + 17,
                hover ? 0xFF593344 : 0xFF29232D
        );

        drawLeftArrow(g, x, y, hover ? PINK : WHITE);
    }

    private void drawPlayPause(
            GuiGraphics g,
            int x,
            int y,
            int mx,
            int my
    ) {
        boolean hover = inside(mx, my, x - 20, y - 20, 40, 40);

        g.fill(
                x - 20, y - 20, x + 20, y + 20,
                hover ? 0xFFFF91BB : 0xFFB94D70
        );

        if (playing) {
            g.fill(x - 8, y - 10, x - 2, y + 10, WHITE);
            g.fill(x + 3, y - 10, x + 9, y + 10, WHITE);
        } else {
            g.fill(x - 7, y - 11, x - 2, y + 11, WHITE);
            g.fill(x - 2, y - 8, x + 5, y + 8, WHITE);
            g.fill(x + 5, y - 4, x + 11, y + 4, WHITE);
        }
    }

    private void drawNext(
            GuiGraphics g,
            int x,
            int y,
            int mx,
            int my
    ) {
        boolean hover = inside(mx, my, x - 17, y - 17, 34, 34);

        g.fill(
                x - 17, y - 17, x + 17, y + 17,
                hover ? 0xFF593344 : 0xFF29232D
        );

        drawRightArrow(g, x, y, hover ? PINK : WHITE);
    }

    private boolean inside(
            double mx,
            double my,
            int x,
            int y,
            int w,
            int h
    ) {
        return mx >= x && mx <= x + w
                && my >= y && my <= y + h;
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

        int cx = width / 2;
        int cy = height / 2;

        double localX = (mouseX - cx) / uiScale;
        double localY = (mouseY - cy) / uiScale;

        // Önce iğneye tıklama kontrolü.
        if (isNearTonearm(localX, localY)) {
            draggingTonearm = true;
            updateTonearmFromMouse(localX, localY);
            return true;
        }

        int controlsY = 170;

        if (inside(localX, localY, -65, controlsY - 17, 34, 34)) {
            previousTrack();
            return true;
        }

        if (inside(localX, localY, -20, controlsY - 20, 40, 40)) {
            playPause();
            return true;
        }

        if (inside(localX, localY, 31, controlsY - 17, 34, 34)) {
            nextTrack();
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(
            double mouseX,
            double mouseY,
            int button,
            double dragX,
            double dragY
    ) {
        if (draggingTonearm && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int cx = width / 2;
            int cy = height / 2;

            double localX = (mouseX - cx) / uiScale;
            double localY = (mouseY - cy) / uiScale;

            updateTonearmFromMouse(localX, localY);
            return true;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(
            double mouseX,
            double mouseY,
            int button
    ) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingTonearm) {
            draggingTonearm = false;
            return true;
        }

        return super.mouseReleased(mouseX, mouseY, button);
    }

    private String formatTime(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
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
