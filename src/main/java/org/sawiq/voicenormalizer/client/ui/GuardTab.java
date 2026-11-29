package org.sawiq.voicenormalizer.client.ui;

import java.util.List;
import net.minecraft.network.chat.Component;
import org.sawiq.voicenormalizer.client.VoiceNormalizerClient;
import org.sawiq.voicenormalizer.config.GuardConfig;
import org.sawiq.voicenormalizer.config.GuardPreset;
import org.sawiq.voicenormalizer.guard.SpeakerReport;
import org.sawiq.voicenormalizer.voice.VoiceMods;

/** On and off, how strong, and an honest status. */
final class GuardTab implements SettingsTab {
    /** One line of the status block: what to say and in which colour. */
    private record Status(Component text, int color) {
    }

    @Override
    public void build(SettingsList list, Context context) {
        GuardConfig config = context.config();
        VoiceNormalizerClient client = VoiceNormalizerClient.INSTANCE;

        list.category(Component.translatable("voice-normalizer.category.guard"));
        list.option(Component.translatable("voice-normalizer.settings.enabled"),
                Component.translatable("voice-normalizer.settings.enabled.desc"),
                Widgets.toggle(Component.translatable("voice-normalizer.settings.enabled"), config.enabled, client::setEnabled));
        list.option(Component.translatable("voice-normalizer.settings.preset"),
                Component.translatable("voice-normalizer.settings.preset.desc"),
                Widgets.cycle(Component.translatable("voice-normalizer.settings.preset"), List.of(GuardPreset.values()),
                        config.preset, preset -> Component.translatable(preset.translationKey()),
                        preset -> {
                            config.preset = preset;
                            context.preview().run();
                            context.rebuild().run();
                        }));
        list.text(Component.translatable(config.preset.translationKey() + ".desc"), UiPaint.GREY);
        list.option(Component.translatable("voice-normalizer.settings.other_sounds"),
                Component.translatable("voice-normalizer.settings.other_sounds.desc"),
                Widgets.toggle(Component.translatable("voice-normalizer.settings.other_sounds"), config.guardOtherSounds, value -> {
                    config.guardOtherSounds = value;
                    context.preview().run();
                }));
        list.option(Component.translatable("voice-normalizer.settings.notices"),
                Component.translatable("voice-normalizer.settings.notices.desc"),
                Widgets.toggle(Component.translatable("voice-normalizer.settings.notices"), config.showNotices, value -> {
                    config.showNotices = value;
                    context.preview().run();
                }));

        list.category(Component.translatable("voice-normalizer.category.status"));
        list.text(() -> voiceModStatus().text(), () -> voiceModStatus().color(), 1);
        list.text(() -> lastHeardStatus().text(), () -> lastHeardStatus().color(), 1);
        list.text(() -> Component.translatable("voice-normalizer.status.screams", client.screamsCaught()),
                () -> UiPaint.GREEN, 1);
    }

    private static Status voiceModStatus() {
        boolean isSvc = VoiceMods.isSimpleVoiceChatHooked();
        boolean isPlasmo = VoiceMods.isPlasmoVoiceHooked();
        if (!isSvc && !isPlasmo) {
            return new Status(Component.translatable("voice-normalizer.status.voice.none"), UiPaint.RED);
        }
        String key = isSvc && isPlasmo ? "voice-normalizer.status.voice.both"
                : isSvc ? "voice-normalizer.status.voice.svc" : "voice-normalizer.status.voice.plasmo";
        return new Status(Component.translatable(key), UiPaint.GREEN);
    }

    /** Proof that voices pass through at all: who was heard last, and what Voice Normalizer did to them. */
    private static Status lastHeardStatus() {
        VoiceNormalizerClient client = VoiceNormalizerClient.INSTANCE;
        List<SpeakerReport> reports = client.guard().reports();
        if (reports.isEmpty()) {
            return new Status(Component.translatable("voice-normalizer.status.heard.nobody"), UiPaint.GREY);
        }
        SpeakerReport last = reports.getFirst();
        long seconds = Math.max(0L, (System.currentTimeMillis() - last.lastHeardAt()) / 1000L);
        String name = client.nameOf(last.sourceId());
        Component who = name == null ? Component.translatable("voice-normalizer.source.other") : Component.literal(name);
        return new Status(Component.translatable("voice-normalizer.status.heard", who, seconds, Meters.change(last.changeDb())),
                seconds < 3 ? UiPaint.GREEN : UiPaint.TEXT);
    }
}
