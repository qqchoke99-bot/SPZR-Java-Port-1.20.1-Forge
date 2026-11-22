package com.qqchoke99.spzr.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;

/** Keeps Forge's client-only config-screen API out of dedicated-server class loading. */
public final class SPZRClientConfigRegistration {
    private SPZRClientConfigRegistration() {}

    public static void register() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                        (minecraft, parent) -> new SPZRConfigScreen(parent)));
    }
}
