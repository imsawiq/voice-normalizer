package org.sawiq.voicenormalizer.guard;

import java.util.UUID;

/**
 * How one voice is coming through right now, for the settings screen.
 *
 * @param inputDb  how loud it arrives, a meter that falls back slowly between words
 * @param outputDb how loud it is played after Voice Normalizer
 * @param changeDb how much Voice Normalizer changed it in the last frame; negative is quieter
 * @param screams  how many times a scream from this source was caught this session
 */
public record SpeakerReport(UUID sourceId, VoiceGuard.Source kind, long lastHeardAt,
                            double inputDb, double outputDb, double changeDb, int screams) {
}
