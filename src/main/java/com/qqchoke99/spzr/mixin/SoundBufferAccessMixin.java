package com.qqchoke99.spzr.mixin;

import com.mojang.blaze3d.audio.SoundBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;

/** Access to the PCM payload before Minecraft uploads a static sound buffer. */
@Mixin(SoundBuffer.class)
public interface SoundBufferAccessMixin {
    @Accessor("data")
    ByteBuffer spzr$getData();

    @Mutable
    @Accessor("data")
    void spzr$setData(ByteBuffer data);

    @Accessor("format")
    AudioFormat spzr$getFormat();
}
