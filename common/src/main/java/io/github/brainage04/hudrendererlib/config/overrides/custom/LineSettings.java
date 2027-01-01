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

    /** Percent of the size of other text. */
    public static final int FULL_SIZE = 100;

    public static final int SMALLEST_SIZE = 50;

    /** For an element without its own. Nothing may be added. */
    public static final LineSettings NONE = new LineSettings();

    /** One line, or all lines with one name. */
    public static final class Line {
        /** Whether the name in front of the value is shown. */
        public boolean showName = true;

        /** The spaces between the name and the value, or {@link #DEFAULT_GAP}. */
        public int gap = DEFAULT_GAP;

        public int size = FULL_SIZE;

        /** Only known for the lines that the element listed, not for those of a config file. */
        private transient boolean isResizable;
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

    /**
     * Lists text that the element draws itself in the size of {@link #size}, which is then the only
     * setting that the config screen shows for it.
     */
    public LineSettings withSize(final String name, final int size) {
        final Line line = new Line();
        line.size = size;
        line.isResizable = true;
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

    /** From {@link #SMALLEST_SIZE} to {@link #FULL_SIZE} percent. */
    public int size(final String name) {
        final Line line = this.lines.get(name);
        return line == null ? FULL_SIZE : Math.clamp(line.size, SMALLEST_SIZE, FULL_SIZE);
    }

    boolean isResizable(final String name) {
        final Line line = this.lines.get(name);
        return line != null && line.isResizable;
    }
}
