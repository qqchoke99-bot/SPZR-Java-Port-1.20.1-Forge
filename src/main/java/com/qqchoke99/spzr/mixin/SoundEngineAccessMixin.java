package com.qqchoke99.spzr.mixin;

import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundEngineExecutor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Access to Minecraft's serialized sound thread for safe OpenAL work. */
@Mixin(SoundEngine.class)
public interface SoundEngineAccessMixin {
    @Accessor("executor")
    SoundEngineExecutor spzr$getAudioExecutor();
}
