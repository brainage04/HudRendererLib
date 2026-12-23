package io.github.brainage04.hudrendererlib.util;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Builds the lines of a HUD element that follows the Number Spacing and Text Alignment settings.
 * With spacing on, every value sits at the right end of a column, which lines with the same name
 * share. Text Alignment places the label of a line and everything after it, so an element has to
 * build all its lines here: the edges are those of the widest one.
 *
 * <pre>{@code
 * final NumberLines lines = new NumberLines(settings);
 * lines.line("speed").label("Speed: ").value(speed, "999.99").text(" m/s");
 * lines.line("counts").label("Arrows: ").value("64");
 * return lines.build();
 * }</pre>
 */
public final class NumberLines {
    /** Stands for a value that is not known yet. */
    public static final String MISSING = "-";

    private static final Pattern NUMBER =
            Pattern.compile("([-+\u2212]?)(\\p{Nd}+(?:[.,\u066B]\\p{Nd}+)?)");

    // assets/hudrendererlib/font/spacing.json: U+2000 is 1 pixel wide, U+2001 2, U+2002 4 and so on
    // up to U+2008, which is 256.
    private static final Style SPACING =
            Style.EMPTY.withFont(
                    new FontDescription.Resource(
                            Identifier.fromNamespaceAndPath(HudRendererLib.MOD_ID, "spacing")));
    private static final char NARROWEST_SPACE = '\u2000';
    private static final int SPACES = 9;
    private static final int WIDEST_SPACING = 1 << (SPACES - 1);

    private record Column(String element, String line, int index, String widest) {}

    /** The widest value so far of each column that outgrew its {@code widest}. */
    private static final Map<Column, String> OUTGROWN = new HashMap<>();

    private record Value(String text, @Nullable String widest, Style style) {}

    public static final class Line {
        private final String name;
        private final List<Value> values = new ArrayList<>();

        /** The text before each value, then the text after the last one. */
        private final List<MutableComponent> texts = new ArrayList<>();

        private Style style = Style.EMPTY;

        private @Nullable Component label;

        /** Everything after the label. */
        private MutableComponent built;

        /** Where the last value placed so far ends. */
        private int end;

        /** Spare width that goes in front of the next value, or behind the line. */
        private int trailing;

        private Line(final String name) {
            this.name = name;
            this.texts.add(Component.empty());
        }

        /** The name of what follows it, such as {@code "Speed: "}. A line can do without one. */
        public Line label(final String text) {
            return this.label(Component.literal(text).withStyle(this.style));
        }

        public Line label(final Component text) {
            this.label = text;
            return this;
        }

        private int labelWidth(final Font font) {
            return this.label == null ? 0 : font.width(this.label);
        }

        public Line text(final String text) {
            return this.text(Component.literal(text).withStyle(this.style));
        }

        public Line text(final Component text) {
            this.texts.getLast().append(text);
            return this;
        }

        /** The style of the text and values that follow. */
        public Line style(final Style newStyle) {
            this.style = newStyle;
            return this;
        }

        /** A value that seldom changes its width: its column is as wide as its widest value now. */
        public Line value(final String value) {
            return this.add(value, null);
        }

        /**
         * A value that often changes its width: its column always has room for {@code widest}, and
         * for the widest value so far once one was wider.
         */
        public Line value(final String value, final String widest) {
            return this.add(value, widest);
        }

        private Line add(final String value, final @Nullable String widest) {
            this.values.add(new Value(value, widest, this.style));
            this.texts.add(Component.empty());
            return this;
        }

        private Component styled(final int index, final String text) {
            return Component.literal(text).withStyle(this.values.get(index).style);
        }

        private int startOf(final int index, final Font font) {
            return this.end + font.width(this.texts.get(index));
        }

        private void place(final int index, final String shown, final int spacing) {
            this.built
                    .append(this.texts.get(index))
                    .append(spacing(spacing))
                    .append(this.styled(index, shown));
        }
    }

