package org.sawiq.voicenormalizer.client.compat;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The drawing the settings screen needs, expressed once so it does not have
 * to know which Minecraft rendering API it runs on.
 *
 * <p>This is the Minecraft 26.x variant, backed by {@code GuiGraphicsExtractor}.
 * A 1.21 build would ship a copy backed by {@code GuiGraphics}; the methods
 * here stay the same in every copy, so nothing outside this package changes.</p>
 */
public final class GuiCanvas {
    private final GuiGraphicsExtractor graphics;
    private final Font font;

    public GuiCanvas(GuiGraphicsExtractor graphics, Font font) {
        this.graphics = graphics;
        this.font = font;
    }

    public Font font() {
        return this.font;
    }

    /** Fills a rectangle with a packed ARGB colour. */
    public void fill(int left, int top, int right, int bottom, int argb) {
        this.graphics.fill(left, top, right, bottom, argb);
    }

    /** Text with a shadow, left edge at x. */
    public void text(Component text, int x, int y, int argb) {
        this.graphics.text(this.font, text, x, y, argb, true);
    }

    /** Text with a shadow, left edge at x. */
    public void text(FormattedCharSequence text, int x, int y, int argb) {
        this.graphics.text(this.font, text, x, y, argb, true);
    }

    public void centeredText(Component text, int centerX, int y, int argb) {
        this.graphics.centeredText(this.font, text, centerX, y, argb);
    }
}
