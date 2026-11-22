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

/** Delayed-repeat fallback for echo when the OpenAL EFX echo effect is unavailable. */
public final class SoftwareRoomEffects {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicBoolean FALLBACK_LOGGED = new AtomicBoolean();
    private static final int MAX_COPIES_PER_TICK = 32;
    private static final int[] ECHO_DELAYS_TICKS = {4, 9, 15};
    private static final float[] ECHO_GAINS = {0.44f, 0.28f, 0.16f};

    private static long limiterTick = Long.MIN_VALUE;
    private static int copiesThisTick;

    private SoftwareRoomEffects() {}

    /** Queue bounded delayed one-shot echoes on the client thread. */
    public static void scheduleEcho(SoundInstance original, int echoStrength) {
        if (original == null || original instanceof EffectCopy || original instanceof TickableSoundInstance
                || original.isRelative() || original.isLooping()
                || original.getSound() == null || original.getSound().shouldStream()
                || echoStrength <= 0) return;
        if (FALLBACK_LOGGED.compareAndSet(false, true)) {
            LOGGER.info("SPZR: using delayed-copy software echo because OpenAL EFX is unavailable.");
        }

        int echo = Math.max(0, Math.min(100, echoStrength));
        Minecraft.getInstance().execute(() -> scheduleOnClientThread(original, echo));
    }

    private static void scheduleOnClientThread(SoundInstance original, int echoStrength) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.isPaused()) return;
        SoundManager soundManager = minecraft.getSoundManager();
        long tick = minecraft.level.getGameTime();
        if (tick != limiterTick) {
            limiterTick = tick;
            copiesThisTick = 0;
        }

        for (int i = 0; i < ECHO_DELAYS_TICKS.length; i++) {
            float gain = ECHO_GAINS[i] * echoStrength / 100.0f;
            if (copiesThisTick >= MAX_COPIES_PER_TICK || gain <= 0.001f) return;
            copiesThisTick++;
            soundManager.playDelayed(new EffectCopy(original, gain), ECHO_DELAYS_TICKS[i]);
        }
    }

    /** Marker prevents generated echoes from recursively generating more echoes. */
    public static final class EffectCopy implements SoundInstance {
        private final SoundInstance original;
        private final float gain;

        private EffectCopy(SoundInstance original, float gain) {
            this.original = original;
            this.gain = gain;
        }

        @Override public ResourceLocation getLocation() { return original.getLocation(); }
        @Override public WeighedSoundEvents resolve(SoundManager manager) { return original.resolve(manager); }
        @Override public Sound getSound() { return original.getSound(); }
        @Override public SoundSource getSource() { return original.getSource(); }
        @Override public boolean isLooping() { return false; }
        @Override public boolean isRelative() { return original.isRelative(); }
        @Override public int getDelay() { return 0; }
        @Override public float getVolume() { return original.getVolume() * gain; }
        @Override public float getPitch() { return original.getPitch(); }
        @Override public double getX() { return original.getX(); }
        @Override public double getY() { return original.getY(); }
        @Override public double getZ() { return original.getZ(); }
        @Override public Attenuation getAttenuation() { return original.getAttenuation(); }
        @Override public boolean canStartSilent() { return original.canStartSilent(); }
        @Override public boolean canPlaySound() { return original.canPlaySound(); }
    }
}
