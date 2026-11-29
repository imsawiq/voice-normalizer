package check;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import org.sawiq.voicenormalizer.client.VoiceNormalizerClient;
import org.sawiq.voicenormalizer.client.compat.ClientAccess;
import org.sawiq.voicenormalizer.client.ui.SettingsScreen;
import org.sawiq.voicenormalizer.guard.VoiceGuard;
import org.sawiq.voicenormalizer.voice.VoiceMods;

/**
 * Drives a normal dev client from the title screen: checks Voice Normalizer hooked
 * into the voice mod, sends a scream and plugin music down the same entry
 * point the hooks use, screenshots every settings page and the voice mod's
 * menu, writes {@code uicheck-result.txt} into the run folder and quits.
 *
 * <p>Used instead of Fabric's client gametest where that crashes natively
 * at startup. No world is joined, so the players page shows its empty state.</p>
 */
public final class UiCheck implements ClientModInitializer {
    private static final int RATE = 48_000;
    private static final int FRAME = 960;
    private static final UUID LOUD_FRIEND = UUID.fromString("6a5f1c3e-0000-4000-8000-000000000001");
    private static final UUID RADIO = UUID.fromString("6a5f1c3e-0000-4000-8000-000000000002");

    /** One step and how many ticks to wait before it. */
    private record Step(int delayTicks, Consumer<Minecraft> action) {
    }

    private final Deque<Step> steps = new ArrayDeque<>();
    private final List<String> results = new ArrayList<>();
    private final String voice = System.getenv().getOrDefault("VN_VOICE", "svc");
    private int wait = 200;
    private boolean hasFailed;

    @Override
    public void onInitializeClient() {
        String language = System.getenv().getOrDefault("VN_LANG", "ru_ru");
        then(0, client -> {
            client.options.languageCode = language;
            client.getLanguageManager().setSelected(language);
            client.reloadResourcePacks();
        });
        then(120, client -> checkHooked());
        then(1, client -> checkAudio());
        for (SettingsScreen.Page page : SettingsScreen.Page.values()) {
            String name = page.name().toLowerCase();
            then(1, client -> ClientAccess.openScreen(new SettingsScreen(null, page)));
            then(10, client -> shot(client, name));
            then(1, client -> scrollDown(client));
            then(6, client -> shot(client, name + "-lower"));
        }
        if (this.voice.equals("plasmo")) {
            plasmoMenu();
        } else {
            then(1, client -> VoiceMenus.Svc.open());
            then(10, client -> shot(client, "svc-menu"));
        }
        then(5, this::finish);

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    /** Plasmo Voice's settings window, every tab, so the Addons tab is among them. */
    private void plasmoMenu() {
        then(1, client -> VoiceMenus.Plasmo.open());
        // Plasmo Voice 2.1.17 has seven tabs, Addons last; asking for one more crashes its renderer.
        for (int tab = 0; tab < 7; tab++) {
            int index = tab;
            then(6, client -> VoiceMenus.Plasmo.openTab(index));
            then(8, client -> shot(client, "plasmo-tab-" + index));
        }
        // The Addons tab is open now; Voice Normalizer's entry is further down.
        then(1, this::scrollDown);
        then(6, client -> shot(client, "plasmo-addons-lower"));
    }

    private void then(int delayTicks, Consumer<Minecraft> action) {
        this.steps.addLast(new Step(delayTicks, action));
    }

    private void tick(Minecraft client) {
        if (this.wait-- > 0 || this.steps.isEmpty()) {
            return;
        }
        Step step = this.steps.removeFirst();
        try {
            step.action().accept(client);
        } catch (RuntimeException | AssertionError failure) {
            fail("step failed: " + failure);
            failure.printStackTrace();
        }
        this.wait = this.steps.isEmpty() ? 0 : this.steps.peekFirst().delayTicks();
    }

    private void checkHooked() {
        boolean isHooked = this.voice.equals("plasmo") ? VoiceMods.isPlasmoVoiceHooked() : VoiceMods.isSimpleVoiceChatHooked();
        if (isHooked) {
            pass("hooked into " + this.voice);
        } else {
            fail("not hooked into " + this.voice);
        }
    }

    /** A friend talking quietly, then screaming into a clipping microphone, and a plugin playing loud music. */
    private void checkAudio() {
        double ceiling = VoiceNormalizerClient.INSTANCE.config().settings().ceilingDb();
        long screamsBefore = VoiceNormalizerClient.INSTANCE.screamsCaught();
        for (int i = 0; i < 60; i++) {
            VoiceMods.guard(LOUD_FRIEND, VoiceGuard.Source.PLAYER, tone(-26.0, i), 1, RATE);
        }
        double firstPeak = 0.0;
        double lastPeak = 0.0;
        for (int i = 60; i < 110; i++) {
            short[] frame = tone(0.0, i);
            VoiceMods.guard(LOUD_FRIEND, VoiceGuard.Source.PLAYER, frame, 1, RATE);
            if (i == 60) {
                firstPeak = peakDb(frame);
            }
            lastPeak = peakDb(frame);
        }
        short[] music = tone(0.0, 0);
        VoiceMods.guard(RADIO, VoiceGuard.Source.OTHER, music, 1, RATE);

        check(firstPeak <= ceiling + 0.1, String.format("first scream frame %.1f dB, ceiling %.1f dB", firstPeak, ceiling));
        check(lastPeak <= -12.0, String.format("after a second of screaming %.1f dB", lastPeak));
        check(peakDb(music) <= ceiling + 0.1, String.format("plugin music %.1f dB", peakDb(music)));
        check(VoiceNormalizerClient.INSTANCE.screamsCaught() > screamsBefore, "scream counted");
    }

    private void scrollDown(Minecraft client) {
        Screen screen = ClientAccess.currentScreen();
        if (screen != null) {
            screen.mouseScrolled(screen.width / 2.0, screen.height / 2.0, 0.0, -20.0);
        }
    }

    private void shot(Minecraft client, String name) {
        String file = "vn-" + this.voice + "-" + name + ".png";
        Screenshot.grab(client.gameDirectory, file, client.gameRenderer.mainRenderTarget(), 1, message -> {
        });
        this.results.add("shot " + file);
    }

    private void finish(Minecraft client) {
        this.results.add(this.hasFailed ? "RESULT FAIL" : "RESULT PASS");
        try {
            Files.write(Path.of(client.gameDirectory.getPath(), "uicheck-result.txt"), this.results, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            exception.printStackTrace();
        }
        this.results.forEach(line -> System.out.println("[uicheck] " + line));
        client.stop();
    }

    private void check(boolean condition, String what) {
        if (condition) {
            pass(what);
        } else {
            fail(what);
        }
    }

    private void pass(String what) {
        this.results.add("PASS " + what);
    }

    private void fail(String what) {
        this.hasFailed = true;
        this.results.add("FAIL " + what);
    }

    private static short[] tone(double peakDb, int frameIndex) {
        double amplitude = Math.pow(10.0, peakDb / 20.0) * 32767.0;
        short[] frame = new short[FRAME];
        for (int i = 0; i < FRAME; i++) {
            long sample = (long) frameIndex * FRAME + i;
            frame[i] = (short) Math.round(amplitude * Math.sin(2 * Math.PI * 220.0 * sample / RATE));
        }
        return frame;
    }

    private static double peakDb(short[] samples) {
        int peak = 0;
        for (short sample : samples) {
            peak = Math.max(peak, Math.abs((int) sample));
        }
        return 20.0 * Math.log10(Math.max(1, peak) / 32768.0);
    }
}
