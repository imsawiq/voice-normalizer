package org.sawiq.voicenormalizer.client;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.sawiq.voicenormalizer.VoiceNormalizer;
import org.sawiq.voicenormalizer.client.compat.ClientAccess;
import org.sawiq.voicenormalizer.client.ui.SettingsScreen;
import org.sawiq.voicenormalizer.config.ConfigStore;
import org.sawiq.voicenormalizer.config.GuardConfig;
import org.sawiq.voicenormalizer.guard.VoiceGuard;
import org.sawiq.voicenormalizer.voice.VoiceMods;

/**
 * Voice Normalizer on the client: owns the settings and the guard, and is driven by
 * the loader's tick and lifecycle events. Settings change on the game thread;
 * the guard on the audio threads only ever sees a finished copy.
 */
public final class VoiceNormalizerClient {
    public static final VoiceNormalizerClient INSTANCE = new VoiceNormalizerClient();

    private static final int PLAYER_REFRESH_TICKS = 10;
    private static final int PRUNE_TICKS = 200;
    /** The scream count is written out about once a minute while it changes. */
    private static final int SAVE_COUNT_TICKS = 1_200;

    /** A scream caught while notices are on, waiting for the game thread to show it. */
    private record Notice(UUID sourceId, double changeDb) {
    }

    private final VoiceGuard guard = new VoiceGuard(System::currentTimeMillis, tuningOf(disabled()));
    private final OnlinePlayers players = new OnlinePlayers();
    /** Bounded: a burst of screams shows a few notices, not a backlog. */
    private final Queue<Notice> notices = new ArrayBlockingQueue<>(4);
    private final AtomicLong screamsCaught = new AtomicLong();
    /** Other windows showing these settings, such as Plasmo Voice's; told after every change. */
    private final List<Runnable> settingsListeners = new CopyOnWriteArrayList<>();
    private ConfigStore store;
    private volatile GuardConfig config = new GuardConfig();
    private KeyBindings keys;
    private long savedScreamCount;
    private boolean wasInWorld;
    private int tickCount;

    private VoiceNormalizerClient() {
    }

    public void initialize(Path configDirectory, KeyBindings keyBindings) {
        this.store = new ConfigStore(configDirectory);
        this.config = this.store.load();
        this.keys = keyBindings;
        this.screamsCaught.set(this.config.screamsCaught);
        this.savedScreamCount = this.config.screamsCaught;
        this.guard.setScreamListener(this::onScream);
        this.guard.configure(tuningOf(this.config));
        VoiceMods.connect(this.guard);
        VoiceNormalizer.LOGGER.info("Voice Normalizer ready: {}", this.config.enabled ? this.config.preset : "off");
    }

    public void shutdown() {
        save();
    }

    public void tick(Minecraft client) {
        if (this.store == null) {
            return;
        }
        this.tickCount++;
        if (this.tickCount % PLAYER_REFRESH_TICKS == 0) {
            this.players.refresh(client);
        }
        if (this.tickCount % PRUNE_TICKS == 0) {
            this.guard.prune();
        }
        if (this.tickCount % SAVE_COUNT_TICKS == 0 && this.screamsCaught.get() != this.savedScreamCount) {
            save();
        }
        handleKeys();
        showNotices();
        trackWorld(client);
    }

    public GuardConfig config() {
        return this.config;
    }

    public VoiceGuard guard() {
        return this.guard;
    }

    /** Screams caught since the mod was installed, this session's included. */
    public long screamsCaught() {
        return this.screamsCaught.get();
    }

    /** Everyone else on the server, by name. */
    public List<OtherPlayer> otherPlayers() {
        return this.players.others();
    }

    /** A player's name, or null for a voice that is no player here, such as plugin music. */
    public String nameOf(UUID id) {
        return this.players.nameOf(id);
    }

    public void setEnabled(boolean isEnabled) {
        this.config.enabled = isEnabled;
        applySettings();
    }

    /**
     * Takes the settings into effect at once without writing the file, for a
     * slider being dragged; the settings window saves when it closes.
     */
    public void previewSettings() {
        this.guard.configure(tuningOf(this.config));
    }

    /** Puts the settings into effect, saves them, and tells the other windows. Game thread. */
    public void applySettings() {
        this.guard.configure(tuningOf(this.config));
        save();
        this.settingsListeners.forEach(Runnable::run);
    }

    public void addSettingsListener(Runnable listener) {
        this.settingsListeners.add(listener);
    }

    /** Audio thread. Loud plugin music is limited too, but only a player can scream. */
    private void onScream(UUID sourceId, VoiceGuard.Source kind, double changeDb) {
        if (kind != VoiceGuard.Source.PLAYER) {
            return;
        }
        this.screamsCaught.incrementAndGet();
        if (this.config.showNotices) {
            this.notices.offer(new Notice(sourceId, changeDb));
        }
    }

    private void handleKeys() {
        if (this.keys == null) {
            return;
        }
        while (this.keys.openSettings().consumeClick()) {
            ClientAccess.openScreen(new SettingsScreen(ClientAccess.currentScreen()));
        }
        while (this.keys.toggle().consumeClick()) {
            setEnabled(!this.config.enabled);
            ClientAccess.actionBar(Component.translatable(this.config.enabled ? "voice-normalizer.toggle.on" : "voice-normalizer.toggle.off"));
        }
    }

    private void showNotices() {
        Notice notice;
        while ((notice = this.notices.poll()) != null) {
            String name = nameOf(notice.sourceId());
            Component who = name == null ? Component.translatable("voice-normalizer.source.other") : Component.literal(name);
            ClientAccess.actionBar(Component.translatable("voice-normalizer.notice.scream", who,
                    Math.round(-notice.changeDb())).withStyle(ChatFormatting.GREEN));
        }
    }

    /** Clears every voice's state on leaving a server, and greets the player once on their first world. */
    private void trackWorld(Minecraft client) {
        boolean isInWorld = client.player != null;
        if (isInWorld && !this.wasInWorld && !this.config.hasSeenWelcome) {
            this.config.hasSeenWelcome = true;
            ClientAccess.chat(Component.translatable("voice-normalizer.welcome").withStyle(ChatFormatting.GREEN));
            save();
        }
        if (!isInWorld && this.wasInWorld) {
            this.guard.clear();
            this.notices.clear();
            save();
        }
        this.wasInWorld = isInWorld;
    }

    private void save() {
        if (this.store == null) {
            return;
        }
        long count = this.screamsCaught.get();
        this.config.screamsCaught = count;
        this.store.save(this.config);
        this.savedScreamCount = count;
    }

    private static VoiceGuard.Tuning tuningOf(GuardConfig config) {
        Map<UUID, Double> volumes = new HashMap<>();
        config.playerVolumes.forEach((id, decibels) -> volumes.put(id, (double) decibels));
        return new VoiceGuard.Tuning(config.enabled, config.settings(), config.guardOtherSounds, volumes);
    }

    /** Before the config is read, nothing is touched. */
    private static GuardConfig disabled() {
        GuardConfig config = new GuardConfig();
        config.enabled = false;
        return config;
    }
}