    private final CoreSettings settings;
    private final List<Line> lines = new ArrayList<>();

    /** The widest values before these lines outgrew them. */
    private final Map<Column, String> replaced = new HashMap<>();

    public NumberLines(final CoreSettings settings) {
        this.settings = settings;
    }

    /**
     * Starts a line.
     *
     * @param name the same for lines whose values share their columns
     */
    public Line line(final String name) {
        final Line line = new Line(name);
        this.lines.add(line);
        return line;
    }

    public int size() {
        return this.lines.size();
    }

    /** Drops the lines from {@code size} on, so that the columns only fit the lines before it. */
    public void truncate(final int size) {
        this.lines.subList(size, this.lines.size()).clear();
        OUTGROWN.putAll(this.replaced);
        this.replaced.clear();
    }

    public TextList build() {
        final Font font = Minecraft.getInstance().font;
        final EnumNumberSpacing spacing = HudRendererLib.getNumberSpacing(this.settings);
        final EnumTextAlignment alignment = HudRendererLib.getTextAlignment(this.settings);
        final Map<String, List<Line>> tables = new HashMap<>();
        for (Line line : this.lines) {
            line.built = Component.empty();
            line.end = alignment == EnumTextAlignment.LEFT ? line.labelWidth(font) : 0;
            line.trailing = 0;
            if (spacing == EnumNumberSpacing.OFF) {
                for (int i = 0; i < line.values.size(); i++) {
                    line.place(i, line.values.get(i).text, 0);
                }
            } else {
                tables.computeIfAbsent(line.name, _ -> new ArrayList<>()).add(line);
            }
        }
        for (List<Line> table : tables.values()) {
            List<Line> rows = table;
            for (int column = 0; !rows.isEmpty(); column++) {
                final int index = column;
                rows = rows.stream().filter(line -> line.values.size() > index).toList();
                this.placeColumn(rows, index, font, spacing == EnumNumberSpacing.FILL, alignment);
            }
        }
        for (Line line : this.lines) {
            line.built.append(line.texts.getLast()).append(spacing(line.trailing));
        }
        return switch (alignment) {
            case EDGES -> this.atEdges(font);
            case CENTER -> this.aroundMiddle(font);
            case LEFT, RIGHT -> this.joined(_ -> 0, _ -> 0, _ -> 0);
        };
    }

    private TextList atEdges(final Font font) {
        final int width =
                this.fitting(
                        this.widest(
                                line -> line.labelWidth(font) + font.width(line.built), _ -> true));
        return this.joined(
                _ -> 0,
                line ->
                        line.label == null
                                ? 0
                                : width - line.labelWidth(font) - font.width(line.built),
                _ -> 0);
    }

    private TextList aroundMiddle(final Font font) {
        final int labels = this.widest(line -> line.labelWidth(font), _ -> true);
        final int values = this.widest(line -> font.width(line.built), line -> line.label != null);
        final int width =
                this.fitting(
                        Math.max(
                                labels + values,
                                this.widest(
                                        line -> font.width(line.built),
                                        line -> line.label == null)));
        final int middle = Math.max(0, width - labels - values) / 2 + labels;
        final ToIntFunction<Line> before =
                line ->
                        line.label == null
                                ? (width - font.width(line.built)) / 2
                                : middle - line.labelWidth(font);
        // the renderer centres each line, so all of them take the whole width
        final TextList list =
                this.joined(
                        before,
                        _ -> 0,
                        line ->
                                width
                                        - before.applyAsInt(line)
                                        - line.labelWidth(font)
                                        - font.width(line.built));
        if (labels > 0) {
            list.setMiddleShift(width / 2 - middle);
        }
        return list;
    }

    /** The renderer wraps lines at the maximum width, and spacing must not push a line past it. */
    private int fitting(final int width) {
        final int maxWidth = HudRendererLib.getMaxWidth(this.settings);
        return maxWidth > 0 ? Math.min(width, maxWidth) : width;
    }

