package org.sawiq.voicenormalizer.guard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import org.sawiq.voicenormalizer.dsp.GuardSettings;

/**
 * Every voice the voice mods are about to play passes through here, on their
 * audio threads, and leaves shaped by its own {@link SpeakerGuard}.
 *
 * <p>The settings arrive as one immutable {@link Tuning}, swapped whole by
 * the game thread, so an audio thread never sees half of a change.</p>
 */
public final class VoiceGuard {
    /** Where a sound comes from: a player talking, or another mod's audio such as plugin music. */
    public enum Source {
        PLAYER,
        OTHER
    }

    /** Told on an audio thread when a scream was caught. */
    @FunctionalInterface
    public interface ScreamListener {
        void onScream(UUID sourceId, Source kind, double changeDb);
    }

    /**
     * Everything the audio threads read, replaced as a whole.
     *
     * @param volumesDb the player's own volume per source; missing means 0 dB
     */
    public record Tuning(boolean isEnabled, GuardSettings settings, boolean isGuardingOtherSounds,
                         Map<UUID, Double> volumesDb) {
        public Tuning {
            volumesDb = Map.copyOf(volumesDb);
        }
    }

    /** A source unheard this long is forgotten; it starts fresh if it speaks again. */
    private static final long IDLE_MILLIS = 120_000L;
    /** The most sources kept between prunes; a busy server has fewer than this many speakers. */
    private static final int MAX_SOURCES = 256;

    private final Map<UUID, SpeakerGuard> guards = new ConcurrentHashMap<>();
    private final LongSupplier clock;
    private volatile Tuning tuning;
    private volatile ScreamListener screamListener = (id, kind, change) -> {
    };

    public VoiceGuard(LongSupplier clock, Tuning initial) {
        this.clock = clock;
        this.tuning = initial;
    }

    public void configure(Tuning next) {
        this.tuning = next;
    }

    public Tuning tuning() {
        return this.tuning;
    }

    public void setScreamListener(ScreamListener listener) {
        this.screamListener = listener;
    }

    /**
     * Shapes one frame in place. Called on a voice mod's audio thread; must
     * never throw into it, which the voice mod integrations make sure of.
     */
    public void process(UUID sourceId, Source kind, short[] samples, int channels, int sampleRate) {
        Tuning current = this.tuning;
        if (!current.isEnabled() || sourceId == null || samples == null || samples.length == 0) {
            return;
        }
        if (kind == Source.OTHER && !current.isGuardingOtherSounds()) {
            return;
        }
        SpeakerGuard guard = guardFor(sourceId, kind);
        if (guard == null) {
            return;
        }
        double volumeDb = current.volumesDb().getOrDefault(sourceId, 0.0);
        boolean isScream = guard.process(samples, channels, sampleRate, current.settings(), volumeDb, this.clock.getAsLong());
        if (isScream) {
            this.screamListener.onScream(sourceId, kind, guard.report().changeDb());
        }
    }

    /** Null when the map is somehow full before the next prune; that frame then plays untouched. */
    private SpeakerGuard guardFor(UUID sourceId, Source kind) {
        SpeakerGuard existing = this.guards.get(sourceId);
        if (existing != null || this.guards.size() >= MAX_SOURCES * 2) {
            return existing;
        }
        return this.guards.computeIfAbsent(sourceId, id -> new SpeakerGuard(id, kind));
    }

    /** Forgets quiet sources and keeps the newest when there are too many. Game thread, now and then. */
    public void prune() {
        long now = this.clock.getAsLong();
        this.guards.values().removeIf(guard -> now - guard.lastHeardAt() > IDLE_MILLIS);
        int excess = this.guards.size() - MAX_SOURCES;
        if (excess > 0) {
            this.guards.entrySet().stream()
                    .sorted(Comparator.comparingLong(entry -> entry.getValue().lastHeardAt()))
                    .limit(excess)
                    .map(Map.Entry::getKey)
                    .toList()
                    .forEach(this.guards::remove);
        }
    }

    /** The sources heard recently, most recent first. */
    public List<SpeakerReport> reports() {
        List<SpeakerReport> reports = new ArrayList<>();
        this.guards.values().forEach(guard -> reports.add(guard.report()));
        reports.sort(Comparator.comparingLong(SpeakerReport::lastHeardAt).reversed());
        return reports;
    }

    /** This source's meters, or null when it has not been heard lately. */
    public SpeakerReport report(UUID sourceId) {
        SpeakerGuard guard = this.guards.get(sourceId);
        return guard == null ? null : guard.report();
    }

    /** Drops every voice's state, for leaving a server. */
    public void clear() {
        this.guards.clear();
    }
}
