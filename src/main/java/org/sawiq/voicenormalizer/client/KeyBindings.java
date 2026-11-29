package org.sawiq.voicenormalizer.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.sawiq.voicenormalizer.VoiceNormalizer;

/**
 * The mod's keys, under their own heading in the controls screen. Unbound by
 * default: the settings are a click away in the voice mod's menu, and a
 * default key would only clash with someone's.
 */
public final class KeyBindings {
    public static final Identifier CATEGORY_ID = Identifier.fromNamespaceAndPath(VoiceNormalizer.MOD_ID, "main");

    private final KeyMapping openSettings;
    private final KeyMapping toggle;

    /** @param category the heading; each loader registers it its own way */
    public KeyBindings(KeyMapping.Category category) {
        this.openSettings = new KeyMapping("key.voice-normalizer.settings", InputConstants.UNKNOWN.getValue(), category);
        this.toggle = new KeyMapping("key.voice-normalizer.toggle", InputConstants.UNKNOWN.getValue(), category);
    }

    public List<KeyMapping> all() {
        return List.of(this.openSettings, this.toggle);
    }

    KeyMapping openSettings() {
        return this.openSettings;
    }

    KeyMapping toggle() {
        return this.toggle;
    }
}
