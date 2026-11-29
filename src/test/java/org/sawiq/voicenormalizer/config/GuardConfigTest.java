package org.sawiq.voicenormalizer.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GuardConfigTest {
    private static final UUID STEVE = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void volumeIsClampedAndZeroIsNotStored() {
        GuardConfig config = new GuardConfig();

        config.setVolume(STEVE, 40);
        assertEquals(GuardConfig.VOLUME_MAX_DB, config.volumeOf(STEVE));

        config.setVolume(STEVE, 0);
        assertFalse(config.playerVolumes.containsKey(STEVE));
        assertEquals(0, config.volumeOf(STEVE));
    }

    @Test
    void storedVolumesAreCappedOldestFirst() {
        GuardConfig config = new GuardConfig();
        for (int i = 0; i < 510; i++) {
            config.setVolume(new UUID(0L, i), -3);
        }

        assertEquals(500, config.playerVolumes.size());
        assertFalse(config.playerVolumes.containsKey(new UUID(0L, 0)));
        assertTrue(config.playerVolumes.containsKey(new UUID(0L, 509)));
    }

    @Test
    void customTuningKeepsThePresetItWasCopiedFrom() {
        CustomTuning copy = CustomTuning.from(GuardPreset.STRONG.settings(null));

        assertEquals(GuardPreset.STRONG.settings(null), copy.settings());
    }

    @Test
    void brokenFileFallsBackToDefaultsAndIsKept(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("voice-normalizer.json");
        Files.writeString(file, "{ this is not json");

        GuardConfig config = new ConfigStore(directory).load();

        assertTrue(config.enabled);
        assertEquals(GuardPreset.BALANCED, config.preset);
        assertTrue(Files.exists(directory.resolve("voice-normalizer.json.broken")));
    }

    @Test
    void handEditedValuesAreRepaired(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("voice-normalizer.json"),
                "{\"preset\": null, \"custom\": {\"targetDb\": 50, \"ceilingDb\": 9}, \"playerVolumes\": null, \"screamsCaught\": -4}");

        GuardConfig config = new ConfigStore(directory).load();

        assertEquals(GuardPreset.BALANCED, config.preset);
        assertEquals(CustomTuning.TARGET_MAX, config.custom.targetDb);
        assertEquals(0, config.custom.ceilingDb);
        assertNotNull(config.playerVolumes);
        assertEquals(0, config.screamsCaught);
    }

    @Test
    void savedConfigReadsBackTheSame(@TempDir Path directory) {
        GuardConfig config = new GuardConfig();
        config.preset = GuardPreset.CUSTOM;
        config.custom.ceilingDb = -9;
        config.setVolume(STEVE, -6);
        config.screamsCaught = 12;
        ConfigStore store = new ConfigStore(directory);

        store.save(config);
        GuardConfig loaded = store.load();

        assertEquals(GuardPreset.CUSTOM, loaded.preset);
        assertEquals(-9, loaded.custom.ceilingDb);
        assertEquals(-6, loaded.volumeOf(STEVE));
        assertEquals(12, loaded.screamsCaught);
    }
}
