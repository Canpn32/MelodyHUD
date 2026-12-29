
package com.melodyhud.client;

import com.google.gson.JsonObject;
import com.melodyhud.MelodyHUD;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.concurrent.atomic.AtomicBoolean;

@Mod.EventBusSubscriber(
        modid = MelodyHUD.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = net.minecraftforge.api.distmarker.Dist.CLIENT
)
public class ClientHud {

    private static boolean visible = true;
    private static volatile TrackInfo track = TrackInfo.demo();
    private static volatile String errorMessage = "";

    private static final AtomicBoolean requesting = new AtomicBoolean(false);
    private static final AtomicBoolean tickLogged = new AtomicBoolean(false);

    private static long lastRequest = 0;
    private static final long UPDATE_INTERVAL = 2000;

    // Plak dönüş açısı
    private static float vinylRotation = 0.0F;
    private static long lastRotationTime = -1;

    private static final IGuiOverlay OVERLAY = ClientHud::render;

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("music_card", OVERLAY);
        System.out.println("[MelodyHUD] HUD overlay kaydedildi.");
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {

        if (event.phase != TickEvent.Phase.END) return;

        if (tickLogged.compareAndSet(false, true)) {
            System.out.println("[MelodyHUD] ClientTick çalışıyor.");
        }

        Minecraft mc = Minecraft.getInstance();

        while (MelodyKeys.TOGGLE_HUD.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new SpotifyScreen());
            }
        }

        // Plak yalnızca müzik çalarken döner.
        long currentTime = System.nanoTime();

        if (lastRotationTime < 0) {
            lastRotationTime = currentTime;
        }

        float deltaSeconds = (currentTime - lastRotationTime) / 1_000_000_000.0F;
        lastRotationTime = currentTime;

        if (track.playing()) {
            vinylRotation = (vinylRotation + deltaSeconds * 90.0F) % 360.0F;
        }

        long now = System.currentTimeMillis();

        if (now - lastRequest < UPDATE_INTERVAL) return;
        if (!requesting.compareAndSet(false, true)) return;

        lastRequest = now;

        WindowsMediaClient.getCurrentlyPlaying()
                .whenComplete((data, error) -> {

                    try {
                        if (error != null) {

                            Throwable cause = error;

                            while (cause.getCause() != null) {
                                cause = cause.getCause();
                            }

                            String message = cause.getMessage();

                            if (message == null) {
                                message = cause.getClass().getSimpleName();
                            }

                            final String finalMessage = message;

                            System.err.println(
                                    "[MelodyHUD] WINDOWS MEDIA ERROR: "
                                            + finalMessage
                            );

                            Minecraft.getInstance().execute(() -> {
                                errorMessage = finalMessage;

                                track = new TrackInfo(
                                        "Medya bağlantı hatası",
                                        "Windows medya sistemi",
                                        "",
                                        0,
                                        0,
                                        false
                                );
                            });

                            return;
                        }

                        if (data == null) {
                            Minecraft.getInstance().execute(() -> {
                                errorMessage = "";

                                track = new TrackInfo(
                                        "Aktif müzik bulunamadı",
                                        "Bir müzik başlat",
                                        "",
                                        0,
                                        0,
                                        false
                                );
                            });

                            return;
                        }

                        Minecraft.getInstance().execute(() -> {
                            errorMessage = "";
                            updateTrack(data);
                        });

                    } finally {
                        requesting.set(false);
                    }
                });
    }

    private static void updateTrack(JsonObject data) {

        String title = getString(data, "title", "Bilinmeyen şarkı");
        String artist = getString(data, "artist", "Bilinmeyen sanatçı");
        String album = getString(data, "album", "");

        int position = getInt(data, "position", 0);
        int duration = getInt(data, "duration", 0);

        boolean playing = data.has("playing")
                && data.get("playing").getAsBoolean();

        track = new TrackInfo(
                title,
                artist,
                album,
                position,
                duration,
                playing
        );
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

    private static int getInt(
            JsonObject data,
            String key,
            int fallback
    ) {
        try {
            if (data.has(key) && !data.get(key).isJsonNull()) {
                return Math.max(0, data.get(key).getAsInt());
            }
        } catch (Exception ignored) {
        }

        return fallback;
    }

    public static void toggleVisible() {
        visible = !visible;
    }

    private static void render(
            ForgeGui gui,
            GuiGraphics g,
            float partialTick,
            int width,
            int height
    ) {

        if (!visible || Minecraft.getInstance().options.hideGui) {
            return;
        }

        int x = 12;

        if (!errorMessage.isEmpty()) {

            int w = Math.min(360, width - 24);
            String[] lines = wrap(errorMessage, 43);
            int h = 68 + lines.length * 11;
            int y = Math.max(8, height - h - 12);

            g.fill(x, y, x + w, y + h, 0xE51A1A1E);
            g.fill(x, y, x + 3, y + h, 0xFFFF465F);

            g.drawString(
                    Minecraft.getInstance().font,
                    "Windows Medya Hatası",
                    x + 12,
                    y + 9,
                    0xFFFF8296,
                    false
            );

            int lineY = y + 25;

            for (String line : lines) {
                g.drawString(
                        Minecraft.getInstance().font,
                        line,
                        x + 12,
                        lineY,
                        0xFFFFFFFF,
                        false
                );

                lineY += 11;
            }

            return;
        }

        int w = 240;
        int h = 65;
        int y = height - h - 12;

        // HUD arka planı
        g.fill(x, y, x + w, y + h, 0xE51A1A1E);
        g.fill(x, y, x + 3, y + h, 0xFFFF6B83);

        // Dönen plak
        g.pose().pushPose();

        g.pose().translate(x + 30, y + 31, 0);
        g.pose().mulPose(
                Axis.ZP.rotationDegrees(vinylRotation)
        );

        drawVinyl(g, -18, -18);

        g.pose().popPose();

        // Şarkı adı
        g.drawString(
                Minecraft.getInstance().font,
                trim(track.title(), 27),
                x + 57,
                y + 9,
                0xFFFFFFFF,
                false
        );

        // Sanatçı
        g.drawString(
                Minecraft.getInstance().font,
                trim(track.artist(), 27),
                x + 57,
                y + 22,
                0xFFB9B9C2,
                false
        );

        // Çalma durumu
        String status = track.playing()
                ? "ÇALIYOR"
                : "DURAKLATILDI";

        g.drawString(
                Minecraft.getInstance().font,
                status,
                x + 57,
                y + 35,
                track.playing() ? 0xFFFF8296 : 0xFFAAAAAA,
                false
        );

        // İlerleme çubuğu
        int barX = x + 57;
        int barY = y + 54;
        int barW = 170;

        g.fill(barX, barY, barX + barW, barY + 2, 0xFF55555D);

        if (track.durationSeconds() > 0) {

            int filled = Math.max(
                    0,
                    Math.min(
                            barW,
                            barW * track.progressSeconds()
                                    / track.durationSeconds()
                    )
            );

            g.fill(
                    barX,
                    barY,
                    barX + filled,
                    barY + 2,
                    0xFFFF6B83
            );
        }
    }

    private static void drawVinyl(GuiGraphics g, int x, int y) {

        // Dairesel plak
        g.fill(x + 14, y,      x + 22, y + 2, 0xFF292932);
        g.fill(x + 10, y + 2,  x + 26, y + 4, 0xFF202027);
        g.fill(x + 7,  y + 4,  x + 29, y + 6, 0xFF202027);
        g.fill(x + 5,  y + 6,  x + 31, y + 8, 0xFF19191F);
        g.fill(x + 3,  y + 8,  x + 33, y + 10, 0xFF19191F);
        g.fill(x + 2,  y + 10, x + 34, y + 12, 0xFF17171D);
        g.fill(x + 1,  y + 12, x + 35, y + 24, 0xFF17171D);
        g.fill(x + 2,  y + 24, x + 34, y + 26, 0xFF17171D);
        g.fill(x + 3,  y + 26, x + 33, y + 28, 0xFF19191F);
        g.fill(x + 5,  y + 28, x + 31, y + 30, 0xFF19191F);
        g.fill(x + 7,  y + 30, x + 29, y + 32, 0xFF202027);
        g.fill(x + 10, y + 32, x + 26, y + 34, 0xFF202027);
        g.fill(x + 14, y + 34, x + 22, y + 36, 0xFF292932);

        // Plak kanalları
        g.fill(x + 10, y + 5, x + 26, y + 6, 0xFF44444E);
        g.fill(x + 6, y + 9, x + 30, y + 10, 0xFF393943);
        g.fill(x + 4, y + 12, x + 32, y + 13, 0xFF34343D);
        g.fill(x + 3, y + 23, x + 33, y + 24, 0xFF34343D);
        g.fill(x + 6, y + 26, x + 30, y + 27, 0xFF393943);
        g.fill(x + 10, y + 29, x + 26, y + 30, 0xFF44444E);

        // Pembe etiket
        g.fill(x + 14, y + 12, x + 22, y + 24, 0xFFFF6B83);
        g.fill(x + 12, y + 14, x + 24, y + 22, 0xFFFF8296);

        // Merkez halkası ve delik
        g.fill(x + 15, y + 15, x + 21, y + 21, 0xFFCE456B);
        g.fill(x + 17, y + 17, x + 19, y + 19, 0xFF17171D);

        // Işık yansıması
        g.fill(x + 9, y + 10, x + 13, y + 11, 0xFF777782);
    }

    private static String[] wrap(String text, int maxLength) {

        if (text == null || text.isBlank()) {
            return new String[]{"Bilinmeyen hata"};
        }

        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (String word : text.split("\\s+")) {

            if (current.length() > 0
                    && current.length() + word.length() + 1 > maxLength) {

                lines.add(current.toString());
                current.setLength(0);
            }

            if (current.length() > 0) {
                current.append(" ");
            }

            current.append(word);
        }

        if (current.length() > 0) {
            lines.add(current.toString());
        }

        return lines.toArray(new String[0]);
    }

    private static String trim(String s, int max) {

        if (s == null) return "";

        return s.length() <= max
                ? s
                : s.substring(0, max - 1) + "…";
    }
}
