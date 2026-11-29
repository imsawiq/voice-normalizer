package org.sawiq.voicenormalizer.client.ui;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import org.sawiq.voicenormalizer.config.CustomTuning;
import org.sawiq.voicenormalizer.config.GuardConfig;
import org.sawiq.voicenormalizer.config.GuardPreset;

/**
 * The sliders behind the presets. They show whatever is in effect; moving
 * one copies the current preset into the player's own tuning and switches
 * to it, so nothing jumps when they start adjusting.
 */
final class TuningTab implements SettingsTab {
    @Override
    public void build(SettingsList list, Context context) {
        GuardConfig config = context.config();
        CustomTuning shown = config.preset == GuardPreset.CUSTOM ? config.custom : CustomTuning.from(config.settings());

        list.text(Component.translatable("voice-normalizer.tuning.intro"), UiPaint.GREY);

        list.category(Component.translatable("voice-normalizer.category.leveling"));
        list.option(Component.translatable("voice-normalizer.tuning.leveling"),
                Component.translatable("voice-normalizer.tuning.leveling.desc"),
                Widgets.toggle(Component.translatable("voice-normalizer.tuning.leveling"), shown.leveling,
                        value -> change(context, tuning -> tuning.leveling = value)));
        list.option(Component.translatable("voice-normalizer.tuning.target"),
                Component.translatable("voice-normalizer.tuning.target.desc"),
                Widgets.slider(CustomTuning.TARGET_MIN, CustomTuning.TARGET_MAX, 1, shown.targetDb, Meters::change,
                        value -> change(context, tuning -> tuning.targetDb = value)));
        list.option(Component.translatable("voice-normalizer.tuning.boost"),
                Component.translatable("voice-normalizer.tuning.boost.desc"),
                Widgets.slider(0, CustomTuning.BOOST_MAX, 1, shown.maxBoostDb, Meters::change,
                        value -> change(context, tuning -> tuning.maxBoostDb = value)));
        list.option(Component.translatable("voice-normalizer.tuning.cut"),
                Component.translatable("voice-normalizer.tuning.cut.desc"),
                Widgets.slider(0, CustomTuning.CUT_MAX, 1, shown.maxCutDb, value -> Meters.change(-value),
                        value -> change(context, tuning -> tuning.maxCutDb = value)));

        list.category(Component.translatable("voice-normalizer.category.ceiling"));
        list.option(Component.translatable("voice-normalizer.tuning.ceiling"),
                Component.translatable("voice-normalizer.tuning.ceiling.desc"),
                Widgets.slider(CustomTuning.CEILING_MIN, 0, 1, shown.ceilingDb, Meters::change,
                        value -> change(context, tuning -> tuning.ceilingDb = value)));
        list.text(Component.translatable("voice-normalizer.tuning.ceiling.hint"), UiPaint.DIM);

        list.gap(6);
        list.row(Widgets.button(Component.translatable("voice-normalizer.tuning.reset"), pressed -> {
            config.preset = GuardPreset.BALANCED;
            config.custom = new CustomTuning();
            context.preview().run();
            context.rebuild().run();
        }));
    }

    /** Moves to the player's own tuning, starting from what was in effect, and applies one change to it. */
    private static void change(Context context, Consumer<CustomTuning> edit) {
        GuardConfig config = context.config();
        if (config.preset != GuardPreset.CUSTOM) {
            config.custom = CustomTuning.from(config.settings());
            config.preset = GuardPreset.CUSTOM;
        }
        edit.accept(config.custom);
        context.preview().run();
    }
}
