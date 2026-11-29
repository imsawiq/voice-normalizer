package org.sawiq.voicenormalizer.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.sawiq.voicenormalizer.dsp.GuardSettings;

/** Everything the player can set. Mutable for Gson and the settings screen; changed on the game thread. */
public final class GuardConfig {
    public static final int VOLUME_MIN_DB = -24;
    public static final int VOLUME_MAX_DB = 12;
    /** Enough for everyone one plays with; the oldest entries go first. */
    private static final int MAX_PLAYER_VOLUMES = 500;

    public boolean enabled = true;
    public GuardPreset preset = GuardPreset.BALANCED;
    public CustomTuning custom = new CustomTuning();
    /** Also guard audio that is not a player talking, such as music a server plugin plays through voice chat. */
    public boolean guardOtherSounds = true;
    /** A line above the hotbar each time a scream is caught. */
    public boolean showNotices = false;
    /** The player's own volume per speaker in dB; players at 0 are not stored. */
    public Map<UUID, Integer> playerVolumes = new LinkedHashMap<>();
    /** Screams caught since the mod was installed; shown on the main page. */
    public long screamsCaught = 0;
    /** The one-time hint about where the settings are has been shown. */
    public boolean hasSeenWelcome = false;

    public GuardSettings settings() {
        return this.preset.settings(this.custom);
    }

    public int volumeOf(UUID player) {
        return this.playerVolumes.getOrDefault(player, 0);
    }

    public void setVolume(UUID player, int decibels) {
        int clamped = Math.clamp(decibels, VOLUME_MIN_DB, VOLUME_MAX_DB);
        this.playerVolumes.remove(player);
        if (clamped != 0) {
            this.playerVolumes.put(player, clamped);
        }
        trimVolumes();
    }

    /** Repairs what a hand-edited or older file left missing or out of range. */
    public GuardConfig sanitize() {
        if (this.preset == null) {
            this.preset = GuardPreset.BALANCED;
        }
        if (this.custom == null) {
            this.custom = new CustomTuning();
        }
        this.custom.sanitize();
        if (this.playerVolumes == null) {
            this.playerVolumes = new LinkedHashMap<>();
        }
        this.playerVolumes.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null
                || entry.getValue() == 0);
        this.playerVolumes.replaceAll((id, volume) -> Math.clamp(volume, VOLUME_MIN_DB, VOLUME_MAX_DB));
        trimVolumes();
        this.screamsCaught = Math.max(0, this.screamsCaught);
        return this;
    }

    private void trimVolumes() {
        while (this.playerVolumes.size() > MAX_PLAYER_VOLUMES) {
            this.playerVolumes.remove(this.playerVolumes.keySet().iterator().next());
        }
    }
}
