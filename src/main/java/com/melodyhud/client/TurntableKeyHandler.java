
package com.melodyhud.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.melodyhud.MelodyHUD;

@Mod.EventBusSubscriber(
        modid = MelodyHUD.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = net.minecraftforge.api.distmarker.Dist.CLIENT
)
public final class TurntableKeyHandler {

    private TurntableKeyHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();

        while (MelodyKeys.TOGGLE_TURNTABLE.consumeClick()) {
            if (mc.screen instanceof TurntableScreen) {
                mc.setScreen(null);
            } else if (mc.screen == null) {
                mc.setScreen(new TurntableScreen());
            }
        }
    }
}
