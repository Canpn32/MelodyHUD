
package com.melodyhud.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.util.Base64;

public final class AlbumArtTexture {

    private static final String TEXTURE_NAME = "melodyhud_album_art";

    private static ResourceLocation textureLocation =
            new ResourceLocation("dynamic", TEXTURE_NAME);

    private static boolean available = false;

    private AlbumArtTexture() {
    }

    public static void update(String base64) {
        Minecraft minecraft = Minecraft.getInstance();

        if (base64 == null || base64.isBlank()) {
            clear();
            return;
        }

        try {
            byte[] imageBytes = Base64.getDecoder().decode(base64);

            if (imageBytes.length == 0 || imageBytes.length > 2_097_152) {
                clear();
                return;
            }

            NativeImage image = NativeImage.read(
                    new ByteArrayInputStream(imageBytes)
            );

            DynamicTexture texture = new DynamicTexture(image);

            minecraft.getTextureManager().release(textureLocation);

            textureLocation = minecraft.getTextureManager()
                    .register(TEXTURE_NAME, texture);

            available = true;

            System.out.println(
                    "[MelodyHUD] Albüm kapağı yüklendi: "
                            + image.getWidth() + "x" + image.getHeight()
            );

        } catch (Exception e) {
            clear();

            System.err.println(
                    "[MelodyHUD] Albüm kapağı hatası: " + e.getMessage()
            );

            e.printStackTrace();
        }
    }

    public static void clear() {
        Minecraft minecraft = Minecraft.getInstance();

        minecraft.getTextureManager().release(textureLocation);
        available = false;
    }

    public static boolean isAvailable() {
        return available;
    }

    public static ResourceLocation getTextureLocation() {
        return textureLocation;
    }
}
