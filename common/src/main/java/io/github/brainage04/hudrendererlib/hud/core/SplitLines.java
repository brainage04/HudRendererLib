package io.github.brainage04.hudrendererlib.hud.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Keeps how lines wrap, as most of them are the same in the next frame. The game makes a new {@link
 * Language} whenever its resources reload, fonts included (26.3 LanguageManager.java:54-68), and a
 * font option that needs no reload changes the width of a line.
 */
final class SplitLines {
    private static final int MOST_LINES = 64;
    private static final Map<Component, SplitLine> LINES = new HashMap<>();
    private static Language language;

    private record SplitLine(int width, int maxWidth, List<FormattedCharSequence> parts) {}

    private SplitLines() {}

    static List<FormattedCharSequence> of(
            final Font font, final Component line, final int width, final int maxWidth) {
        if (language != Language.getInstance() || LINES.size() >= MOST_LINES) {
            LINES.clear();
            language = Language.getInstance();
        }
        final SplitLine last = LINES.get(line);
        if (last != null && last.width == width && last.maxWidth == maxWidth) {
            return last.parts;
        }
        final List<FormattedCharSequence> parts = font.split(line, maxWidth);
        LINES.put(line.copy(), new SplitLine(width, maxWidth, parts));
        return parts;
    }
}
