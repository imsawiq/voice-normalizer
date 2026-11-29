package org.sawiq.voicenormalizer.client.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.sawiq.voicenormalizer.client.VoiceNormalizerClient;
import org.sawiq.voicenormalizer.client.compat.ClientAccess;
import org.sawiq.voicenormalizer.client.compat.CompatScreen;
import org.sawiq.voicenormalizer.client.compat.GuiCanvas;

/**
 * Voice Normalizer's window: three pages under one set of tabs, in the same frame as
 * the voice changer studio, Voice Translate and Plasmo Voice's settings.
 *
 * <p>Choices take effect at once and are saved when the window closes, so
 * dragging a slider does not write the file at every step.</p>
 */
public final class SettingsScreen extends CompatScreen {
    /** The pages, in tab order. */
    public enum Page {
        GUARD(GuardTab::new),
        TUNING(TuningTab::new),
        PLAYERS(PlayersTab::new);

        private final Supplier<SettingsTab> factory;

        Page(Supplier<SettingsTab> factory) {
            this.factory = factory;
        }

        private String key() {
            return "voice-normalizer.tab." + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final int KEY_UP = 265;
    private static final int KEY_DOWN = 264;
    private static final int KEY_PAGE_UP = 266;
    private static final int KEY_PAGE_DOWN = 267;
    private static final int FOOTER_BUTTON_WIDTH = 150;

    /** Reopening the window returns to the page last used. */
    private static Page lastPage = Page.GUARD;

    private final Screen parent;
    private Page page;
    private SettingsTab tab;
    private SettingsList list;
    private int keptScroll;

    public SettingsScreen(Screen parent) {
        this(parent, lastPage);
    }

    public SettingsScreen(Screen parent, Page page) {
        super(Component.translatable("voice-normalizer.settings.title"));
        this.parent = parent;
        this.page = page;
    }

    @Override
    protected void init() {
        lastPage = this.page;
        List<ScreenFrame.Tab> tabs = new ArrayList<>();
        for (Page each : Page.values()) {
            tabs.add(new ScreenFrame.Tab(Component.translatable(each.key()), Component.translatable(each.key() + ".desc"),
                    each == this.page, () -> open(each)));
        }
        ScreenFrame.addTabs(tabs, this.width, this.font::width, this::addRenderableWidget);

        if (this.tab == null) {
            this.tab = this.page.factory.get();
        }
        this.list = new SettingsList(this.width, this.font, this::addRenderableWidget);
        VoiceNormalizerClient client = VoiceNormalizerClient.INSTANCE;
        SettingsTab.Context context = new SettingsTab.Context(client.config(), this.font, this::rebuildKeepingScroll,
                client::previewSettings);
        this.tab.build(this.list, context);
        this.list.finish(this.height, this.keptScroll);
        this.keptScroll = 0;

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), pressed -> onClose())
                .bounds(this.width / 2 - FOOTER_BUTTON_WIDTH / 2, ScreenFrame.footerY(this.height), FOOTER_BUTTON_WIDTH,
                        ScreenFrame.WIDGET_HEIGHT)
                .build());
    }

    private void open(Page next) {
        this.page = next;
        this.tab = null;
        rebuildWidgets();
    }

    /** A choice that shows or hides rows lays the page out again without jumping back to its top. */
    private void rebuildKeepingScroll() {
        this.keptScroll = this.list.scrollOffset();
        rebuildWidgets();
    }

    @Override
    protected void paintBehindWidgets(GuiCanvas canvas) {
        ScreenFrame.paintBackground(new UiPaint(canvas), this.width, this.height);
    }

    @Override
    protected void paintAboveWidgets(GuiCanvas canvas, int mouseX, int mouseY) {
        UiPaint paint = new UiPaint(canvas);
        ScreenFrame.paintChrome(paint, this.width, this.height, this.title);
        this.list.paint(paint);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (this.list.scrollBy(-(int) Math.round(vertical * SettingsList.ROW_HEIGHT * 2))) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    /** Arrow and page keys scroll the page. */
    @Override
    protected boolean onKeyPressed(int keyCode) {
        int step = switch (keyCode) {
            case KEY_UP -> -SettingsList.ROW_HEIGHT;
            case KEY_DOWN -> SettingsList.ROW_HEIGHT;
            case KEY_PAGE_UP -> -this.list.viewportHeight();
            case KEY_PAGE_DOWN -> this.list.viewportHeight();
            default -> 0;
        };
        return step != 0 && this.list.scrollBy(step);
    }

    @Override
    public void removed() {
        VoiceNormalizerClient.INSTANCE.applySettings();
        super.removed();
    }

    @Override
    public void onClose() {
        ClientAccess.openScreen(this.parent);
    }
}
