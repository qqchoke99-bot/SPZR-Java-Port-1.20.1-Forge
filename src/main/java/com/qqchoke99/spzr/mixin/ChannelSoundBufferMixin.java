package com.qqchoke99.spzr.mixin;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.SoundBuffer;
import com.qqchoke99.spzr.client.SoftwareReverbDsp;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs software reverb before a positional static PCM buffer is uploaded to OpenAL. */
@Mixin(Channel.class)
public abstract class ChannelSoundBufferMixin {
    @Inject(method = "attachStaticBuffer", at = @At("HEAD"))
    private void spzr$applySoftwareReverb(SoundBuffer buffer, CallbackInfo callbackInfo) {
        if (this instanceof ChannelAccessMixin access) {
            SoftwareReverbDsp.processBeforeUpload(buffer, access.spzr$getSourceId());
        }
    }
}
