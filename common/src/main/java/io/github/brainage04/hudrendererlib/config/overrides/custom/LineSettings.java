package io.github.brainage04.hudrendererlib.config.overrides.custom;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a player can change for single lines of an element, by the name that the element gives a
 * line in {@code NumberLines.line(...)}. The config screen lists the lines that the element puts
 * here.
 */
public final class LineSettings {
    /** The gap that follows the element's text alignment. */
    public static final int DEFAULT_GAP = 0;

    /** One line, or all lines with one name. */
    public static final class Line {
        /** Whether the name in front of the value is shown. */
        public boolean showName = true;

        /** The spaces between the name and the value, or {@link #DEFAULT_GAP}. */
        public int gap = DEFAULT_GAP;
    }

    private final Map<String, Line> lines = new LinkedHashMap<>();

    /** Lists a line that shows its name with the default gap. */
    public LineSettings with(final String name) {
        return this.with(name, true, DEFAULT_GAP);
    }

    public LineSettings with(final String name, final boolean showName, final int gap) {
        final Line line = new Line();
        line.showName = showName;
        line.gap = gap;
        this.lines.put(name, line);
        return this;
    }

    public Map<String, Line> all() {
        return this.lines;
    }

    public boolean showsName(final String name) {
        final Line line = this.lines.get(name);
        return line == null || line.showName;
    }

    public int gap(final String name) {
        final Line line = this.lines.get(name);
        return line == null ? DEFAULT_GAP : line.gap;
    }
}
