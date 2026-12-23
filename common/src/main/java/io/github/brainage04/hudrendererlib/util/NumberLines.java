package io.github.brainage04.hudrendererlib.util;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * Builds the lines of a HUD element that follows the Number Spacing setting. With spacing on, every
 * value sits at the right end of a column, which lines with the same name share.
 *
 * <pre>{@code
 * final NumberLines lines = new NumberLines(settings);
 * lines.line("speed").text("Speed: ").value(speed, "999.99").text(" m/s");
 * lines.line("counts").text("Arrows: ").value("64");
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
    private static final int MAX_SPACING = (1 << SPACES) - 1;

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

        private MutableComponent built;

        /** Where the last value placed so far ends. */
        private int end;

        private Line(final String name) {
            this.name = name;
            this.texts.add(Component.empty());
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
        final Map<String, List<Line>> tables = new HashMap<>();
        for (Line line : this.lines) {
            line.built = Component.empty();
            line.end = 0;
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
                this.placeColumn(rows, index, font, spacing == EnumNumberSpacing.FILL);
            }
        }
        final TextList list = new TextList();
        for (Line line : this.lines) {
            list.add(line.built.append(line.texts.getLast()));
        }
        return list;
    }

    private void placeColumn(
            final List<Line> rows, final int index, final Font font, final boolean fill) {
        int length = 0;
        int width = 0;
        for (Line row : rows) {
            final String widest = this.widest(font, row, index);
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
                    value.widest == null ? length : this.widest(font, row, index).length();
            shown.add(fill ? fill(value.text, filled) : value.text);
            width = Math.max(width, font.width(row.styled(index, shown.getLast())));
        }
        // lines that start on the right line up from there, whatever the width of their labels
        final boolean alignLabels =
                HudRendererLib.getTextAlignment(this.settings) != EnumTextAlignment.RIGHT;
        int widestStart = 0;
        for (Line row : rows) {
            widestStart = Math.max(widestStart, row.startOf(index, font));
        }
        for (int i = 0; i < rows.size(); i++) {
            final Line row = rows.get(i);
            final int start = row.startOf(index, font);
            final int end = (alignLabels ? widestStart : start) + width;
            final int spare = end - start - font.width(row.styled(index, shown.get(i)));
            row.place(index, shown.get(i), spare);
            row.end = end;
        }
    }

    private String widest(final Font font, final Line line, final int index) {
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
        final int spacing = Math.min(width, MAX_SPACING);
        final StringBuilder spaces = new StringBuilder(SPACES);
        for (int i = 0; i < SPACES; i++) {
            if ((spacing >> i & 1) != 0) {
                spaces.append((char) (NARROWEST_SPACE + i));
            }
        }
        return Component.literal(spaces.toString()).withStyle(SPACING);
    }
}
