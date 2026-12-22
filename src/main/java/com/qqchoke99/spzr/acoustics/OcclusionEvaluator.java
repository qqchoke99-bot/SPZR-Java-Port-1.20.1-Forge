package com.qqchoke99.spzr.acoustics;

/**
 * Portable translation of SPZR's direct-occlusion path. It only evaluates geometry
 * and returns normalized gain/cutoff targets; applying those targets to Minecraft's
 * sound channels belongs to the client integration layer.
 */
public final class OcclusionEvaluator {
    private static final double EPSILON = 1.0e-6;
    private static final double RAY_STEP = 1.0e-4;
    private static final double APERTURE_FRACTION = 0.5;

    private OcclusionEvaluator() {}

    public static OcclusionResult evaluate(AcousticWorld world, OcclusionConfig config,
                                           AcousticSound sound, OcclusionMode modes) {
        if (world == null || config == null || sound == null || modes == null
                || !config.enabled() || sound.relative() || (sound.ambient() && !config.evaluateAmbientSounds())
                || sound.source() == null || sound.listener() == null
                || !sound.source().isFinite() || !sound.listener().isFinite()
                || !Float.isFinite(sound.sourceMaxDistance()) || !Float.isFinite(sound.directGainScale())) {
            return OcclusionResult.skipped();
        }

        double maxDistance = Math.min(Math.max(0.0, sound.sourceMaxDistance()),
                config.maxSoundProcessingDistance()) * config.soundDistanceAllowance();
        Vec3 delta = sound.listener().subtract(sound.source());
        double distanceSquared = delta.lengthSquared();
        if (distanceSquared >= maxDistance * maxDistance) return OcclusionResult.skipped();

        AcousticWorld.MaterialAcoustics sourceMaterial = safeMaterial(world, BlockPos.containing(sound.source()));
        boolean submerged = sound.listenerUnderwater() || sourceMaterial.fluid();
        boolean needsTrace = modes.soundOcclusionEnabled() || modes.lowpassEnabled()
                || (modes.volume() && config.occlusionVolume() < 0.9999f);

        if (!needsTrace) {
            float cutoff = submerged ? clamp01(1.0f - config.underwaterFilter()) : 1.0f;
            return new OcclusionResult(true, 0.0, 1.0f, cutoff,
                    clamp01(sound.directGainScale()), cutoff, 0);
        }

        if (!world.queriesAvailable()) {
            // A failed world query must not be mistaken for a clear line of sight.
            return new OcclusionResult(true, 64.0, 0.0f, 0.01025f, 0.0f,
                    modes.lowpassEnabled() ? 0.01025f : 1.0f, 0);
        }

        TraceCounter counter = new TraceCounter();
        double occlusion = 0.0;
        if (distanceSquared > 0.30) {
            double primary = trace(world, config, sound.source(), sound.listener(), counter);
            if (config.strictOcclusion() || primary <= EPSILON) {
                occlusion = primary;
            } else {
                double variation = sound.blockCategory()
                        ? Math.max(config.occlusionVariation(), 0.49)
                        : config.occlusionVariation();
                double best = primary;
                if (variation > 0.0) {
                    Vec3 forward = delta.normalized();
                    Vec3 reference = Math.abs(forward.y()) < 0.9
                            ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
                    Vec3 tangent = cross(forward, reference).normalized();
                    Vec3 bitangent = cross(forward, tangent).normalized();
                    // Probe a small aperture at both ends of the path. Moving both ends by
                    // the same vector preserves the ray direction and misses thin doorways;
                    // independently offset endpoints also tests oblique paths through gaps.
                    Vec3[] lateral = {tangent, tangent.scale(-1), bitangent, bitangent.scale(-1)};
                    for (Vec3 side : lateral) {
                        Vec3 offset = side.scale(variation);
                        best = Math.min(best, trace(world, config, sound.source().add(offset),
                                sound.listener(), counter));
                        if (best <= EPSILON) break;
                        best = Math.min(best, trace(world, config, sound.source(),
                                sound.listener().add(offset), counter));
                        // The result only distinguishes a clear aperture from an obstructed
                        // one. Once a clear offset has been found, later probes cannot change
                        // the result, so stop spending client-thread raycasts here.
                        if (best <= EPSILON) break;
                    }
                }
                // A side ray through an opening reduces obstruction, but never makes a
                // blocked centre path completely dry/transparent.
                occlusion = best <= EPSILON ? primary * APERTURE_FRACTION : best;
            }
        }

        double effectiveOcclusion = Math.max(0.0, Math.min(occlusion, 64.0));
        double blockAbsorption = config.blockAbsorption();
        float wallCutoff = effectiveOcclusion <= EPSILON ? 1.0f
                : clamp01((float) Math.exp(-effectiveOcclusion * blockAbsorption * 3.0));
        float lowpass = 1.0f;
        if (effectiveOcclusion > EPSILON) {
            double effective = effectiveOcclusion * blockAbsorption;
            double cutoffHz = 205.0 + 2120.0 * Math.exp(-1.06 * effective)
                    + 17675.0 * Math.exp(-5.05 * effective);
            lowpass = (float) Math.max(0.01025, Math.min(cutoffHz / 20000.0, 1.0));
        }

        float directCutoff = modes.lowpassEnabled() ? lowpass : 1.0f;
        if (submerged) directCutoff *= 1.0f - config.underwaterFilter();
        float wallGain = modes.soundOcclusionEnabled() && effectiveOcclusion > EPSILON
                ? (float) Math.exp(-2.0 * effectiveOcclusion * blockAbsorption) : 1.0f;
        float volumeGain = 1.0f;
        if (modes.volume() && effectiveOcclusion > EPSILON) {
            float blockedAmount = clamp01(1.0f - wallCutoff);
            volumeGain = 1.0f - blockedAmount * (1.0f - config.occlusionVolume());
        }
        float directGain = clamp01(sound.directGainScale() * wallGain * volumeGain);
        return new OcclusionResult(true, effectiveOcclusion, wallCutoff, lowpass,
                directGain, clamp01(directCutoff), counter.rays);
    }

