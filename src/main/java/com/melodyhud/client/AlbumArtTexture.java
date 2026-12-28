
package com.melodyhud.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.util.Base64;

public final class AlbumArtTexture {

    private static final ResourceLocation TEXTURE_LOCATION =
            new ResourceLocation("dynamic", "melodyhud_album_art");

    private static boolean available = false;

    private AlbumArtTexture() {
    }

    public static void update(String base64) {

        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null) {
            return;
        }

        if (base64 == null || base64.isBlank()) {
            clear();
            return;
        }

        try {
            byte[] imageBytes = Base64.getDecoder().decode(base64);

            if (imageBytes.length == 0 || imageBytes.length > 2097152) {
                clear();
                return;
            }

            NativeImage image = NativeImage.read(
                    new ByteArrayInputStream(imageBytes)
            );

            DynamicTexture texture = new DynamicTexture(image);

            minecraft.getTextureManager().release(TEXTURE_LOCATION);

            minecraft.getTextureManager().register(
                    "melodyhud_album_art",
                    texture
            );

            available = true;

        } catch (Exception e) {

            available = false;

            System.err.println(
                    "[MelodyHUD] Albüm kapağı yüklenemedi: "
                            + e.getMessage()
            );
        }
    }

    public static void clear() {
        Minecraft.getInstance()
                .getTextureManager()
                .release(TEXTURE_LOCATION);

        available = false;
    }

    public static boolean isAvailable() {
        return available;
    }

    public static ResourceLocation getTextureLocation() {
        return TEXTURE_LOCATION;
    }
}
