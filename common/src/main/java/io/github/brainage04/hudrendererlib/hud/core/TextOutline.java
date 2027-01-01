package io.github.brainage04.hudrendererlib.hud.core;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.ApiStatus;

/** Draws the outline that the game gives a glowing sign, for text in the HUD. */
@ApiStatus.Internal
public final class TextOutline {
    /** As dark as the game's shadow (26.3 Font.java:357). */
    private static final float BRIGHTNESS = 0.25F;

    private static boolean isDrawn;

    private TextOutline() {}

    /** Whether the text that is handed to the game now is an outline. */
    public static boolean isDrawn() {
        return isDrawn;
    }

    static void draw(
            final GuiGraphicsExtractor graphics,
            final Font font,
            final FormattedCharSequence text,
            final int x,
            final int y,
            final int colour) {
        isDrawn = true;
        try {
            graphics.text(font, text, x, y, ARGB.scaleRGB(colour, BRIGHTNESS), false);
        } finally {
            isDrawn = false;
        }
    }
}
