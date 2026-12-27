package com.melodyhud;

import com.melodyhud.client.ClientHud;
import com.melodyhud.client.MelodyKeys;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(MelodyHUD.MOD_ID)
public class MelodyHUD {
    public static final String MOD_ID = "melodyhud";
    public MelodyHUD() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
            MelodyKeys.register(modBus);
            MinecraftForge.EVENT_BUS.register(new ClientHud());
        }
    }
}
