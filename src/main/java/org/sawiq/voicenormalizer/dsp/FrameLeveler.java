package org.sawiq.voicenormalizer.dsp;

/**
 * Shapes one speaker's voice, frame by frame, in place. Three stages, each
 * catching what the one before it is too slow for:
 *
 * <ol>
 *   <li><b>Leveling.</b> A slow gain brings the speaker's speech toward the
 *   target: a quiet microphone is lifted, a loud one lowered. Loudness is the
 *   energy of their speech with rumble below about 120 Hz ignored, averaged
 *   over the last second or so of talking. A frame only counts as speech when
 *   it stands clearly above this speaker's own background noise, which the
 *   leveler keeps track of, so a fan or a hissing preamp is never mistaken for
 *   a voice. Between words the boost is taken back, so pauses stay as quiet
 *   as they came in.</li>
 *   <li><b>Loudness ceiling.</b> When a frame is still well over the target
 *   after leveling, as at the start of a scream, it is turned down within that
 *   same frame, and let back up over a few hundred milliseconds.</li>
 *   <li><b>Peak ceiling.</b> A limiter that sees the whole frame before it
 *   plays, so it eases into each peak instead of chopping it: no sample leaves
 *   louder than the ceiling.</li>
 * </ol>
 *
 * <p>The player's own volume for this speaker is applied before both
 * ceilings, so a voice turned up by hand is still limited.</p>
 *
 * <p>One instance per speaker. Not thread-safe; the caller serialises frames
 * of one speaker.</p>
 */
public final class FrameLeveler {
    private static final double FULL_SCALE = 32768.0;
    /** Nothing quieter than this is ever speech, however silent the background. */
    private static final double ABSOLUTE_GATE_DB = -55.0;
    /** Speech has to stand this far above the speaker's background noise. */
    private static final double GATE_ABOVE_NOISE_DB = 10.0;
    private static final double NOISE_FALL_SECONDS = 0.3;
    private static final double NOISE_RISE_SECONDS = 6.0;
    /** How much talking the speech loudness is averaged over. */
    private static final double LOUDNESS_SECONDS = 0.7;
    private static final double GAIN_CUT_SECONDS = 0.25;
    private static final double GAIN_BOOST_SECONDS = 1.2;
    /** How fast the boost comes back when speech starts, and leaves when it stops. */
    private static final double BOOST_RETURN_SECONDS = 0.02;
    private static final double BOOST_HOLD_SECONDS = 0.12;
    /** A frame this far over the target after leveling is turned down at once. */
    private static final double LOUDNESS_CEILING_ABOVE_TARGET_DB = 6.0;
    private static final double LOUDNESS_RELEASE_SECONDS = 0.3;
    private static final double LIMITER_ATTACK_SECONDS = 0.0015;
    private static final double LIMITER_RELEASE_SECONDS = 0.12;
    /** Rumble and breath pops below this do not count toward loudness. */
    private static final double MEASURE_HIGH_PASS_HZ = 120.0;

    /** What one frame looked like on the way in and on the way out. */
    public record FrameResult(double inputPeakDb, double outputPeakDb, double changeDb) {
    }

    private final HighPass measureFilter = new HighPass();
    private double noiseFloorDb = Double.NaN;
    private double speechEnergy = Double.NaN;
    private double levelingGainDb;
    private double boostShare;
    private double loudnessGainDb;
    private double lastAppliedGain = Double.NaN;
    private double limiterGain = 1.0;

    /**
     * @param samples    interleaved 16-bit PCM, changed in place
     * @param channels   1 for mono, 2 for interleaved stereo
     * @param sampleRate samples per second per channel
     * @param volumeDb   the player's own volume for this speaker
     */
    public FrameResult process(short[] samples, int channels, int sampleRate, GuardSettings settings, double volumeDb) {
        int channelCount = Math.max(1, channels);
        int frames = samples.length / channelCount;
        if (frames == 0 || sampleRate <= 0) {
            return new FrameResult(Decibels.SILENCE, Decibels.SILENCE, 0.0);
        }
        double seconds = frames / (double) sampleRate;
        double inputPeak = peak(samples);
        double measuredDb = this.measureFilter.levelDb(samples, channelCount, sampleRate);
        boolean isSpeech = updateNoiseAndSpeech(measuredDb, seconds);

        updateLeveling(settings, seconds, isSpeech);
        double levelingDb = settings.isLeveling() ? leveledGainDb() : 0.0;
        updateLoudnessCeiling(settings, rawLevelDb(samples) + levelingDb + volumeDb, seconds);

        double endGain = Decibels.toGain(levelingDb + volumeDb + this.loudnessGainDb);
        double startGain = Double.isNaN(this.lastAppliedGain) ? endGain : this.lastAppliedGain;
        this.lastAppliedGain = endGain;
        double lowestLimiterGain = applyGainAndCeiling(samples, channelCount, frames, sampleRate, startGain, endGain,
                Decibels.toGain(settings.ceilingDb()) * FULL_SCALE);

        return new FrameResult(Decibels.fromAmplitude(inputPeak / FULL_SCALE),
                Decibels.fromAmplitude(peak(samples) / FULL_SCALE),
                Decibels.fromAmplitude(endGain * lowestLimiterGain));
    }

