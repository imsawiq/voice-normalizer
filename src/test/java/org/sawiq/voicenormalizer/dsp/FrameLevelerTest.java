package org.sawiq.voicenormalizer.dsp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class FrameLevelerTest {
    private static final GuardSettings BALANCED = new GuardSettings(true, -20.0, 18.0, -18.0, -6.0);
    private static final GuardSettings CEILING_ONLY = new GuardSettings(false, -20.0, 18.0, -18.0, -6.0);
    private static final double QUIET_ROOM_DB = -70.0;

    /** Feeds {@code frames} frames of talking and returns the RMS of the voiced frames in the last second. */
    private static double talk(FrameLeveler leveler, double speechDb, double noiseDb, int from, int frames, Random random) {
        double energy = 0;
        int counted = 0;
        for (int i = from; i < from + frames; i++) {
            short[] frame = Signals.speech(speechDb, noiseDb, i, random);
            leveler.process(frame, 1, Signals.RATE, BALANCED, 0.0);
            if (i >= from + frames - 50 && Signals.isVoiced(i)) {
                energy += Math.pow(10, Signals.rmsDb(frame) / 10);
                counted++;
            }
        }
        return 10 * Math.log10(energy / counted);
    }

    @Test
    void quietAndLoudSpeakersEndUpCloseToTheTarget() {
        Random random = new Random(1);
        double quiet = talk(new FrameLeveler(), -36.0, QUIET_ROOM_DB, 0, 250, random);
        double normal = talk(new FrameLeveler(), -20.0, QUIET_ROOM_DB, 0, 250, random);
        double loud = talk(new FrameLeveler(), -8.0, QUIET_ROOM_DB, 0, 250, random);

        assertEquals(-20.0, quiet, 2.5, "a -36 dB speaker is lifted to the target");
        assertEquals(-20.0, normal, 1.5, "a speaker at the target is left there");
        assertEquals(-20.0, loud, 2.5, "a -8 dB speaker is lowered to the target");
    }

    @Test
    void boostStopsAtTheMaximum() {
        double whisper = talk(new FrameLeveler(), -50.0, -90.0, 0, 400, new Random(2));

        assertEquals(-50.0 + 18.0, whisper, 1.5, "a -50 dB voice gets the full 18 dB and no more");
    }

    @Test
    void hissBetweenWordsIsNotPumpedUp() {
        Random random = new Random(3);
        FrameLeveler leveler = new FrameLeveler();
        talk(leveler, -38.0, -62.0, 0, 250, random);

        // Half a second into a long pause, after the boost has had time to leave.
        double hissIn = 0;
        double hissOut = 0;
        for (int i = 0; i < 50; i++) {
            short[] pause = Signals.speech(-200.0, -62.0, 1, random);
            double in = Math.pow(10, Signals.rmsDb(pause) / 10);
            leveler.process(pause, 1, Signals.RATE, BALANCED, 0.0);
            if (i >= 25) {
                hissIn += in;
                hissOut += Math.pow(10, Signals.rmsDb(pause) / 10);
            }
        }
        double before = 10 * Math.log10(hissIn / 25);
        double after = 10 * Math.log10(hissOut / 25);
        assertTrue(after - before < 3.0, "a long pause came out " + (after - before) + " dB louder although the voice got about 18");
    }

    @Test
    void screamNeverLeavesAboveTheCeilingEvenOnItsFirstFrame() {
        FrameLeveler leveler = new FrameLeveler();
        talk(leveler, -30.0, QUIET_ROOM_DB, 0, 50, new Random(4));

        short[] scream = Signals.tone(0.0, 50);
        leveler.process(scream, 1, Signals.RATE, BALANCED, 0.0);

        assertTrue(Signals.peakDb(scream) <= -6.0 + 0.1, "first scream frame peaked at " + Signals.peakDb(scream));
    }

    @Test
    void screamIsTurnedDownToNearTalkingLevelInItsVeryFirstFrame() {
        FrameLeveler leveler = new FrameLeveler();
        talk(leveler, -20.0, QUIET_ROOM_DB, 0, 100, new Random(5));

        short[] scream = Signals.speech(0.0, QUIET_ROOM_DB, 150, new Random(6));
        leveler.process(scream, 1, Signals.RATE, BALANCED, 0.0);

        assertTrue(Signals.rmsDb(scream) <= -20.0 + 6.0 + 1.0, "first scream frame came out at " + Signals.rmsDb(scream) + " dB");
    }

    @Test
    void longScreamSettlesAtTalkingLevelNotBelowIt() {
        double scream = talk(new FrameLeveler(), 0.0, QUIET_ROOM_DB, 0, 150, new Random(7));

        assertEquals(-20.0, scream, 3.0, "a scream is brought to talking level, not buried");
    }

    @Test
    void rumbleDoesNotMakeAVoiceCountAsLoud() {
        FrameLeveler leveler = new FrameLeveler();
        short[] frame = null;
        for (int i = 0; i < 150; i++) {
            frame = Signals.tone(-10.0, i, Signals.FRAME, Signals.RATE, 40.0);
            leveler.process(frame, 1, Signals.RATE, BALANCED, 0.0);
        }

        assertTrue(Signals.peakDb(frame) > -14.0, "a 40 Hz hum is not mistaken for a loud voice: " + Signals.peakDb(frame));
    }

    @Test
    void limiterEasesIntoAPeakInsteadOfChoppingIt() {
        short[] frame = new short[Signals.FRAME];
        short[] tone = Signals.tone(0.0, 0);
        System.arraycopy(tone, 480, frame, 480, 480);

        new FrameLeveler().process(frame, 1, Signals.RATE, CEILING_ONLY, 0.0);

        assertTrue(Signals.peakDb(frame) <= -6.0 + 0.1);
        double ratioAtOnset = Math.abs(frame[485] / (double) tone[485]);
        assertTrue(ratioAtOnset < 0.6, "the limiter was already down when the tone started: " + ratioAtOnset);
    }

    @Test
    void normalSpeechUnderTheCeilingPassesUntouchedWithoutLeveling() {
        FrameLeveler leveler = new FrameLeveler();
        short[] frame = Signals.tone(-20.0, 0);
        short[] original = frame.clone();

        leveler.process(frame, 1, Signals.RATE, CEILING_ONLY, 0.0);

        assertArrayEquals(original, frame);
    }

    @Test
    void ownVolumeIsAppliedButStillLimited() {
        short[] turnedUp = Signals.tone(-20.0, 0);
        new FrameLeveler().process(turnedUp, 1, Signals.RATE, CEILING_ONLY, 6.0);
        assertEquals(-14.0, Signals.peakDb(turnedUp), 0.5);

        short[] tooFar = Signals.tone(-10.0, 0);
        new FrameLeveler().process(tooFar, 1, Signals.RATE, CEILING_ONLY, 12.0);
        assertTrue(Signals.peakDb(tooFar) <= -6.0 + 0.1);
    }

    @Test
    void stereoChannelsGetTheSameGain() {
        FrameLeveler leveler = new FrameLeveler();
        short[] mono = Signals.tone(0.0, 0);
        short[] stereo = new short[mono.length * 2];
        for (int i = 0; i < mono.length; i++) {
            stereo[2 * i] = mono[i];
            stereo[2 * i + 1] = (short) (mono[i] / 2);
        }

        leveler.process(stereo, 2, Signals.RATE, BALANCED, 0.0);

        for (int i = 100; i < mono.length; i += 97) {
            assertEquals(stereo[2 * i] / 2.0, stereo[2 * i + 1], 1.5, "frame " + i);
        }
    }

    @Test
    void timingDoesNotDependOnTheSampleRate() {
        FrameLeveler fast = new FrameLeveler();
        FrameLeveler slow = new FrameLeveler();
        short[] at48 = null;
        short[] at24 = null;
        for (int i = 0; i < 40; i++) {
            at48 = Signals.tone(-3.0, i, 960, 48_000, 220.0);
            at24 = Signals.tone(-3.0, i, 480, 24_000, 220.0);
            fast.process(at48, 1, 48_000, BALANCED, 0.0);
            slow.process(at24, 1, 24_000, BALANCED, 0.0);
        }

        assertEquals(Signals.peakDb(at48), Signals.peakDb(at24), 1.0);
    }

    @Test
    void emptyFrameIsHarmless() {
        FrameLeveler.FrameResult result = new FrameLeveler().process(new short[0], 1, Signals.RATE, BALANCED, 0.0);
        assertEquals(0.0, result.changeDb());
    }
}
