package com.qqchoke99.spzr;

import com.qqchoke99.spzr.config.SPZRConfig;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(SPZRMod.MOD_ID)
public final class SPZRMod {
    public static final String MOD_ID = "spzr";

    public SPZRMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SPZRConfig.SPEC);
    }
}
