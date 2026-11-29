package org.sawiq.voicenormalizer.guard;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.sawiq.voicenormalizer.dsp.GuardSettings;
import org.sawiq.voicenormalizer.dsp.Signals;

class VoiceGuardTest {
    private static final GuardSettings BALANCED = new GuardSettings(true, -20.0, 10.0, -18.0, -6.0);
    private static final UUID STEVE = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID RADIO = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private final AtomicLong now = new AtomicLong(1_000L);

    private VoiceGuard guard(boolean isEnabled, boolean isGuardingOthers, Map<UUID, Double> volumes) {
        return new VoiceGuard(this.now::get, new VoiceGuard.Tuning(isEnabled, BALANCED, isGuardingOthers, volumes));
    }

    /** One 20 ms frame, with the clock moving on the way it does in game. */
    private void feed(VoiceGuard guard, UUID id, VoiceGuard.Source kind, short[] frame) {
        guard.process(id, kind, frame, 1, Signals.RATE);
        this.now.addAndGet(20L);
    }

    @Test
    void turnedOffLeavesEverySampleAlone() {
        VoiceGuard guard = guard(false, true, Map.of());
        short[] scream = Signals.tone(0.0, 0);
        short[] original = scream.clone();

        feed(guard, STEVE, VoiceGuard.Source.PLAYER, scream);

        assertArrayEquals(original, scream);
        assertNull(guard.report(STEVE));
    }

    @Test
    void otherSoundsAreLeftAloneWhenThatIsOff() {
        VoiceGuard guard = guard(true, false, Map.of());
        short[] music = Signals.tone(0.0, 0);
        short[] original = music.clone();

        feed(guard, RADIO, VoiceGuard.Source.OTHER, music);

        assertArrayEquals(original, music);
    }

    @Test
    void otherSoundsAreLimitedWhenThatIsOn() {
        VoiceGuard guard = guard(true, true, Map.of());
        short[] music = Signals.tone(0.0, 0);

        feed(guard, RADIO, VoiceGuard.Source.OTHER, music);

        assertTrue(Signals.peakDb(music) <= -5.9);
    }

    @Test
    void longScreamCountsOnceAndReportsTheCut() {
        VoiceGuard guard = guard(true, true, Map.of());
        List<UUID> caught = new ArrayList<>();
        guard.setScreamListener((id, kind, change) -> caught.add(id));

        for (int i = 0; i < 20; i++) {
            feed(guard, STEVE, VoiceGuard.Source.PLAYER, Signals.tone(-25.0, i));
        }
        for (int i = 20; i < 120; i++) {
            feed(guard, STEVE, VoiceGuard.Source.PLAYER, Signals.tone(0.0, i));
        }

        assertEquals(List.of(STEVE), caught);
        SpeakerReport report = guard.report(STEVE);
        assertNotNull(report);
        assertEquals(1, report.screams());
        assertTrue(report.changeDb() < -9.0);
    }

    @Test
    void twoScreamsApartCountTwice() {
        VoiceGuard guard = guard(true, true, Map.of());
        for (int i = 0; i < 20; i++) {
            feed(guard, STEVE, VoiceGuard.Source.PLAYER, Signals.tone(0.0, i));
        }
        this.now.addAndGet(5_000L);
        for (int i = 0; i < 20; i++) {
            feed(guard, STEVE, VoiceGuard.Source.PLAYER, Signals.tone(-25.0, i));
        }
        this.now.addAndGet(5_000L);
        for (int i = 0; i < 20; i++) {
            feed(guard, STEVE, VoiceGuard.Source.PLAYER, Signals.tone(0.0, i));
        }

        assertEquals(2, guard.report(STEVE).screams());
    }

    @Test
    void ownVolumePerPlayerIsApplied() {
        VoiceGuard guard = new VoiceGuard(this.now::get,
                new VoiceGuard.Tuning(true, new GuardSettings(false, -20.0, 0.0, 0.0, 0.0), true, Map.of(STEVE, -12.0)));
        short[] frame = Signals.tone(-10.0, 0);

        feed(guard, STEVE, VoiceGuard.Source.PLAYER, frame);

        assertEquals(-22.0, Signals.peakDb(frame), 0.6);
    }

    @Test
    void quietSourcesAreForgotten() {
        VoiceGuard guard = guard(true, true, Map.of());
        feed(guard, STEVE, VoiceGuard.Source.PLAYER, Signals.tone(-20.0, 0));

        this.now.addAndGet(121_000L);
        guard.prune();

        assertNull(guard.report(STEVE));
        assertTrue(guard.reports().isEmpty());
    }

    @Test
    void sourcesAreCappedAfterAPrune() {
        VoiceGuard guard = guard(true, true, Map.of());
        for (int i = 0; i < 300; i++) {
            feed(guard, new UUID(1L, i), VoiceGuard.Source.PLAYER, Signals.tone(-20.0, 0));
        }

        guard.prune();

        assertEquals(256, guard.reports().size());
        assertNotNull(guard.report(new UUID(1L, 299)), "the newest voices are the ones kept");
    }
}
