package org.sawiq.voicenormalizer.client.ui;

import net.minecraft.network.chat.Component;
import org.sawiq.voicenormalizer.guard.SpeakerReport;

/** How a voice's levels are drawn and written on the settings pages. */
final class Meters {
    /** The quietest level a meter shows; anything below reads as an empty bar. */
    private static final double FLOOR_DB = -60.0;
    private static final int BAR_HEIGHT = 3;
    private static final int TEXT_WIDTH = 92;
    private static final int OUTPUT_COLOR = 0xFF55DDAA;

    private Meters() {
    }

    /** "−7 dB", "+4 dB" or "0 dB", whole decibels with a real minus sign. */
    static Component change(double decibels) {
        long rounded = Math.round(decibels);
        if (rounded == 0) {
            return Component.translatable("voice-normalizer.unit.db", "0");
        }
        String sign = rounded > 0 ? "+" : "−";
        return Component.translatable("voice-normalizer.unit.db", sign + Math.abs(rounded));
    }

    /**
     * Two thin bars, how loud the voice comes in over how loud it is played,
     * and what Voice Normalizer changed written beside them. A report of null is a
     * voice not heard lately.
     */
    static void paint(UiPaint paint, int x, int y, int width, SpeakerReport report) {
        int barWidth = Math.max(20, width - TEXT_WIDTH - 6);
        if (report == null) {
            paint.bar(x, y + 1, barWidth, BAR_HEIGHT, 0.0, UiPaint.GREY);
            paint.bar(x, y + 2 + BAR_HEIGHT, barWidth, BAR_HEIGHT, 0.0, OUTPUT_COLOR);
            paint.line(Component.translatable("voice-normalizer.players.silent"), x + barWidth + 6, y, TEXT_WIDTH, UiPaint.DIM);
            return;
        }
        paint.bar(x, y + 1, barWidth, BAR_HEIGHT, fraction(report.inputDb()), UiPaint.GREY);
        paint.bar(x, y + 2 + BAR_HEIGHT, barWidth, BAR_HEIGHT, fraction(report.outputDb()), OUTPUT_COLOR);
        Component text = report.screams() > 0
                ? Component.translatable("voice-normalizer.players.change_screams", change(report.changeDb()), report.screams())
                : change(report.changeDb());
        paint.line(text, x + barWidth + 6, y, TEXT_WIDTH, colorFor(report.changeDb()));
    }

    private static double fraction(double decibels) {
        return (decibels - FLOOR_DB) / -FLOOR_DB;
    }

    private static int colorFor(double changeDb) {
        if (changeDb <= -1.0) {
            return UiPaint.GREEN;
        }
        return changeDb >= 1.0 ? UiPaint.BLUE : UiPaint.GREY;
    }
}
