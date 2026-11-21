package com.qqchoke99.spzr.acoustics;

/** Independent SPZR switches. Volume may stay active while the sound-occlusion toggle is off. */
public record OcclusionMode(boolean occlusionModule, boolean soundOcclusion,
                            boolean lowpass, boolean volume) {
    public boolean soundOcclusionEnabled() { return occlusionModule && soundOcclusion; }
    public boolean lowpassEnabled() { return occlusionModule && lowpass; }
    public boolean anyEnabled() { return soundOcclusionEnabled() || lowpassEnabled() || volume; }
}
