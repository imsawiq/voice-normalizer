package org.sawiq.voicenormalizer.mixin;

import de.maxhenkel.voicechat.gui.VoiceChatScreen;
import de.maxhenkel.voicechat.gui.VoiceChatScreenBase;
import de.maxhenkel.voicechat.gui.widgets.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.sawiq.voicenormalizer.VoiceNormalizer;
import org.sawiq.voicenormalizer.client.compat.ClientAccess;
import org.sawiq.voicenormalizer.client.ui.SettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a Voice Normalizer button to Simple Voice Chat's menu, in the bottom row
 * right after its own mute, deafen and settings icons.
 *
 * <p>The spot is read off the rightmost icon of that group rather than
 * hard-coded, the same way Voice Translate finds its own; whichever of the
 * two is added second lines up after the first, so they never overlap. The
 * voice changer's button sits at the top and is not in the way.</p>
 */
@Mixin(VoiceChatScreen.class)
public abstract class SimpleVoiceChatMenuMixin extends Screen {
    @Unique
    private static final Identifier NORMALIZER$ICON = Identifier.fromNamespaceAndPath(VoiceNormalizer.MOD_ID, "icons/normalizer");
    @Unique
    private static final int NORMALIZER$SPACING = 22;
    /** Where the bottom left group ends: Simple Voice Chat's menu is 195 wide and its right half holds the group button. */
    @Unique
    private static final int NORMALIZER$LEFT_GROUP_END = 97;

    protected SimpleVoiceChatMenuMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void voicenormalizer$addButton(CallbackInfo callbackInfo) {
        try {
            ImageButton anchor = voicenormalizer$lastLeftIcon();
            if (anchor == null) {
                return;
            }
            ImageButton button = new ImageButton(anchor.getX() + NORMALIZER$SPACING, anchor.getY(), NORMALIZER$ICON,
                    pressed -> ClientAccess.openScreen(new SettingsScreen((Screen) (Object) this)));
            button.setTooltip(Tooltip.create(Component.translatable("voice-normalizer.menu.open")));
            addRenderableWidget(button);
        } catch (RuntimeException exception) {
            // The voice chat menu must keep working whatever happens here.
            VoiceNormalizer.LOGGER.error("Could not add the Voice Normalizer button to Simple Voice Chat's menu", exception);
        }
    }

    /** The rightmost icon of the group in the bottom left corner, including buttons other mods put there. */
    @Unique
    private ImageButton voicenormalizer$lastLeftIcon() {
        int groupEnd = ((VoiceChatScreenBase) (Object) this).getGuiLeft() + NORMALIZER$LEFT_GROUP_END;
        ImageButton anchor = null;
        for (GuiEventListener child : children()) {
            if (!(child instanceof ImageButton icon) || icon.getX() >= groupEnd) {
                continue;
            }
            boolean isLower = anchor == null || icon.getY() > anchor.getY();
            boolean isFurtherRight = anchor != null && icon.getY() == anchor.getY() && icon.getX() > anchor.getX();
            if (isLower || isFurtherRight) {
                anchor = icon;
            }
        }
        return anchor;
    }
}
