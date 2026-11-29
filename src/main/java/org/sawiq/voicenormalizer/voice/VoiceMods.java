package org.sawiq.voicenormalizer.voice;

import java.util.UUID;
import org.sawiq.voicenormalizer.VoiceNormalizer;
import org.sawiq.voicenormalizer.guard.VoiceGuard;

/**
 * The meeting point between the voice mods and Voice Normalizer.
 *
 * <p>The voice mods create the integration classes themselves (Simple Voice
 * Chat through its plugin entrypoint, Plasmo Voice through its addon loader),
 * so those cannot be handed the guard in a constructor. They pass audio
 * here; until the client has started, it plays untouched.</p>
 */
public final class VoiceMods {
    private static volatile VoiceGuard guard;
    private static volatile boolean isSimpleVoiceChatHooked;
    private static volatile boolean isPlasmoVoiceHooked;

    private VoiceMods() {
    }

    public static void connect(VoiceGuard target) {
        guard = target;
    }

    /**
     * Shapes a frame in place, on the voice mod's audio thread. Never throws:
     * an exception there would cut the voice off.
     */
    public static void guard(UUID sourceId, VoiceGuard.Source kind, short[] samples, int channels, int sampleRate) {
        VoiceGuard target = guard;
        if (target == null) {
            return;
        }
        try {
            target.process(sourceId, kind, samples, channels, sampleRate);
        } catch (RuntimeException exception) {
            VoiceNormalizer.LOGGER.error("Could not guard a voice frame; it plays as it came", exception);
        }
    }

    public static void markSimpleVoiceChatHooked() {
        isSimpleVoiceChatHooked = true;
    }

    public static void markPlasmoVoiceHooked() {
        isPlasmoVoiceHooked = true;
    }

    public static boolean isSimpleVoiceChatHooked() {
        return isSimpleVoiceChatHooked;
    }

    public static boolean isPlasmoVoiceHooked() {
        return isPlasmoVoiceHooked;
    }
}