    /** Follows the background noise and decides whether this frame is someone talking. */
    private boolean updateNoiseAndSpeech(double measuredDb, double seconds) {
        if (Double.isNaN(this.noiseFloorDb)) {
            // Voice mods only send while someone talks, so the first frame is
            // speech more often than not; start the floor well below it.
            this.noiseFloorDb = Math.max(Decibels.SILENCE, measuredDb - 30.0);
        } else {
            double timeConstant = measuredDb < this.noiseFloorDb ? NOISE_FALL_SECONDS : NOISE_RISE_SECONDS;
            this.noiseFloorDb = approach(this.noiseFloorDb, measuredDb, seconds, timeConstant);
        }
        double gate = Math.max(ABSOLUTE_GATE_DB, this.noiseFloorDb + GATE_ABOVE_NOISE_DB);
        boolean isSpeech = measuredDb > gate;
        if (isSpeech) {
            double energy = Decibels.toGain(measuredDb) * Decibels.toGain(measuredDb);
            this.speechEnergy = Double.isNaN(this.speechEnergy)
                    ? energy
                    : approach(this.speechEnergy, energy, seconds, LOUDNESS_SECONDS);
        }
        return isSpeech;
    }

    private void updateLeveling(GuardSettings settings, double seconds, boolean isSpeech) {
        double wanted = 0.0;
        if (settings.isLeveling() && !Double.isNaN(this.speechEnergy)) {
            double speechDb = 10.0 * Math.log10(Math.max(this.speechEnergy, 1e-12));
            wanted = Math.clamp(settings.targetDb() - speechDb, settings.maxCutDb(), settings.maxBoostDb());
        }
        double timeConstant = wanted < this.levelingGainDb ? GAIN_CUT_SECONDS : GAIN_BOOST_SECONDS;
        this.levelingGainDb = approach(this.levelingGainDb, wanted, seconds, timeConstant);
        this.boostShare = approach(this.boostShare, isSpeech ? 1.0 : 0.0, seconds,
                isSpeech ? BOOST_RETURN_SECONDS : BOOST_HOLD_SECONDS);
    }

    /** The leveling gain, with any boost faded out while nobody is talking. */
    private double leveledGainDb() {
        return this.levelingGainDb > 0.0 ? this.levelingGainDb * this.boostShare : this.levelingGainDb;
    }

    /** Turns this very frame down when it would still come out well over the target. */
    private void updateLoudnessCeiling(GuardSettings settings, double projectedDb, double seconds) {
        double needed = 0.0;
        if (settings.isLeveling()) {
            double ceiling = settings.targetDb() + LOUDNESS_CEILING_ABOVE_TARGET_DB;
            needed = Math.min(0.0, ceiling - projectedDb);
        }
        this.loudnessGainDb = needed < this.loudnessGainDb
                ? needed
                : approach(this.loudnessGainDb, needed, seconds, LOUDNESS_RELEASE_SECONDS);
    }

