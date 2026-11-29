package org.sawiq.voicenormalizer.config;

import org.sawiq.voicenormalizer.dsp.GuardSettings;

/** The player's own tuning, used when the preset is {@link GuardPreset#CUSTOM}. Whole decibels. */
public final class CustomTuning {
    public static final int TARGET_MIN = -32;
    public static final int TARGET_MAX = -12;
    public static final int BOOST_MAX = 24;
    public static final int CUT_MAX = 30;
    public static final int CEILING_MIN = -24;

    public boolean leveling = true;
    public int targetDb = -20;
    public int maxBoostDb = 18;
    /** How far a loud voice may be lowered, as a positive number of dB. */
    public int maxCutDb = 18;
    public int ceilingDb = -6;

    public static CustomTuning from(GuardSettings settings) {
        CustomTuning tuning = new CustomTuning();
        tuning.leveling = settings.isLeveling();
        tuning.targetDb = (int) Math.round(settings.targetDb());
        tuning.maxBoostDb = (int) Math.round(settings.maxBoostDb());
        tuning.maxCutDb = (int) Math.round(-settings.maxCutDb());
        tuning.ceilingDb = (int) Math.round(settings.ceilingDb());
        return tuning.sanitize();
    }

    public GuardSettings settings() {
        return new GuardSettings(this.leveling, this.targetDb, this.maxBoostDb, -this.maxCutDb, this.ceilingDb);
    }

    CustomTuning sanitize() {
        this.targetDb = Math.clamp(this.targetDb, TARGET_MIN, TARGET_MAX);
        this.maxBoostDb = Math.clamp(this.maxBoostDb, 0, BOOST_MAX);
        this.maxCutDb = Math.clamp(this.maxCutDb, 0, CUT_MAX);
        this.ceilingDb = Math.clamp(this.ceilingDb, CEILING_MIN, 0);
        return this;
    }
}
