package org.sawiq.voicenormalizer.dsp;

import java.util.Random;

/** Test voices, cut into 20 ms frames, the size the voice mods deliver. */
public final class Signals {
    public static final int RATE = 48_000;
    public static final int FRAME = 960;
    /** One syllable every 300 ms: 200 ms of voice, then 100 ms of pause. */
    private static final int SYLLABLE_FRAMES = 15;
    private static final int VOICED_FRAMES = 10;
    /** RMS of the 180 Hz voice with its two harmonics below, at unit amplitude. */
    private static final double VOICE_MIX_RMS = Math.sqrt((0.8 * 0.8 + 0.45 * 0.45 + 0.3 * 0.3) / 2.0);

    private Signals() {
    }

    /** A mono frame of a 220 Hz tone whose peak sits at {@code peakDb}, continuing from {@code frameIndex}. */
    public static short[] tone(double peakDb, int frameIndex) {
        return tone(peakDb, frameIndex, FRAME, RATE, 220.0);
    }

    public static short[] tone(double peakDb, int frameIndex, int length, int rate, double hertz) {
        double amplitude = Decibels.toGain(peakDb) * 32767.0;
        short[] frame = new short[length];
        for (int i = 0; i < length; i++) {
            long sample = (long) frameIndex * length + i;
            frame[i] = (short) Math.round(amplitude * Math.sin(2 * Math.PI * hertz * sample / rate));
        }
        return frame;
    }

    /**
     * Something that behaves like talking: syllables of a voiced sound whose
     * RMS sits at {@code speechDb}, pauses between them, and steady background
     * hiss at {@code noiseDb} under all of it. Clips at full scale, like a
     * real microphone.
     */
    public static short[] speech(double speechDb, double noiseDb, int frameIndex, Random random) {
        double voice = isVoiced(frameIndex) ? Decibels.toGain(speechDb) / VOICE_MIX_RMS * 32767.0 : 0.0;
        double hiss = Decibels.toGain(noiseDb) * 32767.0;
        short[] frame = new short[FRAME];
        for (int i = 0; i < FRAME; i++) {
            double t = ((long) frameIndex * FRAME + i) / (double) RATE;
            double voiced = 0.8 * Math.sin(2 * Math.PI * 180 * t) + 0.45 * Math.sin(2 * Math.PI * 360 * t)
                    + 0.3 * Math.sin(2 * Math.PI * 720 * t);
            double value = voice * voiced + hiss * random.nextGaussian();
            frame[i] = (short) Math.clamp(Math.round(value), Short.MIN_VALUE, Short.MAX_VALUE);
        }
        return frame;
    }

    public static boolean isVoiced(int frameIndex) {
        return frameIndex % SYLLABLE_FRAMES < VOICED_FRAMES;
    }

    public static double peakDb(short[] samples) {
        int peak = 0;
        for (short sample : samples) {
            peak = Math.max(peak, Math.abs((int) sample));
        }
        return Decibels.fromAmplitude(peak / 32768.0);
    }

    public static double rmsDb(short[] samples) {
        double sum = 0;
        for (short sample : samples) {
            sum += (double) sample * sample;
        }
        return Decibels.fromAmplitude(Math.sqrt(sum / Math.max(1, samples.length)) / 32768.0);
    }
}
