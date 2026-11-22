package com.qqchoke99.spzr.mixin;

import com.mojang.blaze3d.audio.Channel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Narrow access to the OpenAL source and executor owned by Minecraft's channel wrapper. */
@Mixin(Channel.class)
public interface ChannelAccessMixin {
    @Accessor("source")
    int spzr$getSourceId();

    @Invoker("execute")
    void spzr$executeOnAudioThread(Runnable operation);
}
