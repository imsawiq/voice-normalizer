package org.sawiq.voicenormalizer.client.ui;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.Component;

/**
 * The controls of the settings pages, made the same way everywhere. They are
 * created at the origin; {@link SettingsList} places them.
 *
 * <p>The label sits in the list to the left of the control, so buttons show
 * only their value, as in Plasmo Voice's settings.</p>
 */
final class Widgets {
    private Widgets() {
    }

    static <T> CycleButton<T> cycle(Component label, List<T> values, T initial,
                                    Function<T, Component> names, Consumer<T> onChange) {
        return CycleButton.builder(names, initial)
                .withValues(values)
                .displayOnlyValue()
                .create(0, 0, SettingsList.CONTROL_WIDTH, SettingsList.WIDGET_HEIGHT, label,
                        (button, value) -> onChange.accept(value));
    }

    static CycleButton<Boolean> toggle(Component label, boolean initial, Consumer<Boolean> onChange) {
        return CycleButton.onOffBuilder(initial)
                .displayOnlyValue()
                .create(0, 0, SettingsList.CONTROL_WIDTH, SettingsList.WIDGET_HEIGHT, label,
                        (button, value) -> onChange.accept(value));
    }

    static Button button(Component label, Button.OnPress onPress) {
        return Button.builder(label, onPress).bounds(0, 0, SettingsList.CONTROL_WIDTH, SettingsList.WIDGET_HEIGHT).build();
    }

    static IntSlider slider(int min, int max, int step, int initial, Function<Integer, Component> label, Consumer<Integer> onChange) {
        return new IntSlider(0, 0, SettingsList.CONTROL_WIDTH, SettingsList.WIDGET_HEIGHT, min, max, step, initial,
                label::apply, onChange::accept);
    }
}
