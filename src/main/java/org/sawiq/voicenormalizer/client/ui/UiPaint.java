package org.sawiq.voicenormalizer.client.ui;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.sawiq.voicenormalizer.client.compat.GuiCanvas;

/**
 * Everything the settings screen draws besides widgets, in its colours:
 * text, fills, progress bars, wrapped paragraphs. It draws through
 * {@link GuiCanvas}, so it is the same on every Minecraft version.
 */
final class UiPaint {
    static final int WHITE = 0xFFFFFFFF;
    static final int TEXT = 0xFFE0E0E0;
    static final int GREY = 0xFFA0A0A0;
    static final int DIM = 0xFF808080;
    static final int GREEN = 0xFF66DD66;
    static final int YELLOW = 0xFFFFCC55;
    static final int RED = 0xFFFF7777;
    static final int BLUE = 0xFF5599FF;
    static final int LINE_HEIGHT = 10;

    private static final int BAR_TRACK = 0xFF202020;

    private final GuiCanvas canvas;
    private final Font font;

    UiPaint(GuiCanvas canvas) {
        this.canvas = canvas;
        this.font = canvas.font();
    }

    void fill(int left, int top, int right, int bottom, int argb) {
        this.canvas.fill(left, top, right, bottom, argb);
    }

    void text(Component text, int x, int y, int argb) {
        this.canvas.text(text, x, y, argb);
    }

    void text(FormattedCharSequence text, int x, int y, int argb) {
        this.canvas.text(text, x, y, argb);
    }

    void centeredText(Component text, int centerX, int y, int argb) {
        this.canvas.centeredText(text, centerX, y, argb);
    }

    /** @param fraction 0 to 1; values outside are clamped */
    void bar(int x, int y, int width, int height, double fraction, int color) {
        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        fill(x, y, x + width, y + height, BAR_TRACK);
        fill(x, y, x + (int) Math.round(width * clamped), y + height, color);
    }

    /** At most {@code maxLines} lines wrapped to a width, styles kept; a cut last line ends in "...". */
    void paragraph(Component text, int x, int y, int width, int maxLines, int color) {
        List<FormattedCharSequence> lines = this.font.split(text, width);
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
            boolean isCut = i == maxLines - 1 && lines.size() > maxLines;
            if (isCut) {
                String rest = text.getString();
                line(Component.literal(rest.substring(Math.min(rest.length(), approximateOffset(lines, i)))), x, y, width, color);
            } else {
                text(lines.get(i), x, y, color);
            }
            y += LINE_HEIGHT;
        }
    }

    /** One line cut to the width with an ellipsis, for names and paths of any length. */
    void line(Component text, int x, int y, int width, int color) {
        if (this.font.width(text) <= width) {
            text(text, x, y, color);
            return;
        }
        String cut = this.font.plainSubstrByWidth(text.getString(), width - this.font.width("...")) + "...";
        text(Component.literal(cut).withStyle(text.getStyle()), x, y, color);
    }

    private int approximateOffset(List<FormattedCharSequence> lines, int upTo) {
        int characters = 0;
        for (int i = 0; i < upTo; i++) {
            StringBuilder plain = new StringBuilder();
            lines.get(i).accept((index, style, codePoint) -> {
                plain.appendCodePoint(codePoint);
                return true;
            });
            characters += plain.length() + 1;
        }
        return characters;
    }
}
