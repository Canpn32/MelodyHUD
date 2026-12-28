
package com.melodyhud.client;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.texture.NativeImage;

import java.io.ByteArrayInputStream;
import java.util.Base64;

public final class AlbumArtTexture {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("melodyhud", "album_art");

    private static boolean registered = false;
    private static boolean available = false;

    private AlbumArtTexture() {}

    public static void update(String base64) {

        Minecraft mc = Minecraft.getInstance();

        if (mc == null) return;

        if (base64 == null || base64.isBlank()) {
            available = false;
            return;
        }

        try {
            byte[] bytes = Base64.getDecoder().decode(base64);

            NativeImage image = NativeImage.read(
                    new ByteArrayInputStream(bytes)
            );

            DynamicTexture texture = new DynamicTexture(image);

            TextureManager manager = mc.getTextureManager();

            if (registered) {
                manager.release(TEXTURE);
            }

            manager.register(TEXTURE, texture);

            registered = true;
            available = true;

        } catch (Exception e) {
            available = false;
            System.err.println(
                    "MELODYHUD ALBUM ART ERROR: " + e.getMessage()
            );
        }
    }

    public static boolean isAvailable() {
        return available && registered;
    }

    public static ResourceLocation getTextureLocation() {
        return TEXTURE;
    }
}
