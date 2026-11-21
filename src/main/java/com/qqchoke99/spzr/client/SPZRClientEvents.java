package com.qqchoke99.spzr.client;

import com.mojang.blaze3d.audio.Channel;
import com.qqchoke99.spzr.SPZRMod;
import com.qqchoke99.spzr.acoustics.AcousticSound;
import com.qqchoke99.spzr.acoustics.OcclusionConfig;
import com.qqchoke99.spzr.acoustics.OcclusionEvaluator;
import com.qqchoke99.spzr.acoustics.OcclusionMode;
import com.qqchoke99.spzr.acoustics.OcclusionResult;
import com.qqchoke99.spzr.acoustics.Vec3;
import com.qqchoke99.spzr.config.SPZRConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.client.event.sound.PlayStreamingSourceEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-side sound event bridge. World reads are deferred onto the client thread. */
@Mod.EventBusSubscriber(modid = SPZRMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class SPZRClientEvents {
    private SPZRClientEvents() {}

    @SubscribeEvent
    public static void onPlaySound(PlaySoundSourceEvent event) {
        scheduleOcclusion(event.getSound(), event.getChannel());
    }

    @SubscribeEvent
    public static void onPlayStreamingSound(PlayStreamingSourceEvent event) {
        scheduleOcclusion(event.getSound(), event.getChannel());
    }

    private static void scheduleOcclusion(SoundInstance sound, Channel channel) {
        if (!SPZRConfig.ENABLED.get() || !SPZRConfig.OCCLUSION.get() || sound.isRelative()) return;

        // Forge fires these callbacks from the sound-channel executor. Copy immutable
        // sound parameters here, then do all ClientLevel reads on the Minecraft thread.
        SoundSnapshot snapshot = new SoundSnapshot(
                new Vec3(sound.getX(), sound.getY(), sound.getZ()),
                sound.getVolume(), sound.getSource(),
                sound.getSource() == SoundSource.BLOCKS,
                sound.getSource() == SoundSource.AMBIENT,
                sound.isRelative());
        Minecraft.getInstance().execute(() -> applyOcclusion(snapshot, channel));
    }

    private static void applyOcclusion(SoundSnapshot sound, Channel channel) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || sound.relative()) return;

        net.minecraft.world.phys.Vec3 listener = minecraft.player.getEyePosition();
        AcousticSound input = new AcousticSound(sound.source(),
                new Vec3(listener.x, listener.y, listener.z), false,
                sound.blockCategory(), sound.ambient(), minecraft.player.isUnderWater(),
                1.0f, 16.0f);
        OcclusionConfig config = new OcclusionConfig(
                SPZRConfig.ENABLED.get(), false, false, 1.0f,
                0.35f, 0.35f, 0.25f, 0.9f, 20,
                SPZRConfig.MAX_PROCESSING_DISTANCE.get(), 4.0f);
        OcclusionMode modes = new OcclusionMode(SPZRConfig.OCCLUSION.get(),
                SPZRConfig.SOUND_OCCLUSION.get(), SPZRConfig.OCCLUSION_LOWPASS.get(),
                SPZRConfig.OCCLUSION_VOLUME.get());

        OcclusionResult result = OcclusionEvaluator.evaluate(
                MinecraftAcousticWorld.INSTANCE, config, input, modes);
        if (!result.evaluated()) return;

        float categoryVolume = minecraft.options.getSoundSourceVolume(sound.sourceCategory());
        float targetGain = sound.volume() * categoryVolume * result.directGain();
        channel.setVolume(Float.isFinite(targetGain) ? Math.max(0.0f, targetGain) : 0.0f);
    }

    private record SoundSnapshot(Vec3 source, float volume, SoundSource sourceCategory,
                                 boolean blockCategory, boolean ambient, boolean relative) {}
}
