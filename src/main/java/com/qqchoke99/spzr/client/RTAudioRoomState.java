package com.qqchoke99.spzr.client;

import com.qqchoke99.spzr.acoustics.RoomGeometryEstimator;

/** Thread-safe handoff of game-thread room measurements to the sound-buffer upload hook. */
public final class RTAudioRoomState {
    private static volatile double measuredRt60Seconds = Double.NaN;

    private RTAudioRoomState() {}

    public static double measuredRt60Seconds() { return measuredRt60Seconds; }

    static void publish(RoomGeometryEstimator estimator) {
        measuredRt60Seconds = estimator == null ? Double.NaN : estimator.rt60Seconds();
    }

    static void clear() { measuredRt60Seconds = Double.NaN; }
}
