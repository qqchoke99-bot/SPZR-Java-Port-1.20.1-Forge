package com.qqchoke99.spzr.client;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.logging.LogUtils;
import com.qqchoke99.spzr.mixin.ChannelAccessMixin;
import com.qqchoke99.spzr.mixin.SoundEngineAccessMixin;
import net.minecraft.client.sounds.SoundEngine;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.EXTEfx;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** Attaches a reusable OpenAL EFX low-pass filter to Minecraft's own source channels. */
public final class OpenALEfxLowPass {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<Integer, Integer> FILTERS_BY_SOURCE = new HashMap<>();
    private static final AtomicBoolean UNSUPPORTED_WARNED = new AtomicBoolean();
    private static long filterContext;

    private OpenALEfxLowPass() {}

    /**
     * Requests a normalized high-frequency gain (0 = strongly muffled, 1 = bypass).
     * All native OpenAL work is dispatched through the channel's audio executor.
     */
    public static void setHighFrequencyGain(SoundEngine engine, Channel channel, float gain) {
        if (engine == null || channel == null || !(channel instanceof ChannelAccessMixin access)
                || !(engine instanceof SoundEngineAccessMixin soundEngineAccess)) return;
        float safeGain = Float.isFinite(gain) ? Math.max(0.0f, Math.min(gain, 1.0f)) : 1.0f;
        soundEngineAccess.spzr$getAudioExecutor().execute(() -> applyOnAudioThread(access, safeGain));
    }

    private static void applyOnAudioThread(ChannelAccessMixin channel, float highFrequencyGain) {
        try {
            long context = ALC10.alcGetCurrentContext();
            if (context == 0L) return;
            if (!AL.getCapabilities().AL_EXT_EFX) {
                warnUnsupportedOnce("OpenAL EFX is unavailable; SPZR low-pass is bypassed on this device.");
                return;
            }
            if (context != filterContext) {
                // OpenAL discards filter objects when its context is destroyed. Forget old
                // numeric IDs rather than trying to delete them in the replacement context.
                FILTERS_BY_SOURCE.clear();
                filterContext = context;
            }

            int source = channel.spzr$getSourceId();
            if (source == 0) return;
            Integer filter = FILTERS_BY_SOURCE.get(source);
            if (filter == null) {
                if (highFrequencyGain >= 0.9999f) return;
                int created = EXTEfx.alGenFilters();
                if (created == 0) {
                    warnUnsupportedOnce("OpenAL could not allocate an EFX low-pass filter.");
                    return;
                }
                EXTEfx.alFilteri(created, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
                EXTEfx.alFilterf(created, EXTEfx.AL_LOWPASS_GAIN, 1.0f);
                filter = created;
                FILTERS_BY_SOURCE.put(source, filter);
            }

            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, highFrequencyGain);
            AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, filter);
        } catch (RuntimeException exception) {
            warnUnsupportedOnce("Could not apply OpenAL EFX low-pass: " + exception.getClass().getSimpleName());
        }
    }

    private static void warnUnsupportedOnce(String message) {
        if (UNSUPPORTED_WARNED.compareAndSet(false, true)) LOGGER.warn("SPZR: {}", message);
    }
}
