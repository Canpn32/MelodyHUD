
package com.melodyhud;

import com.melodyhud.client.ClientHud;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.api.distmarker.Dist;

@Mod(MelodyHUD.MOD_ID)
public class MelodyHUD {

    public static final String MOD_ID = "melodyhud";

    public MelodyHUD() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            MinecraftForge.EVENT_BUS.register(new ClientHud());
        }
    }
}

