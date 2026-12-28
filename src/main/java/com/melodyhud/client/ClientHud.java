

package com.melodyhud.client;

import com.google.gson.JsonObject;
import com.melodyhud.MelodyHUD;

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

    private static final AtomicBoolean requesting =
            new AtomicBoolean(false);

    private static long lastRequest = 0;

    private static final long UPDATE_INTERVAL = 2000;

    private static final IGuiOverlay OVERLAY = ClientHud::render;

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("music_card", OVERLAY);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {

        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();

        while (MelodyKeys.TOGGLE_HUD.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new SpotifyScreen());
            }
        }

        if (!SpotifyClient.isConnected()) return;

        long now = System.currentTimeMillis();

        if (now - lastRequest < UPDATE_INTERVAL) return;

        if (!requesting.compareAndSet(false, true)) return;

        lastRequest = now;

        SpotifyClient.getCurrentlyPlaying()
                .whenComplete((data, error) -> {

                    try {

                        if (error != null) {

                            Throwable cause = error;

                            while (cause.getCause() != null) {
                                cause = cause.getCause();
                            }

                            String message = cause.getMessage();

                            System.err.println(
                                    "MELODYHUD SPOTIFY ERROR: "
                                            + cause.getClass().getName()
                                            + " - "
                                            + message
                            );

                            Minecraft.getInstance().execute(() ->
                                    track = new TrackInfo(
                                            "Spotify API Hatası",
                                            message == null
                                                    ? "Bilinmeyen hata"
                                                    : message,
                                            "",
                                            0,
                                            0,
                                            false
                                    )
                            );

                            return;
                        }

                        if (data == null) {

                            Minecraft.getInstance().execute(() ->
                                    track = new TrackInfo(
                                            "Aktif müzik bulunamadı",
                                            "Spotify'da müzik başlat",
                                            "",
                                            0,
                                            0,
                                            false
                                    )
                            );

                            return;
                        }

                        Minecraft.getInstance().execute(() ->
                                updateTrack(data)
                        );

                    } finally {
                        requesting.set(false);
                    }
                });
    }

    private static void updateTrack(JsonObject data) {

        if (!data.has("item") || data.get("item").isJsonNull()) {

            track = new TrackInfo(
                    "Aktif müzik bulunamadı",
                    "Spotify'da müzik başlat",
                    "",
                    0,
                    0,
                    false
            );

            return;
        }

        JsonObject item = data.getAsJsonObject("item");

        String title = item.has("name")
                ? item.get("name").getAsString()
                : "Bilinmeyen şarkı";

        StringBuilder artists = new StringBuilder();

        if (item.has("artists") && item.get("artists").isJsonArray()) {

            for (var artist : item.getAsJsonArray("artists")) {

                if (artists.length() > 0) {
                    artists.append(", ");
                }

                artists.append(
                        artist.getAsJsonObject()
                                .get("name")
                                .getAsString()
                );
            }
        }

        String artist = artists.length() > 0
                ? artists.toString()
                : "Bilinmeyen sanatçı";

        int duration = item.has("duration_ms")
                ? item.get("duration_ms").getAsInt() / 1000
                : 0;

        int progress = data.has("progress_ms")
                && !data.get("progress_ms").isJsonNull()
                ? data.get("progress_ms").getAsInt() / 1000
                : 0;

        boolean playing = data.has("is_playing")
                && data.get("is_playing").getAsBoolean();

        track = new TrackInfo(
                title,
                artist,
                "",
                progress,
                duration,
                playing
        );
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
        int y = height - 66;
        int w = 224;
        int h = 54;

        g.fill(x, y, x + w, y + h, 0xD91A1A1E);
        g.fill(x, y, x + 3, y + h, 0xFFFF6B83);
        g.fill(x + 12, y + 11, x + 48, y + 47, 0xFF34343B);

        g.drawString(
                Minecraft.getInstance().font,
                "♫",
                x + 24,
                y + 24,
                0xFFFF8296,
                false
        );

        g.drawString(
                Minecraft.getInstance().font,
                trim(track.title(), 23),
                x + 57,
                y + 12,
                0xFFFFFFFF,
                false
        );

        g.drawString(
                Minecraft.getInstance().font,
                trim(track.artist(), 25),
                x + 57,
                y + 25,
                0xFFB9B9C2,
                false
        );

        int barX = x + 57;
        int barY = y + 43;
        int barW = 154;

        g.fill(
                barX,
                barY,
                barX + barW,
                barY + 2,
                0xFF55555D
        );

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

    private static String trim(String s, int max) {

        if (s == null) return "";

        return s.length() <= max
                ? s
                : s.substring(0, max - 1) + "…";
    }
}