    private int widest(final ToIntFunction<Line> width, final Predicate<Line> counts) {
        return this.lines.stream().filter(counts).mapToInt(width).max().orElse(0);
    }

    private TextList joined(
            final ToIntFunction<Line> before,
            final ToIntFunction<Line> between,
            final ToIntFunction<Line> after) {
        final TextList list = new TextList();
        for (Line line : this.lines) {
            final MutableComponent joined = Component.empty();
            joined.append(spacing(before.applyAsInt(line)));
            if (line.label != null) {
                joined.append(line.label);
            }
            joined.append(spacing(between.applyAsInt(line)));
            list.add(joined.append(line.built).append(spacing(after.applyAsInt(line))));
        }
        return list;
    }

    private void placeColumn(
            final List<Line> rows,
            final int index,
            final Font font,
            final boolean fill,
            final EnumTextAlignment alignment) {
        int length = 0;
        int width = 0;
        for (Line row : rows) {
            final String widest = this.widestValue(font, row, index);
            width = Math.max(width, font.width(row.styled(index, widest)));
            if (row.values.get(index).widest == null) {
                length = Math.max(length, widest.length());
            }
        }
        final List<String> shown = new ArrayList<>(rows.size());
        for (Line row : rows) {
            final Value value = row.values.get(index);
            // a value with room for a widest one fills that room, not the room of its neighbours
            final int filled =
                    value.widest == null ? length : this.widestValue(font, row, index).length();
            shown.add(fill ? fill(value.text, filled) : value.text);
            width = Math.max(width, font.width(row.styled(index, shown.getLast())));
        }
        // only lines that start on the left have their labels in front of the columns
        final boolean alignLabels = alignment == EnumTextAlignment.LEFT;
        int widestStart = 0;
        for (Line row : rows) {
            widestStart = Math.max(widestStart, row.startOf(index, font));
        }
        for (int i = 0; i < rows.size(); i++) {
            final Line row = rows.get(i);
            final int start = row.startOf(index, font);
            final int end = (alignLabels ? widestStart : start) + width;
            final int spare = end - start - font.width(row.styled(index, shown.get(i)));
            if (index == 0 && alignment == EnumTextAlignment.CENTER && row.label != null) {
                // a gap here would keep the value from meeting its label
                row.trailing = spare;
                row.place(index, shown.get(i), 0);
            } else {
                row.place(index, shown.get(i), row.trailing + spare);
                row.trailing = 0;
            }
            row.end = end;
        }
    }

    private String widestValue(final Font font, final Line line, final int index) {
        final Value value = line.values.get(index);
        if (value.widest == null) {
            return value.text;
        }
        final Column column = new Column(this.settings.elementName, line.name, index, value.widest);
        final String widest = OUTGROWN.getOrDefault(column, value.widest);
        if (font.width(line.styled(index, value.text)) > font.width(line.styled(index, widest))) {
            OUTGROWN.put(column, value.text);
            this.replaced.putIfAbsent(column, widest);
            return value.text;
        }
        return widest;
    }

    /** The number with leading zeros up to {@code length} characters, or any other text as is. */
    private static String fill(final String text, final int length) {
        final Matcher number = NUMBER.matcher(text);
        return number.matches() && text.length() < length
                ? number.group(1) + "0".repeat(length - text.length()) + number.group(2)
                : text;
    }

    private static Component spacing(final int width) {
        final int rest = Math.max(0, width);
        final StringBuilder spaces = new StringBuilder(SPACES);
        spaces.repeat(NARROWEST_SPACE + SPACES - 1, rest / WIDEST_SPACING);
        for (int i = 0; i < SPACES - 1; i++) {
            if ((rest >> i & 1) != 0) {
                spaces.append((char) (NARROWEST_SPACE + i));
            }
        }
        return Component.literal(spaces.toString()).withStyle(SPACING);
    }
}
