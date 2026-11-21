package com.qqchoke99.spzr.acoustics;

public record OcclusionResult(boolean evaluated, double occlusion, float wallCutoff,
                              float lowpassCutoff, float directGain, float directCutoff,
                              int rayCount) {
    public static OcclusionResult skipped() {
        return new OcclusionResult(false, 0.0, 1.0f, 1.0f, 1.0f, 1.0f, 0);
    }
}
