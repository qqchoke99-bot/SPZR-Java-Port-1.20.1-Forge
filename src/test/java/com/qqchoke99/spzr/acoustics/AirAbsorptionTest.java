package com.qqchoke99.spzr.acoustics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AirAbsorptionTest {
    @Test
    void isoLossIsFinitePositiveAndIncreasesTowardHighFrequency() {
        double low = AirAbsorption.isoDbPerMeter(1_000.0, 20.0, 50.0, 101.325);
        double high = AirAbsorption.isoDbPerMeter(8_000.0, 20.0, 50.0, 101.325);

        assertTrue(Double.isFinite(low) && low > 0.0);
        assertTrue(Double.isFinite(high) && high > low);
    }

    @Test
    void longerPathNeverRaisesTheHighFrequencyCutoff() {
        float near = AirAbsorption.cutoffNormalized(5.0);
        float far = AirAbsorption.cutoffNormalized(100.0);

        assertTrue(near <= 1.0f && near > 0.0f);
        assertTrue(far <= near);
        assertEquals(1.0f, AirAbsorption.cutoffNormalized(0.0));
        assertEquals(1.0f, AirAbsorption.cutoffNormalized(Double.NaN));
    }
}
