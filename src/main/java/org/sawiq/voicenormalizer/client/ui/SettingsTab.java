package org.sawiq.voicenormalizer.client.ui;

import net.minecraft.client.gui.Font;
import org.sawiq.voicenormalizer.config.GuardConfig;

/** One page of the settings screen. */
interface SettingsTab {
    void build(SettingsList list, Context context);

    /**
     * What a page may ask of the screen.
     *
     * @param rebuild lays the page out again, for a choice that shows or hides other settings
     * @param preview puts the settings into effect now without saving; the screen saves on close
     */
    record Context(GuardConfig config, Font font, Runnable rebuild, Runnable preview) {
    }
}
