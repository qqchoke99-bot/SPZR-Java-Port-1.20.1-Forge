package com.qqchoke99.spzr.acoustics;

/** Snapshot of a sound/listener pair. Coordinates are world-space, in blocks/metres. */
public record AcousticSound(Vec3 source, Vec3 listener, boolean relative, boolean blockCategory,
                            boolean ambient, boolean listenerUnderwater, float directGainScale,
                            float sourceMaxDistance) {
}
