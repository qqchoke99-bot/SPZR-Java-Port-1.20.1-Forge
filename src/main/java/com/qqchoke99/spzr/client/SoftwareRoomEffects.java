package com.qqchoke99.spzr.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.slf4j.Logger;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Approximate backend-independent room effects for audio devices without OpenAL EFX.
 * Reverb is represented by short, quiet reflections; echo uses longer decaying repeats.
 */
public final class SoftwareRoomEffects {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicBoolean FALLBACK_LOGGED = new AtomicBoolean();
    private static final int MAX_COPIES_PER_TICK = 48;
    private static final int[] REVERB_DELAYS_TICKS = {1, 2, 3, 4, 5, 6, 7, 8};
    private static final float[] REVERB_GAINS = {0.14f, 0.11f, 0.085f, 0.065f, 0.05f, 0.035f, 0.025f, 0.015f};
    private static final float[] REVERB_PITCH_SCALES = {0.994f, 1.006f, 0.990f, 1.010f,
            0.996f, 1.004f, 0.992f, 1.008f};
    private static final int[] ECHO_DELAYS_TICKS = {4, 9, 15};
    private static final float[] ECHO_GAINS = {0.44f, 0.28f, 0.16f};

    private static long limiterTick = Long.MIN_VALUE;
    private static int copiesThisTick;

    private SoftwareRoomEffects() {}

    /** Queue bounded, delayed one-shot copies on the client thread. */
    public static void schedule(SoundInstance original, int reverbStrength, int echoStrength) {
        if (original == null || original instanceof EffectCopy || original instanceof TickableSoundInstance
                || original.isRelative() || original.isLooping()
                || original.getSound() == null || original.getSound().shouldStream()
                || (reverbStrength <= 0 && echoStrength <= 0)) return;
        if (FALLBACK_LOGGED.compareAndSet(false, true)) {
            LOGGER.info("SPZR: using software delayed-copy room effects because OpenAL EFX is unavailable.");
        }

        int reverb = Math.max(0, Math.min(100, reverbStrength));
        int echo = Math.max(0, Math.min(100, echoStrength));
        Minecraft.getInstance().execute(() -> scheduleOnClientThread(original, reverb, echo));
    }

    private static void scheduleOnClientThread(SoundInstance original, int reverbStrength, int echoStrength) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.isPaused()) return;
        SoundManager soundManager = minecraft.getSoundManager();
        long tick = minecraft.level.getGameTime();
        if (tick != limiterTick) {
            limiterTick = tick;
            copiesThisTick = 0;
        }

        if (reverbStrength > 0) {
            for (int i = 0; i < REVERB_DELAYS_TICKS.length; i++) {
                scheduleCopy(soundManager, original, REVERB_DELAYS_TICKS[i],
                        REVERB_GAINS[i] * reverbStrength / 100.0f, REVERB_PITCH_SCALES[i]);
            }
        }
        if (echoStrength > 0) {
            for (int i = 0; i < ECHO_DELAYS_TICKS.length; i++) {
                scheduleCopy(soundManager, original, ECHO_DELAYS_TICKS[i],
                        ECHO_GAINS[i] * echoStrength / 100.0f, 1.0f);
            }
        }
    }

    private static void scheduleCopy(SoundManager soundManager, SoundInstance original,
                                     int delayTicks, float gain, float pitchScale) {
        if (copiesThisTick >= MAX_COPIES_PER_TICK || gain <= 0.001f) return;
        copiesThisTick++;
        soundManager.playDelayed(new EffectCopy(original, gain, pitchScale), delayTicks);
    }

    /** Marker prevents generated reflections from recursively generating more reflections. */
    public static final class EffectCopy implements SoundInstance {
        private final SoundInstance original;
        private final float gain;
        private final float pitchScale;

        private EffectCopy(SoundInstance original, float gain, float pitchScale) {
            this.original = original;
            this.gain = gain;
            this.pitchScale = pitchScale;
        }

        @Override public ResourceLocation getLocation() { return original.getLocation(); }
        @Override public WeighedSoundEvents resolve(SoundManager manager) { return original.resolve(manager); }
        @Override public Sound getSound() { return original.getSound(); }
        @Override public SoundSource getSource() { return original.getSource(); }
        @Override public boolean isLooping() { return false; }
        @Override public boolean isRelative() { return original.isRelative(); }
        @Override public int getDelay() { return 0; }
        @Override public float getVolume() { return original.getVolume() * gain; }
        @Override public float getPitch() { return original.getPitch() * pitchScale; }
        @Override public double getX() { return original.getX(); }
        @Override public double getY() { return original.getY(); }
        @Override public double getZ() { return original.getZ(); }
        @Override public Attenuation getAttenuation() { return original.getAttenuation(); }
        @Override public boolean canStartSilent() { return original.canStartSilent(); }
        @Override public boolean canPlaySound() { return original.canPlaySound(); }
    }
}