    /**
     * Moves from the last frame's gain to this one's: quickly when turning
     * down, across the whole frame when turning up, so neither clicks. Then
     * limits every sample to the ceiling, looking ahead within the frame so
     * the limiter is already down when a peak arrives. All channels of a
     * sample share one gain, so a stereo voice does not wander between ears.
     *
     * @return the deepest the limiter went in this frame, 0..1
     */
    private double applyGainAndCeiling(short[] samples, int channels, int frames, int sampleRate,
                                       double startGain, double endGain, double ceiling) {
        int attackSamples = Math.max(1, (int) Math.round(sampleRate * LIMITER_ATTACK_SECONDS));
        int rampSamples = endGain < startGain ? Math.min(frames, attackSamples * 2) : frames;
        double[] gains = new double[frames];
        double[] limits = new double[frames];
        for (int frame = 0; frame < frames; frame++) {
            double progress = Math.min(1.0, (frame + 1) / (double) rampSamples);
            gains[frame] = startGain + (endGain - startGain) * progress;
            double loudest = 0.0;
            for (int channel = 0; channel < channels; channel++) {
                loudest = Math.max(loudest, Math.abs(samples[frame * channels + channel] * gains[frame]));
            }
            limits[frame] = loudest > ceiling ? ceiling / loudest : 1.0;
        }
        // Looking back from each peak, ease down to it over the attack time.
        double step = 1.0 / attackSamples;
        for (int frame = frames - 2; frame >= 0; frame--) {
            limits[frame] = Math.min(limits[frame], limits[frame + 1] + step);
        }

        double release = 1.0 - Math.exp(-1.0 / (sampleRate * LIMITER_RELEASE_SECONDS));
        double lowest = 1.0;
        for (int frame = 0; frame < frames; frame++) {
            double needed = limits[frame];
            this.limiterGain = needed < this.limiterGain ? needed : this.limiterGain + (needed - this.limiterGain) * release;
            lowest = Math.min(lowest, this.limiterGain);
            double total = gains[frame] * this.limiterGain;
            for (int channel = 0; channel < channels; channel++) {
                int index = frame * channels + channel;
                samples[index] = clampToShort(samples[index] * total);
            }
        }
        return lowest;
    }

    private static double approach(double current, double target, double elapsedSeconds, double timeConstantSeconds) {
        return current + (target - current) * (1.0 - Math.exp(-elapsedSeconds / timeConstantSeconds));
    }

    private static short clampToShort(double value) {
        return (short) Math.clamp(Math.round(value), Short.MIN_VALUE, Short.MAX_VALUE);
    }

    private static double peak(short[] samples) {
        int peak = 0;
        for (short sample : samples) {
            peak = Math.max(peak, Math.abs((int) sample));
        }
        return peak;
    }

    /** Plain RMS of the frame, what the loudness ceiling compares against. */
    private static double rawLevelDb(short[] samples) {
        double sum = 0.0;
        for (short sample : samples) {
            sum += (double) sample * sample;
        }
        return Decibels.fromAmplitude(Math.sqrt(sum / samples.length) / FULL_SCALE);
    }

    /**
     * A second-order high-pass on the mono mix, used only to measure: rumble,
     * handling noise and breath pops make a voice read louder than it sounds.
     * Keeps its state between frames so the measurement has no seams.
     */
    private static final class HighPass {
        private double b0;
        private double b1;
        private double b2;
        private double a1;
        private double a2;
        private int designedRate;
        private double x1;
        private double x2;
        private double y1;
        private double y2;

        double levelDb(short[] samples, int channels, int sampleRate) {
            if (sampleRate != this.designedRate) {
                design(sampleRate);
            }
            int frames = samples.length / channels;
            double sum = 0.0;
            for (int frame = 0; frame < frames; frame++) {
                double mono = 0.0;
                for (int channel = 0; channel < channels; channel++) {
                    mono += samples[frame * channels + channel];
                }
                double x = mono / channels / FULL_SCALE;
                double y = this.b0 * x + this.b1 * this.x1 + this.b2 * this.x2 - this.a1 * this.y1 - this.a2 * this.y2;
                this.x2 = this.x1;
                this.x1 = x;
                this.y2 = this.y1;
                this.y1 = y;
                sum += y * y;
            }
            return Decibels.fromAmplitude(Math.sqrt(sum / frames));
        }

        /** Butterworth high-pass, from the audio EQ cookbook. */
        private void design(int sampleRate) {
            double omega = 2.0 * Math.PI * Math.min(MEASURE_HIGH_PASS_HZ, sampleRate * 0.45) / sampleRate;
            double alpha = Math.sin(omega) / Math.sqrt(2.0);
            double cos = Math.cos(omega);
            double a0 = 1.0 + alpha;
            this.b0 = (1.0 + cos) / 2.0 / a0;
            this.b1 = -(1.0 + cos) / a0;
            this.b2 = (1.0 + cos) / 2.0 / a0;
            this.a1 = -2.0 * cos / a0;
            this.a2 = (1.0 - alpha) / a0;
            this.designedRate = sampleRate;
            this.x1 = this.x2 = this.y1 = this.y2 = 0.0;
        }
    }
}
