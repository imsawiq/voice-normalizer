package org.sawiq.voicenormalizer.dsp;

/**
 * How one voice is shaped, all in dB relative to full scale.
 *
 * @param isLeveling whether quiet voices are lifted and loud ones lowered toward {@code targetDb}
 * @param targetDb   the speech level voices are brought to
 * @param maxBoostDb the most a quiet voice is lifted, 0 or more
 * @param maxCutDb   the most a loud voice is lowered, 0 or less
 * @param ceilingDb  no sample is ever played louder than this, whatever comes in
 */
public record GuardSettings(boolean isLeveling, double targetDb, double maxBoostDb, double maxCutDb, double ceilingDb) {
    public GuardSettings {
        maxBoostDb = Math.max(0.0, maxBoostDb);
        maxCutDb = Math.min(0.0, maxCutDb);
        ceilingDb = Math.min(0.0, ceilingDb);
    }
}
