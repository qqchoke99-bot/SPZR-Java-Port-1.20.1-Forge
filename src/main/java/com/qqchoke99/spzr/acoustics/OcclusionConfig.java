package com.qqchoke99.spzr.acoustics;

/** Validated parameters for the portable direct-sound obstruction calculation. */
public record OcclusionConfig(
        boolean enabled,
        boolean evaluateAmbientSounds,
        boolean strictOcclusion,
        float blockAbsorption,
        float occlusionVolume,
        float occlusionVariation,
        float nonFullBlockOcclusionFactor,
        float underwaterFilter,
        int maxOcclusionRays,
        double maxSoundProcessingDistance,
        float soundDistanceAllowance) {

    public static OcclusionConfig defaults() {
        return new OcclusionConfig(true, false, false, 2.0f, 0.35f, 0.35f,
                0.25f, 0.9f, 20, 512.0, 4.0f);
    }

    public OcclusionConfig {
        blockAbsorption = clamp(blockAbsorption, 0.1f, 4.0f, 1.0f);
        occlusionVolume = clamp(occlusionVolume, 0.0f, 1.0f, 0.35f);
        occlusionVariation = clamp(occlusionVariation, 0.0f, 16.0f, 0.35f);
        nonFullBlockOcclusionFactor = clamp(nonFullBlockOcclusionFactor, 0.0f, 1.0f, 0.25f);
        underwaterFilter = clamp(underwaterFilter, 0.0f, 1.0f, 0.9f);
        maxOcclusionRays = Math.max(1, Math.min(maxOcclusionRays, 128));
        maxSoundProcessingDistance = Double.isFinite(maxSoundProcessingDistance)
                ? Math.max(0.0, Math.min(maxSoundProcessingDistance, 4096.0)) : 512.0;
        soundDistanceAllowance = clamp(soundDistanceAllowance, 1.0f, 6.0f, 4.0f);
    }

    private static float clamp(float value, float minimum, float maximum, float fallback) {
        return Float.isFinite(value) ? Math.max(minimum, Math.min(value, maximum)) : fallback;
    }
}
