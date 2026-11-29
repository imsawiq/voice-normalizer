package org.sawiq.voicenormalizer.dsp;

/** Conversions between decibels and linear amplitude, relative to full scale. */
public final class Decibels {
    /** What silence reads as, rather than negative infinity. */
    public static final double SILENCE = -120.0;

    private Decibels() {
    }

    public static double toGain(double decibels) {
        return Math.pow(10.0, decibels / 20.0);
    }

    /** @param amplitude 0..1 of full scale */
    public static double fromAmplitude(double amplitude) {
        return amplitude <= 1e-6 ? SILENCE : 20.0 * Math.log10(amplitude);
    }
}
