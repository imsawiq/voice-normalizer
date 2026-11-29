package org.sawiq.voicenormalizer.voice.plasmo;

import java.util.UUID;
import org.sawiq.voicenormalizer.VoiceNormalizer;
import org.sawiq.voicenormalizer.guard.VoiceGuard;
import org.sawiq.voicenormalizer.voice.VoiceMods;
import su.plo.voice.api.addon.AddonInitializer;
import su.plo.voice.api.addon.AddonLoaderScope;
import su.plo.voice.api.addon.InjectPlasmoVoice;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.client.PlasmoVoiceClient;
import su.plo.voice.api.client.event.audio.source.AudioSourceWriteEvent;
import su.plo.voice.api.event.EventPriority;
import su.plo.voice.proto.data.audio.source.DirectSourceInfo;
import su.plo.voice.proto.data.audio.source.PlayerSourceInfo;
import su.plo.voice.proto.data.audio.source.SourceInfo;

/**
 * A client addon for Plasmo Voice. Every decoded frame Plasmo Voice is about
 * to play passes through {@link AudioSourceWriteEvent}, and Plasmo Voice
 * plays the very array it fired the event with, so the frame is shaped in
 * place.
 *
 * <p>Player sources (proximity) and direct sources with a sender (groups and
 * other addons' calls) are a player talking, keyed by that player so their
 * volume follows them between the two. Static and entity sources are other
 * addons' audio, such as music, keyed by the source.</p>
 */
@Addon(
        id = "voice-normalizer",
        name = "Voice Normalizer",
        scope = AddonLoaderScope.CLIENT,
        version = "1.0.0",
        authors = {"sawiq_"}
)
public final class PlasmoVoiceAddon implements AddonInitializer {
    private static final int DEFAULT_SAMPLE_RATE = 48_000;

    @InjectPlasmoVoice
    private PlasmoVoiceClient voiceClient;

    /** Hands the addon to Plasmo Voice, which initialises it once its client is up. */
    public static void register() {
        PlasmoVoiceClient.getAddonsLoader().load(new PlasmoVoiceAddon());
    }

    @Override
    public void onAddonInitialize() {
        // Plasmo Voice runs lower priorities first, so HIGHEST is last: no
        // other addon, such as a volume booster, can push a voice back over
        // the ceiling after Voice Normalizer set it.
        this.voiceClient.getEventBus().register(this, AudioSourceWriteEvent.class, EventPriority.HIGHEST, this::onSourceWrite);
        VoiceMods.markPlasmoVoiceHooked();
        try {
            new PlasmoSettings().register(this.voiceClient.getAddonConfig(this));
        } catch (RuntimeException exception) {
            // Voice Normalizer works without the settings section; only the menu entry is lost.
            VoiceNormalizer.LOGGER.error("Could not add Voice Normalizer to Plasmo Voice's settings", exception);
        }
        VoiceNormalizer.LOGGER.info("Normalizing Plasmo Voice");
    }

    private void onSourceWrite(AudioSourceWriteEvent event) {
        try {
            SourceInfo info = event.getSource().getSourceInfo();
            short[] samples = event.getSamples();
            if (info == null || samples == null || samples.length == 0) {
                return;
            }
            UUID sourceId = info.getId();
            VoiceGuard.Source kind = VoiceGuard.Source.OTHER;
            if (info instanceof PlayerSourceInfo player && player.getPlayerInfo() != null) {
                sourceId = player.getPlayerInfo().getPlayerId();
                kind = VoiceGuard.Source.PLAYER;
            } else if (info instanceof DirectSourceInfo direct && direct.getSender() != null) {
                sourceId = direct.getSender().getId();
                kind = VoiceGuard.Source.PLAYER;
            }
            VoiceMods.guard(sourceId, kind, samples, info.isStereo() ? 2 : 1, sampleRate());
        } catch (RuntimeException exception) {
            // Thrown here, this would break Plasmo Voice's playback of the source.
            VoiceNormalizer.LOGGER.error("Could not guard a Plasmo Voice frame", exception);
        }
    }

    /** The server sets Plasmo Voice's sample rate; 48 kHz until it has said. */
    private int sampleRate() {
        return this.voiceClient.getServerInfo()
                .map(info -> info.getVoiceInfo().getCaptureInfo().getSampleRate())
                .orElse(DEFAULT_SAMPLE_RATE);
    }
}
