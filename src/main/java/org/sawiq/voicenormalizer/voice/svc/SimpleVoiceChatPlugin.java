package org.sawiq.voicenormalizer.voice.svc;

//? if neoforge
/*import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;*/
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import java.util.UUID;
import org.sawiq.voicenormalizer.VoiceNormalizer;
import org.sawiq.voicenormalizer.guard.VoiceGuard;
import org.sawiq.voicenormalizer.voice.VoiceMods;

/**
 * Simple Voice Chat hands every sound it is about to play to its plugins.
 * Proximity voices arrive as entity sounds carrying the speaker's UUID, group
 * calls as static sounds carrying the sender's, and locational sounds are
 * other mods' audio, such as music a server plugin plays.
 */
//? if neoforge
/*@ForgeVoicechatPlugin*/
public final class SimpleVoiceChatPlugin implements VoicechatPlugin {
    /**
     * Higher priorities run first, so this is after every other plugin: none
     * of them, such as a volume booster, can push a voice back over the
     * ceiling after Voice Normalizer set it.
     */
    private static final int PRIORITY = -1000;
    private static final int SIMPLE_VOICE_CHAT_RATE = 48_000;

    @Override
    public String getPluginId() {
        return VoiceNormalizer.NEOFORGE_MOD_ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(ClientReceiveSoundEvent.EntitySound.class, this::onEntitySound, PRIORITY);
        registration.registerEvent(ClientReceiveSoundEvent.StaticSound.class, this::onStaticSound, PRIORITY);
        registration.registerEvent(ClientReceiveSoundEvent.LocationalSound.class, this::onLocationalSound, PRIORITY);
        VoiceMods.markSimpleVoiceChatHooked();
        VoiceNormalizer.LOGGER.info("Normalizing Simple Voice Chat");
    }

    private void onEntitySound(ClientReceiveSoundEvent.EntitySound event) {
        guard(event, event.getEntityId() != null ? event.getEntityId() : event.getId(), VoiceGuard.Source.PLAYER);
    }

    private void onStaticSound(ClientReceiveSoundEvent.StaticSound event) {
        guard(event, event.getId(), VoiceGuard.Source.PLAYER);
    }

    private void onLocationalSound(ClientReceiveSoundEvent.LocationalSound event) {
        guard(event, event.getId(), VoiceGuard.Source.OTHER);
    }

    private static void guard(ClientReceiveSoundEvent event, UUID sourceId, VoiceGuard.Source kind) {
        short[] audio = event.getRawAudio();
        if (audio == null) {
            return;
        }
        VoiceMods.guard(sourceId, kind, audio, 1, SIMPLE_VOICE_CHAT_RATE);
        event.setRawAudio(audio);
    }
}
