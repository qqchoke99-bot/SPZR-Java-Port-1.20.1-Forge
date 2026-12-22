package com.qqchoke99.spzr.client;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.logging.LogUtils;
import com.qqchoke99.spzr.SPZRMod;
import com.qqchoke99.spzr.acoustics.AcousticSound;
import com.qqchoke99.spzr.acoustics.AirAbsorption;
import com.qqchoke99.spzr.acoustics.OcclusionConfig;
import com.qqchoke99.spzr.acoustics.OcclusionEvaluator;
import com.qqchoke99.spzr.acoustics.OcclusionMode;
import com.qqchoke99.spzr.acoustics.OcclusionResult;
import com.qqchoke99.spzr.acoustics.RoomGeometryEstimator;
import com.qqchoke99.spzr.acoustics.Vec3;
import com.qqchoke99.spzr.config.SPZRConfig;
import com.qqchoke99.spzr.mixin.SoundEngineAccessMixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.client.event.sound.PlayStreamingSourceEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.concurrent.atomic.AtomicLong;

/** Client-side sound event bridge. World reads are deferred onto the client thread. */
@Mod.EventBusSubscriber(modid = SPZRMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class SPZRClientEvents {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicLong SOUND_EVENTS = new AtomicLong();
    private static final AtomicLong EVALUATED_SOUNDS = new AtomicLong();
    private static final AtomicLong OCCLUDED_SOUNDS = new AtomicLong();
    private static final AtomicLong LAST_DIAGNOSTIC_NANOS = new AtomicLong();
    private static final RoomGeometryEstimator ROOM_ESTIMATOR = new RoomGeometryEstimator();
    private static net.minecraft.client.multiplayer.ClientLevel measuredLevel;
    private static Vec3 roomAnchor;
    private static int worldReadyTick;

    private SPZRClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (!SPZRConfig.ENABLED.get() || !SPZRConfig.REVERB.get()
                || !SPZRConfig.RT_AUDIO_BETA.get() || minecraft.level == null || minecraft.player == null) {
            ROOM_ESTIMATOR.reset();
            RTAudioRoomState.clear();
            measuredLevel = null;
            roomAnchor = null;
            worldReadyTick = 0;
            return;
        }

        Vec3 listener = new Vec3(minecraft.player.getX(), minecraft.player.getEyeY(), minecraft.player.getZ());
        boolean newWorld = measuredLevel != minecraft.level || roomAnchor == null;
        if (newWorld || listener.subtract(roomAnchor).lengthSquared() >= 9.0) {
            ROOM_ESTIMATOR.reset();
            RTAudioRoomState.clear();
            measuredLevel = minecraft.level;
            roomAnchor = listener;
            if (newWorld) worldReadyTick = minecraft.player.tickCount;
        }
        // Let chunk/entity setup settle after join or dimension change before doing even
        // bounded optional room probes. This feature is experimental and should not worsen
        // the first moments of world entry on mobile/low-end clients.
        if (minecraft.player.tickCount - worldReadyTick < 40) return;
        int interval = Math.max(1, SPZRConfig.ENVIRONMENT_UPDATE_TICKS.get());
        if (minecraft.player.tickCount % interval == 0) {
            // Four diffuse paths with three bounces cap this batch at 12 world raycasts.
            ROOM_ESTIMATOR.sample(MinecraftAcousticWorld.INSTANCE, listener, 4, 3);
            RTAudioRoomState.publish(ROOM_ESTIMATOR);
        }
    }

    @SubscribeEvent
    public static void onPlaySound(PlaySoundSourceEvent event) {
        scheduleOcclusion(event.getEngine(), event.getSound(), event.getChannel());
    }

    @SubscribeEvent
    public static void onPlayStreamingSound(PlayStreamingSourceEvent event) {
        scheduleOcclusion(event.getEngine(), event.getSound(), event.getChannel());
    }

    private static void scheduleOcclusion(SoundEngine engine, SoundInstance sound, Channel channel) {
        // Channel sources are pooled; reset the previous sound's filter immediately so
        // UI/relative sounds and sounds outside our processing range remain dry.
        OpenALEfxLowPass.setHighFrequencyGain(engine, channel, 1.0f);
        boolean positionalEffectsEnabled = SPZRConfig.ENABLED.get() && !sound.isRelative();
        int reverbStrength = positionalEffectsEnabled && SPZRConfig.REVERB.get()
                ? SPZRConfig.REVERB_STRENGTH.get() : 0;
        int echoStrength = positionalEffectsEnabled && SPZRConfig.ECHO.get()
                ? SPZRConfig.ECHO_STRENGTH.get() : 0;
        OpenALEfxRoomEffects.setStrengths(engine, channel, reverbStrength, echoStrength);
        if (positionalEffectsEnabled && !(sound instanceof SoftwareRoomEffects.EffectCopy)
                && !OpenALEfxRoomEffects.isEfxAvailableOnAudioThread()) {
            SoftwareRoomEffects.scheduleEcho(sound, echoStrength);
        }
        long eventNumber = SOUND_EVENTS.incrementAndGet();
        if (SPZRConfig.DEBUG_LOGGING.get() && eventNumber <= 3) {
            LOGGER.info("SPZR sound hook received event {}: category={}, relative={}, source=({}, {}, {})",
                    eventNumber, sound.getSource(), sound.isRelative(), sound.getX(), sound.getY(), sound.getZ());
        }
        if (!SPZRConfig.ENABLED.get() || !SPZRConfig.OCCLUSION.get() || sound.isRelative()) return;

        // Forge fires these callbacks from the sound-channel executor. Copy immutable
        // sound parameters here, then do all ClientLevel reads on the Minecraft thread.
        SoundSnapshot snapshot = new SoundSnapshot(
                new Vec3(sound.getX(), sound.getY(), sound.getZ()),
                sound.getVolume(), sound.getSource(),
                sound.getSource() == SoundSource.BLOCKS,
                sound.getSource() == SoundSource.AMBIENT,
                sound.isRelative());
        Minecraft.getInstance().execute(() -> applyOcclusion(engine, snapshot, channel));
    }

    private static void applyOcclusion(SoundEngine engine, SoundSnapshot sound, Channel channel) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || sound.relative()) return;

        net.minecraft.world.phys.Vec3 listener = minecraft.player.getEyePosition();
        AcousticSound input = new AcousticSound(sound.source(),
                new Vec3(listener.x, listener.y, listener.z), false,
                sound.blockCategory(), sound.ambient(), minecraft.player.isUnderWater(),
                1.0f, 16.0f);
        OcclusionConfig config = new OcclusionConfig(
                SPZRConfig.ENABLED.get(), false, false,
                2.0f * SPZRConfig.OCCLUSION_STRENGTH.get() / 100.0f,
                0.35f, 0.35f, 0.25f, 0.9f, 20,
                SPZRConfig.MAX_PROCESSING_DISTANCE.get(), 4.0f);
        OcclusionMode modes = new OcclusionMode(SPZRConfig.OCCLUSION.get(),
                SPZRConfig.SOUND_OCCLUSION.get(), SPZRConfig.OCCLUSION_LOWPASS.get(),
                SPZRConfig.OCCLUSION_VOLUME.get());

        OcclusionResult result = OcclusionEvaluator.evaluate(
                MinecraftAcousticWorld.INSTANCE, config, input, modes);
        if (!result.evaluated()) {
            reportDiagnostics(sound, false, 0.0, 1.0f, 1.0f, 0);
            return;
        }

        EVALUATED_SOUNDS.incrementAndGet();
        if (result.occlusion() > 1.0e-6) OCCLUDED_SOUNDS.incrementAndGet();
        float categoryVolume = minecraft.options.getSoundSourceVolume(sound.sourceCategory());
        float targetGain = sound.volume() * categoryVolume * result.directGain();
        float safeTargetGain = Float.isFinite(targetGain) ? Math.max(0.0f, targetGain) : 0.0f;
        if (engine instanceof SoundEngineAccessMixin audioEngine) {
            audioEngine.spzr$getAudioExecutor().execute(() -> channel.setVolume(safeTargetGain));
        } else {
            channel.setVolume(safeTargetGain);
        }
        float cutoff = SPZRConfig.OCCLUSION_LOWPASS.get() ? result.directCutoff() : 1.0f;
        if (SPZRConfig.OCCLUSION_LOWPASS.get() && SPZRConfig.RT_AUDIO_BETA.get()) {
            double pathLength = new Vec3(sound.source().x() - listener.x,
                    sound.source().y() - listener.y, sound.source().z() - listener.z).length();
            cutoff = Math.min(cutoff, AirAbsorption.cutoffNormalized(pathLength));
        }
        OpenALEfxLowPass.setHighFrequencyGain(engine, channel, cutoff);
        reportDiagnostics(sound, true, result.occlusion(), result.directGain(),
                cutoff, result.rayCount());
    }

    private static void reportDiagnostics(SoundSnapshot sound, boolean evaluated, double occlusion,
                                          float gain, float lowpass, int rays) {
        if (!SPZRConfig.DEBUG_LOGGING.get()) return;
        long now = System.nanoTime();
        long previous = LAST_DIAGNOSTIC_NANOS.get();
        if (now - previous < 5_000_000_000L || !LAST_DIAGNOSTIC_NANOS.compareAndSet(previous, now)) return;
        LOGGER.info("SPZR occlusion: events={}, evaluated={}, occluded={}, latestEvaluated={}, " +
                        "latestOcclusion={}, latestGain={}, lowpassTarget={}, rays={}, sourceCategory={}, " +
                        "source=({}, {}, {})",
                SOUND_EVENTS.get(), EVALUATED_SOUNDS.get(), OCCLUDED_SOUNDS.get(), evaluated,
                occlusion, gain, lowpass, rays, sound.sourceCategory(),
                sound.source().x(), sound.source().y(), sound.source().z());
    }

    private record SoundSnapshot(Vec3 source, float volume, SoundSource sourceCategory,
                                 boolean blockCategory, boolean ambient, boolean relative) {}
}
