package org.sawiq.voicenormalizer.mixin;

import org.sawiq.voicenormalizer.VoiceNormalizer;
import org.sawiq.voicenormalizer.client.compat.ClientAccess;
import org.sawiq.voicenormalizer.client.ui.SettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import su.plo.lib.mod.client.gui.components.Button;
//? if >=26.4 {
import com.llamalad7.mixinextras.sugar.Local;
import su.plo.lib.mod.client.gui.components.CompositeColumnWidget;
//?}
import su.plo.slib.api.chat.component.McTextComponent;
import su.plo.voice.api.client.PlasmoVoiceClient;
import su.plo.voice.client.config.VoiceClientConfig;
import su.plo.voice.client.config.addon.VoiceAddonConfig;
import su.plo.voice.client.gui.settings.VoiceSettingsScreen;
import su.plo.voice.client.gui.settings.tab.AddonsTabWidget;
import su.plo.voice.client.gui.settings.tab.TabWidget;

/**
 * Puts a button that opens Voice Normalizer's own window under its switches in
 * Plasmo Voice's Addons tab. The switches above it come through Plasmo
 * Voice's addon config API; only the button needs a mixin, because that API
 * has no buttons.
 */
@Mixin(AddonsTabWidget.class)
public abstract class PlasmoAddonsTabMixin extends TabWidget {
    protected PlasmoAddonsTabMixin(VoiceSettingsScreen parent, PlasmoVoiceClient voiceClient, VoiceClientConfig config) {
        super(parent, voiceClient, config);
    }

    // Plasmo Voice 2.2 (26.4) lays each addon out as a category of column
    // widgets, so the button goes into that category instead of a list entry.
    @Inject(method = "createAddonEntry", at = @At("TAIL"), require = 0)
    private void voicenormalizer$addOpenButton(VoiceAddonConfig addonConfig, CallbackInfo callbackInfo
            //? if >=26.4 {
            , @Local CompositeColumnWidget category
            //?}
    ) {
        try {
            if (!VoiceNormalizer.MOD_ID.equals(addonConfig.getAddon().getId())) {
                return;
            }
            //? if >=26.4 {
            category.add(new Button(0, 0, ELEMENT_WIDTH, 20,
            //?} else {
            /*addEntry(new FullWidthEntry<>(new Button(0, 0, 220, 20,
            *///?}
                    McTextComponent.translatable("voice-normalizer.menu.open_full"),
                    pressed -> ClientAccess.openScreen(new SettingsScreen(ClientAccess.currentScreen())),
                    //? if >=26.4 {
                    Button.NO_TOOLTIP));
                    //?} else {
                    /*Button.NO_TOOLTIP)));
                    *///?}
        } catch (RuntimeException exception) {
            VoiceNormalizer.LOGGER.error("Could not add the Voice Normalizer button to Plasmo Voice's settings", exception);
        }
    }
}
