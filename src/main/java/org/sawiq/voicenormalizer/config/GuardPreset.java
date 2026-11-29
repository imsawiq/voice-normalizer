package org.sawiq.voicenormalizer.config;

import java.util.Locale;
import org.sawiq.voicenormalizer.dsp.GuardSettings;

/** Ready-made strengths, so most players never touch a slider. */
public enum GuardPreset {
    /** Only the worst is stopped; voices keep most of their dynamics. */
    GENTLE(new GuardSettings(true, -22.0, 10.0, -10.0, -3.0)),
    /** The default: quiet friends audible, screams cut down to talking. */
    BALANCED(new GuardSettings(true, -20.0, 18.0, -18.0, -6.0)),
    /** For headphones late at night: everyone at one calm level, nothing above it. */
    STRONG(new GuardSettings(true, -24.0, 20.0, -24.0, -12.0)),
    /** The player's own sliders. */
    CUSTOM(null);

    private final GuardSettings settings;

    GuardPreset(GuardSettings settings) {
        this.settings = settings;
    }

    public GuardSettings settings(CustomTuning custom) {
        return this == CUSTOM ? custom.settings() : this.settings;
    }

    public String translationKey() {
        return "voice-normalizer.preset." + name().toLowerCase(Locale.ROOT);
    }
}
