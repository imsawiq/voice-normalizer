package org.sawiq.voicenormalizer.guard;

import java.util.UUID;
import org.sawiq.voicenormalizer.dsp.Decibels;
import org.sawiq.voicenormalizer.dsp.GuardSettings;
import org.sawiq.voicenormalizer.dsp.FrameLeveler;

/**
 * One voice's leveler and the meters the settings screen shows for it.
 * Frames of one source are processed one at a time; the meters are read
 * from the game thread while they change, which is fine for a display.
 */
final class SpeakerGuard {
    /** How fast the meters fall back after a loud frame, in dB per second. */
    private static final double METER_FALL_DB_PER_SECOND = 24.0;
    /** A frame counts as a scream when it came in this loud... */
    private static final double SCREAM_INPUT_DB = -6.0;
    /** ...and Voice Normalizer had to take at least this much off it. */
    private static final double SCREAM_CUT_DB = -9.0;
    /** One long scream is one scream, not fifty. */
    private static final long SCREAM_DEBOUNCE_MILLIS = 2_000L;

    private final UUID sourceId;
    private final VoiceGuard.Source kind;
    private final FrameLeveler leveler = new FrameLeveler();
    private volatile long lastHeardAt;
    private volatile double inputDb = Decibels.SILENCE;
    private volatile double outputDb = Decibels.SILENCE;
    private volatile double changeDb;
    private volatile int screams;
    private long lastScreamAt = Long.MIN_VALUE / 2;

    SpeakerGuard(UUID sourceId, VoiceGuard.Source kind) {
        this.sourceId = sourceId;
        this.kind = kind;
    }

    /** @return true when this frame was a scream Voice Normalizer caught */
    synchronized boolean process(short[] samples, int channels, int sampleRate, GuardSettings settings,
                                 double volumeDb, long now) {
        double elapsedSeconds = this.lastHeardAt == 0 ? 0.0 : Math.max(0.0, (now - this.lastHeardAt) / 1000.0);
        this.lastHeardAt = now;
        FrameLeveler.FrameResult result = this.leveler.process(samples, channels, sampleRate, settings, volumeDb);
        double fall = METER_FALL_DB_PER_SECOND * elapsedSeconds;
        this.inputDb = Math.max(result.inputPeakDb(), this.inputDb - fall);
        this.outputDb = Math.max(result.outputPeakDb(), this.outputDb - fall);
        this.changeDb = result.changeDb();

        boolean isScream = result.inputPeakDb() >= SCREAM_INPUT_DB && result.changeDb() <= SCREAM_CUT_DB;
        if (isScream && now - this.lastScreamAt >= SCREAM_DEBOUNCE_MILLIS) {
            this.lastScreamAt = now;
            this.screams++;
            return true;
        }
        if (isScream) {
            this.lastScreamAt = now;
        }
        return false;
    }

    long lastHeardAt() {
        return this.lastHeardAt;
    }

    SpeakerReport report() {
        return new SpeakerReport(this.sourceId, this.kind, this.lastHeardAt, this.inputDb, this.outputDb,
                this.changeDb, this.screams);
    }
}
