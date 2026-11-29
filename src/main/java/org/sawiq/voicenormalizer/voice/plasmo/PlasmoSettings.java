package org.sawiq.voicenormalizer.voice.plasmo;

import java.util.ArrayList;
import java.util.List;
import org.sawiq.voicenormalizer.client.VoiceNormalizerClient;
import org.sawiq.voicenormalizer.config.GuardConfig;
import org.sawiq.voicenormalizer.config.GuardPreset;
import su.plo.config.entry.BooleanConfigEntry;
import su.plo.config.entry.IntConfigEntry;
import su.plo.slib.api.chat.component.McTextComponent;
import su.plo.voice.api.client.config.addon.AddonConfig;

/**
 * The main Voice Normalizer switches, shown in Plasmo Voice's Addons tab through its
 * own addon config API, so they look exactly like every other Plasmo Voice
 * setting.
 *
 * <p>Voice Normalizer's own config stays the source of truth: Plasmo Voice keeps a
 * copy of these values in its config file, which is overwritten from ours at
 * start, and changes made in either window reach the other.</p>
 */
final class PlasmoSettings {
    private static final List<GuardPreset> PRESETS = List.of(GuardPreset.values());

    private BooleanConfigEntry enabled;
    private IntConfigEntry preset;
    private BooleanConfigEntry otherSounds;
    private boolean isSyncing;

    void register(AddonConfig addonConfig) {
        GuardConfig config = VoiceNormalizerClient.INSTANCE.config();
        // Plasmo Voice translates each entry as a key.
        List<String> presetNames = new ArrayList<>();
        PRESETS.forEach(each -> presetNames.add(each.translationKey()));

        this.enabled = addonConfig.addToggle("enabled",
                McTextComponent.translatable("voice-normalizer.settings.enabled"),
                McTextComponent.translatable("voice-normalizer.settings.enabled.desc"),
                config.enabled);
        this.preset = addonConfig.addDropDown("preset",
                McTextComponent.translatable("voice-normalizer.settings.preset"),
                McTextComponent.translatable("voice-normalizer.settings.preset.desc"),
                presetNames, false, PRESETS.indexOf(config.preset));
        this.otherSounds = addonConfig.addToggle("other-sounds",
                McTextComponent.translatable("voice-normalizer.settings.other_sounds"),
                McTextComponent.translatable("voice-normalizer.settings.other_sounds.desc"),
                config.guardOtherSounds);

        pullFromConfig();
        this.enabled.addChangeListener(value -> push(() -> VoiceNormalizerClient.INSTANCE.setEnabled(value)));
        this.preset.addChangeListener(index -> push(() -> {
            VoiceNormalizerClient.INSTANCE.config().preset = PRESETS.get(Math.clamp(index, 0, PRESETS.size() - 1));
            VoiceNormalizerClient.INSTANCE.applySettings();
        }));
        this.otherSounds.addChangeListener(value -> push(() -> {
            VoiceNormalizerClient.INSTANCE.config().guardOtherSounds = value;
            VoiceNormalizerClient.INSTANCE.applySettings();
        }));
        VoiceNormalizerClient.INSTANCE.addSettingsListener(this::pullFromConfig);
    }

    /** Shows what Voice Normalizer's config says, without echoing the change back to it. */
    private void pullFromConfig() {
        if (this.isSyncing) {
            return;
        }
        GuardConfig config = VoiceNormalizerClient.INSTANCE.config();
        this.isSyncing = true;
        try {
            setIfChanged(this.enabled, config.enabled);
            setIfChanged(this.otherSounds, config.guardOtherSounds);
            int index = PRESETS.indexOf(config.preset);
            if (this.preset.value() != index) {
                this.preset.set(index);
            }
        } finally {
            this.isSyncing = false;
        }
    }

    private void push(Runnable change) {
        if (this.isSyncing) {
            return;
        }
        this.isSyncing = true;
        try {
            change.run();
        } finally {
            this.isSyncing = false;
        }
    }

    private static void setIfChanged(BooleanConfigEntry entry, boolean value) {
        if (entry.value() != value) {
            entry.set(value);
        }
    }
}
