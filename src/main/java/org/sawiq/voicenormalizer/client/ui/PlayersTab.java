package org.sawiq.voicenormalizer.client.ui;

import java.util.List;
import net.minecraft.network.chat.Component;
import org.sawiq.voicenormalizer.client.VoiceNormalizerClient;
import org.sawiq.voicenormalizer.client.OtherPlayer;
import org.sawiq.voicenormalizer.config.GuardConfig;
import org.sawiq.voicenormalizer.guard.SpeakerReport;
import org.sawiq.voicenormalizer.guard.VoiceGuard;

/**
 * Everyone on the server with their own volume, and live meters showing how
 * loud each one comes in and what Voice Normalizer makes of it.
 */
final class PlayersTab implements SettingsTab {
    private static final int METER_HEIGHT = 12;

    @Override
    public void build(SettingsList list, Context context) {
        GuardConfig config = context.config();
        VoiceNormalizerClient client = VoiceNormalizerClient.INSTANCE;
        List<OtherPlayer> players = client.otherPlayers();

        list.category(Component.translatable("voice-normalizer.category.players"));
        if (players.isEmpty()) {
            list.text(Component.translatable("voice-normalizer.players.empty"), UiPaint.GREY);
        }
        for (OtherPlayer player : players) {
            list.option(Component.literal(player.name()), Component.translatable("voice-normalizer.players.volume.desc"),
                    Widgets.slider(GuardConfig.VOLUME_MIN_DB, GuardConfig.VOLUME_MAX_DB, 1, config.volumeOf(player.id()),
                            value -> Component.translatable("voice-normalizer.players.volume", Meters.change(value)),
                            value -> {
                                config.setVolume(player.id(), value);
                                context.preview().run();
                            }));
            list.custom(METER_HEIGHT, (paint, x, y, width) ->
                    Meters.paint(paint, x, y, width, client.guard().report(player.id())));
        }
        if (!players.isEmpty()) {
            list.text(Component.translatable("voice-normalizer.players.hint"), UiPaint.DIM);
        }

        list.category(Component.translatable("voice-normalizer.category.other_sounds"));
        list.text(() -> otherSoundsSummary(client), () -> UiPaint.GREY, 1);

        list.gap(6);
        list.row(Widgets.button(Component.translatable("voice-normalizer.players.reset"), pressed -> {
            config.playerVolumes.clear();
            context.preview().run();
            context.rebuild().run();
        }));
    }

    /** Plugin music and other non-player audio heard lately, in one line. */
    private static Component otherSoundsSummary(VoiceNormalizerClient client) {
        if (!client.config().guardOtherSounds) {
            return Component.translatable("voice-normalizer.other_sounds.off");
        }
        int count = 0;
        double deepest = 0.0;
        long now = System.currentTimeMillis();
        for (SpeakerReport report : client.guard().reports()) {
            if (report.kind() == VoiceGuard.Source.OTHER && now - report.lastHeardAt() < 10_000L) {
                count++;
                deepest = Math.min(deepest, report.changeDb());
            }
        }
        if (count == 0) {
            return Component.translatable("voice-normalizer.other_sounds.none");
        }
        return Component.translatable("voice-normalizer.other_sounds.heard", count, Meters.change(deepest));
    }
}
