
package com.melodyhud.client;

import com.melodyhud.MelodyHUD;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(
        modid = MelodyHUD.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = net.minecraftforge.api.distmarker.Dist.CLIENT
)
public final class MelodyKeys {

    public static final KeyMapping TOGGLE_HUD = new KeyMapping(
            "key.melodyhud.toggle",
            GLFW.GLFW_KEY_H,
            "key.categories.melodyhud"
    );

    public static final KeyMapping TOGGLE_TURNTABLE = new KeyMapping(
            "key.melodyhud.turntable",
            GLFW.GLFW_KEY_B,
            "key.categories.melodyhud"
    );

    private MelodyKeys() {
    }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_HUD);
        event.register(TOGGLE_TURNTABLE);
    }
}
