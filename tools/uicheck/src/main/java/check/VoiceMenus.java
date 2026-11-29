package check;

import org.sawiq.voicenormalizer.client.compat.ClientAccess;

/**
 * Opens each voice mod's own menu. Kept apart from {@link UiCheck}, and in
 * one class per mod, so a run with one voice mod never loads the other's
 * classes.
 */
final class VoiceMenus {
    private VoiceMenus() {
    }

    static final class Svc {
        private Svc() {
        }

        static void open() {
            ClientAccess.openScreen(new de.maxhenkel.voicechat.gui.VoiceChatScreen());
        }
    }

    static final class Plasmo {
        private Plasmo() {
        }

        static void open() {
            su.plo.lib.mod.client.gui.screen.ScreenWrapper.openScreen(
                    new su.plo.voice.client.gui.settings.VoiceSettingsScreen(su.plo.voice.client.ModVoiceClient.INSTANCE));
        }

        static void openTab(int index) {
            su.plo.lib.mod.client.gui.screen.ScreenWrapper.getCurrentWrappedScreen().ifPresent(wrapper -> {
                if (wrapper.getScreen() instanceof su.plo.voice.client.gui.settings.VoiceSettingsScreen settings) {
                    settings.getNavigation().openTab(index);
                }
            });
        }
    }
}
