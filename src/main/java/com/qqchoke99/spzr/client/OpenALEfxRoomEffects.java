package com.qqchoke99.spzr.client;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.logging.LogUtils;
import com.qqchoke99.spzr.mixin.ChannelAccessMixin;
import com.qqchoke99.spzr.mixin.SoundEngineAccessMixin;
import net.minecraft.client.sounds.SoundEngine;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;
import org.slf4j.Logger;

import java.util.concurrent.atomic.AtomicBoolean;

/** Applies optional per-source OpenAL EFX reverb and echo on Minecraft's audio executor. */
public final class OpenALEfxRoomEffects {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicBoolean UNSUPPORTED_WARNED = new AtomicBoolean();
    private static final AtomicBoolean SEND_LIMIT_WARNED = new AtomicBoolean();
    private static long effectContext;
    private static int maxAuxiliarySends;
    private static int reverbEffect;
    private static int reverbSlot;
    private static int echoEffect;
    private static int echoSlot;
    private static int lastReverbStrength = -1;
    private static int lastEchoStrength = -1;

    private OpenALEfxRoomEffects() {}

    /** Must be called from Minecraft's audio executor, where the OpenAL context is current. */
    public static boolean isEfxAvailableOnAudioThread() {
        try {
            return ALC10.alcGetCurrentContext() != 0L && AL10.alIsExtensionPresent("AL_EXT_EFX");
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /**
     * Requests reverb and echo intensities as percentages. Zero detaches that send.
     * Channel sources are pooled, so every sound event explicitly resets or reapplies
     * both sends rather than inheriting effects from the previous sound.
     */
    public static void setStrengths(SoundEngine engine, Channel channel,
                                    int reverbStrength, int echoStrength) {
        if (engine == null || channel == null || !(channel instanceof ChannelAccessMixin access)
                || !(engine instanceof SoundEngineAccessMixin soundEngineAccess)) return;
        int reverb = Math.max(0, Math.min(100, reverbStrength));
        int echo = Math.max(0, Math.min(100, echoStrength));
        soundEngineAccess.spzr$getAudioExecutor().execute(() -> applyOnAudioThread(access, reverb, echo));
    }

    private static void applyOnAudioThread(ChannelAccessMixin channel, int reverbStrength, int echoStrength) {
        try {
            long context = ALC10.alcGetCurrentContext();
            if (context == 0L) return;
            if (!AL10.alIsExtensionPresent("AL_EXT_EFX")) {
                warnUnsupportedOnce("OpenAL EFX is unavailable; SPZR uses its software reflection fallback for reverb and echo.");
                return;
            }
            if (context != effectContext) {
                // EFX objects belong to a single OpenAL context and are destroyed with it.
                effectContext = context;
                reverbEffect = 0;
                reverbSlot = 0;
                echoEffect = 0;
                echoSlot = 0;
                lastReverbStrength = -1;
                lastEchoStrength = -1;
                long device = ALC10.alcGetContextsDevice(context);
                maxAuxiliarySends = Math.max(0, ALC10.alcGetInteger(device, EXTEfx.ALC_MAX_AUXILIARY_SENDS));
            }

            int source = channel.spzr$getSourceId();
            if (source == 0) return;

            // Detach old sends first because Minecraft recycles its OpenAL source IDs.
            if (maxAuxiliarySends > 0) detach(source, 0);
            if (maxAuxiliarySends > 1) detach(source, 1);

            boolean useReverb = reverbStrength > 0 && maxAuxiliarySends > 0;
            boolean useEcho = echoStrength > 0 && maxAuxiliarySends > (useReverb ? 1 : 0);
            if (reverbStrength > 0 && echoStrength > 0 && maxAuxiliarySends < 2
                    && SEND_LIMIT_WARNED.compareAndSet(false, true)) {
                LOGGER.warn("SPZR: OpenAL provides fewer than two auxiliary sends; reverb takes priority over echo.");
            }

            if (useReverb) {
                ensureReverb();
                if (lastReverbStrength != reverbStrength) {
                    updateReverb(reverbEffect, reverbStrength);
                    lastReverbStrength = reverbStrength;
                }
                AL11.alSource3i(source, EXTEfx.AL_AUXILIARY_SEND_FILTER, reverbSlot, 0, EXTEfx.AL_FILTER_NULL);
            }
            if (useEcho) {
                int sendIndex = useReverb ? 1 : 0;
                ensureEcho();
                if (lastEchoStrength != echoStrength) {
                    updateEcho(echoEffect, echoStrength);
                    lastEchoStrength = echoStrength;
                }
                AL11.alSource3i(source, EXTEfx.AL_AUXILIARY_SEND_FILTER, echoSlot, sendIndex, EXTEfx.AL_FILTER_NULL);
            }
        } catch (RuntimeException exception) {
            warnUnsupportedOnce("Could not apply OpenAL EFX room effects: " + exception.getClass().getSimpleName());
        }
    }

    private static void detach(int source, int sendIndex) {
        AL11.alSource3i(source, EXTEfx.AL_AUXILIARY_SEND_FILTER,
                EXTEfx.AL_EFFECTSLOT_NULL, sendIndex, EXTEfx.AL_FILTER_NULL);
    }

    private static void ensureReverb() {
        if (reverbEffect == 0) {
            reverbEffect = EXTEfx.alGenEffects();
            if (reverbEffect == 0) throw new IllegalStateException("reverb effect allocation failed");
            EXTEfx.alEffecti(reverbEffect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_REVERB);
            reverbSlot = EXTEfx.alGenAuxiliaryEffectSlots();
            if (reverbSlot == 0) throw new IllegalStateException("reverb slot allocation failed");
            EXTEfx.alAuxiliaryEffectSloti(reverbSlot, EXTEfx.AL_EFFECTSLOT_EFFECT, reverbEffect);
        }
    }

    private static void ensureEcho() {
        if (echoEffect == 0) {
            echoEffect = EXTEfx.alGenEffects();
            if (echoEffect == 0) throw new IllegalStateException("echo effect allocation failed");
            EXTEfx.alEffecti(echoEffect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_ECHO);
            echoSlot = EXTEfx.alGenAuxiliaryEffectSlots();
            if (echoSlot == 0) throw new IllegalStateException("echo slot allocation failed");
            EXTEfx.alAuxiliaryEffectSloti(echoSlot, EXTEfx.AL_EFFECTSLOT_EFFECT, echoEffect);
        }
    }

    private static void updateReverb(int effect, int strengthPercent) {
        float strength = strengthPercent / 100.0f;
        EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_DENSITY, 1.0f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_DIFFUSION, 0.85f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_GAIN, 0.28f * strength);
        EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_GAINHF, 0.82f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_DECAY_TIME, 1.35f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_DECAY_HFRATIO, 0.78f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_REFLECTIONS_GAIN, 0.18f * strength);
        EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_LATE_REVERB_GAIN, 0.45f * strength);
        EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_ROOM_ROLLOFF_FACTOR, 0.0f);
    }

    private static void updateEcho(int effect, int strengthPercent) {
        float strength = strengthPercent / 100.0f;
        EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_DELAY, 0.18f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_LRDELAY, 0.08f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_DAMPING, 0.45f);
        EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_FEEDBACK, 0.08f + 0.62f * strength);
        EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_SPREAD, 0.35f);
    }

    private static void warnUnsupportedOnce(String message) {
        if (UNSUPPORTED_WARNED.compareAndSet(false, true)) LOGGER.warn("SPZR: {}", message);
    }

}
