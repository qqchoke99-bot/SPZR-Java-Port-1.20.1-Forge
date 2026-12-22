package com.qqchoke99.spzr.acoustics;

/**
 * ISO 9613-1 atmospheric absorption approximation used by the newer SPZR physics pass.
 * Converts high-frequency air loss over a source path into the normalized cutoff expected
 * by SPZR's two-pole low-pass (1 = open, 0 = darkest). Pure math; safe to use in tests.
 */
public final class AirAbsorption {
    public static final double REFERENCE_FREQUENCY_HZ = 8_000.0;
    private static final double REFERENCE_TEMPERATURE_K = 293.15;
    private static final double REFERENCE_PRESSURE_KPA = 101.325;
    private static final double TRIPLE_POINT_K = 273.16;

    private AirAbsorption() {}

    /** Returns atmospheric attenuation in dB/m, using ISO 9613-1 equation (5). */
    public static double isoDbPerMeter(double frequencyHz, double temperatureC,
                                       double relativeHumidityPercent, double pressureKpa) {
        if (!Double.isFinite(frequencyHz)) return 0.0;
        double frequency = clamp(frequencyHz, 20.0, 20_000.0);
        double temperature = clampFinite(temperatureC, -20.0, 50.0, 20.0);
        double humidity = clampFinite(relativeHumidityPercent, 10.0, 100.0, 50.0);
        double pressure = clampFinite(pressureKpa, 1.0, 200.0, REFERENCE_PRESSURE_KPA);
        double temperatureK = temperature + 273.15;
        if (!(temperatureK > 1.0)) return 0.0;

        double saturationPressure = REFERENCE_PRESSURE_KPA * Math.pow(10.0,
                -6.8346 * Math.pow(TRIPLE_POINT_K / temperatureK, 1.261) + 4.6151);
        double waterConcentration = humidity * saturationPressure / pressure;
        double oxygenRelaxation = (pressure / REFERENCE_PRESSURE_KPA)
                * (24.0 + 4.04e4 * waterConcentration * (0.02 + waterConcentration)
                / (0.391 + waterConcentration));
        double temperatureRatio = temperatureK / REFERENCE_TEMPERATURE_K;
        double nitrogenRelaxation = (pressure / REFERENCE_PRESSURE_KPA)
                * Math.pow(temperatureRatio, -0.5)
                * (9.0 + 280.0 * waterConcentration
                * Math.exp(-4.170 * (Math.pow(temperatureRatio, -1.0 / 3.0) - 1.0)));
        if (!(oxygenRelaxation > 0.0) || !(nitrogenRelaxation > 0.0)) return 0.0;

        double fSquared = frequency * frequency;
        double bracket = 1.84e-11 * (REFERENCE_PRESSURE_KPA / pressure)
                * Math.sqrt(temperatureRatio)
                + Math.pow(temperatureRatio, -2.5)
                * (0.01275 * Math.exp(-2239.1 / temperatureK)
                * oxygenRelaxation / (oxygenRelaxation * oxygenRelaxation + fSquared)
                + 0.1068 * Math.exp(-3352.0 / temperatureK)
                * nitrogenRelaxation / (nitrogenRelaxation * nitrogenRelaxation + fSquared));
        double result = 8.686 * fSquared * bracket;
        return Double.isFinite(result) && result > 0.0 ? result : 0.0;
    }

    /**
     * Maps the ISO 8 kHz loss over distance to a two-pole Butterworth cutoff.
     * Returns unity for invalid/zero distance and floors at 0.05 (1 kHz).
     */
    public static float cutoffNormalized(double distanceMeters) {
        if (!Double.isFinite(distanceMeters) || !(distanceMeters > 0.0)) return 1.0f;
        double distance = Math.min(distanceMeters, 1_000.0);
        double lossDb = isoDbPerMeter(REFERENCE_FREQUENCY_HZ, 20.0, 50.0,
                REFERENCE_PRESSURE_KPA) * distance;
        if (!(lossDb > 1.0e-4)) return 1.0f;
        double responseRatio = Math.pow(10.0, lossDb / 10.0) - 1.0;
        if (!(responseRatio > 0.0)) return 1.0f;
        double cutoffHz = REFERENCE_FREQUENCY_HZ / Math.pow(responseRatio, 0.25);
        if (!Double.isFinite(cutoffHz)) return 1.0f;
        return (float) clamp(cutoffHz / 20_000.0, 0.05, 1.0);
    }

    private static double clampFinite(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? clamp(value, min, max) : fallback;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(value, max));
    }
}