    private static Vec3 cross(Vec3 a, Vec3 b) {
        return new Vec3(a.y() * b.z() - a.z() * b.y(),
                a.z() * b.x() - a.x() * b.z(),
                a.x() * b.y() - a.y() * b.x());
    }

    private static double trace(AcousticWorld world, OcclusionConfig config, Vec3 from,
                                Vec3 to, TraceCounter counter) {
        double accumulated = 0.0;
        Vec3 origin = from;
        BlockPos lastBlock = BlockPos.containing(from);
        BlockPos listenerCell = BlockPos.containing(to);
        Vec3 rayStep = to.subtract(from).normalized().scale(RAY_STEP);

        for (int index = 0; index < config.maxOcclusionRays(); index++) {
            if (to.subtract(origin).lengthSquared() <= 1.0e-6) break;
            AcousticWorld.RayHit hit = world.raycast(origin, to, lastBlock);
            counter.rays++;
            if (hit == null || !hit.hit()) break;
            if (hit.point() == null || hit.block() == null || !hit.point().isFinite()) break;

            lastBlock = hit.block();
            origin = hit.point().add(rayStep);
            boolean listenerBlock = hit.block().equals(listenerCell)
                    && to.subtract(hit.point()).lengthSquared() <= 1.25;
            if (listenerBlock) continue;

            AcousticWorld.MaterialAcoustics profile = safeMaterial(world, hit.block());
            double absorption = profile.absorption();
            if (!world.sturdyFace(hit.block(), hit.normal() == null ? new Vec3(0, 0, 0) : hit.normal())) {
                absorption *= config.nonFullBlockOcclusionFactor();
            }
            accumulated += absorption;
            if (accumulated > 64.0) break;
        }
        return accumulated;
    }

    private static AcousticWorld.MaterialAcoustics safeMaterial(AcousticWorld world, BlockPos block) {
        AcousticWorld.MaterialAcoustics material = world.acousticsAt(block);
        return material == null ? new AcousticWorld.MaterialAcoustics(0.5f, 1.0f, false) : material;
    }

    private static float clamp01(float value) {
        if (!Float.isFinite(value)) return 0.0f;
        return Math.max(0.0f, Math.min(value, 1.0f));
    }

    private static final class TraceCounter {
        private int rays;
    }
}
