package com.qqchoke99.spzr.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client-side switches for SPZR's audio processing; some toggles are future integration points. */
public final class SPZRConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.BooleanValue OCCLUSION;
    public static final ForgeConfigSpec.BooleanValue SOUND_OCCLUSION;
    public static final ForgeConfigSpec.BooleanValue OCCLUSION_VOLUME;
    public static final ForgeConfigSpec.BooleanValue OCCLUSION_LOWPASS;
    public static final ForgeConfigSpec.BooleanValue REVERB;
    public static final ForgeConfigSpec.BooleanValue ECHO;
    public static final ForgeConfigSpec.BooleanValue DOPPLER;
    public static final ForgeConfigSpec.BooleanValue RT_AUDIO_BETA;
    public static final ForgeConfigSpec.BooleanValue DEBUG_LOGGING;
    public static final ForgeConfigSpec.IntValue OCCLUSION_STRENGTH;
    public static final ForgeConfigSpec.IntValue REVERB_STRENGTH;
    public static final ForgeConfigSpec.IntValue ECHO_STRENGTH;
    public static final ForgeConfigSpec.IntValue ENVIRONMENT_UPDATE_TICKS;
    public static final ForgeConfigSpec.DoubleValue MAX_PROCESSING_DISTANCE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("audio");
        ENABLED = builder.comment("Master switch for SPZR audio processing.")
                .define("enabled", true);
        OCCLUSION = builder.comment("Master switch for sound obstruction processing.")
                .define("occlusion", true);
        SOUND_OCCLUSION = builder.comment("Attenuate sounds through obstructing materials.")
                .define("soundOcclusion", true);
        OCCLUSION_VOLUME = builder.comment("Attenuate sounds that pass through solid blocks.")
                .define("occlusionVolume", true);
        OCCLUSION_LOWPASS = builder.comment("Muffle obstructed sounds with a low-pass filter.")
                .define("occlusionLowpass", true);
        REVERB = builder.comment("Enable room reverb when the Java audio backend supports it.")
                .define("reverb", true);
        ECHO = builder.comment("Enable discrete reflections when supported by the audio backend.")
                .define("echo", true);
        DOPPLER = builder.comment("Enable Doppler pitch shift for moving sound sources.")
                .define("doppler", false);
        RT_AUDIO_BETA = builder.comment(
                        "Experimental diffuse-chord room measurement and distance-based air absorption. " +
                        "Extra client-side raycasts are bounded and delayed briefly after world entry; air absorption " +
                        "uses the existing low-pass effect where the audio backend supports it.")
                .define("rtAudioBeta", false);
        DEBUG_LOGGING = builder.comment("Write rate-limited sound/occlusion diagnostics to the log.")
                .define("debugLogging", true);
        OCCLUSION_STRENGTH = builder.comment("Occlusion attenuation strength, from 0% (off) to 200% (very strong).")
                .defineInRange("occlusionStrength", 100, 0, 200);
        REVERB_STRENGTH = builder.comment("OpenAL EFX reverb intensity, from 0% (off) to 100% (maximum).")
                .defineInRange("reverbStrength", 25, 0, 100);
        ECHO_STRENGTH = builder.comment("OpenAL EFX echo intensity, from 0% (off) to 100% (maximum).")
                .defineInRange("echoStrength", 10, 0, 100);
        ENVIRONMENT_UPDATE_TICKS = builder.comment("Ticks between room/environment measurements.")
                .defineInRange("environmentUpdateTicks", 10, 1, 100);
        MAX_PROCESSING_DISTANCE = builder.comment("Maximum listener-to-source distance processed.")
                .defineInRange("maxProcessingDistance", 64.0, 8.0, 256.0);
        builder.pop();
        SPEC = builder.build();
    }

    private SPZRConfig() {}
}
