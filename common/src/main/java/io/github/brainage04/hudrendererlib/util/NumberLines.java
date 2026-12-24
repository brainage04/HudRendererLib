package io.github.brainage04.hudrendererlib.util;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import io.github.brainage04.hudrendererlib.config.overrides.custom.LineSettings;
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
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Builds the lines of a HUD element that follows the Number Spacing and Text Alignment settings.
 * With spacing on, a line keeps the width of its widest values, with the spare room outside its
 * text. Text Alignment places the label of a line and everything after it, so an element has to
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

    /** The least space between a label and its value at the edges, one of them in the label. */
    public static final int EDGE_GAP_SPACES = 3;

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

    /** The widest value so far of each value that outgrew its {@code widest}. */
    private static final Map<Column, String> OUTGROWN = new HashMap<>();

    private record Value(String text, @Nullable String widest, Style style) {}

    public static final class Line {
        private final String name;
        private final List<Value> values = new ArrayList<>();

        /** The text before each value, then the text after the last one. */
        private final List<MutableComponent> texts = new ArrayList<>();

        private Style style = Style.EMPTY;

        private @Nullable Component label;
        private @Nullable String widestLabel;

        /** Everything after the label. */
        private MutableComponent built;

        private boolean showsLabel = true;

        /** The spaces behind the label, or 0 for what the text alignment gives. */
        private int gap;

        private int leastGap = EDGE_GAP_SPACES;

        /** How much wider the line is with its widest values. */
        private int room;

        private Line(final String name) {
            this.name = name;
            this.texts.add(Component.empty());
        }

        /**
         * The name of what follows it with a space at its end, such as {@code "Speed: "}. A line
         * can do without one.
         */
        public Line label(final String text) {
            return this.label(Component.literal(text).withStyle(this.style));
        }

        public Line label(final Component text) {
            this.label = text;
            return this;
        }

        /** A label that often changes its width: its line always has room for {@code widest}. */
        public Line label(final String text, final String widest) {
            this.widestLabel = widest;
            return this.label(text);
        }

        /**
         * The spaces that this line needs behind its label at the edges, one of them in the label.
         * Less than {@link #EDGE_GAP_SPACES} keeps an element narrow whose widest line this is.
         */
        public Line leastGap(final int spaces) {
            this.leastGap = spaces;
            return this;
        }

        /** The label, unless the player hides the names of these lines. */
        private @Nullable Component name() {
            return this.showsLabel ? this.label : null;
        }

        private int labelWidth(final Font font) {
            return this.name() == null ? 0 : font.width(this.name());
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

        /** A value that seldom changes its width, so its line only has room for what it is now. */
        public Line value(final String value) {
            return this.add(value, null);
        }

        /**
         * A value that often changes its width: its line always has room for {@code widest}, and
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
     * @param name the same for lines whose numbers get leading zeros up to one length
     */
    public Line line(final String name) {
        final Line line = new Line(name);
        this.lines.add(line);
        return line;
    }

    public int size() {
        return this.lines.size();
    }

    /** Drops the lines from {@code size} on, so that the others have no room for their values. */
    public void truncate(final int size) {
        this.lines.subList(size, this.lines.size()).clear();
        OUTGROWN.putAll(this.replaced);
        this.replaced.clear();
    }

    /** The width of the lines, so that several elements can share the largest of theirs. */
    public int width() {
        final Font font = Minecraft.getInstance().font;
        this.join(font);
        return this.width(font, HudRendererLib.getTextAlignment(this.settings));
    }

    /** Builds the lines of an element that is all text, as wide as its stack. */
    public TextList build() {
        return this.build(this.settings.stackWidth);
    }

    /** Builds lines that are at least {@code leastWidth} wide. */
    public TextList build(final int leastWidth) {
        final Font font = Minecraft.getInstance().font;
        this.join(font);
        final EnumTextAlignment alignment = HudRendererLib.getTextAlignment(this.settings);
        final int ownWidth = this.width(font, alignment);
        this.settings.ownWidth = ownWidth;
        final int width =
                this.limit(Math.max(leastWidth, ownWidth));
        final TextList list = new TextList();
        // every line takes the whole width, so the renderer has nothing left to align or to round
        for (Line line : this.lines) {
            final int gap = line.gap == 0 ? 0 : font.width(" ") * (line.gap - 1);
            final int spare = width - line.labelWidth(font) - gap - font.width(line.built);
            final int before =
                    switch (alignment) {
                        case AUTOMATIC, EDGES, LEFT -> 0;
                        case CENTER -> spare / 2;
                        case RIGHT -> spare;
                    };
            final boolean apart =
                    alignment == EnumTextAlignment.EDGES && line.name() != null && line.gap == 0;
            final MutableComponent joined = Component.empty().append(spacing(before));
            if (line.name() != null) {
                joined.append(line.name());
            }
            list.add(
                    joined.append(spacing(apart ? spare : gap))
                            .append(line.built)
                            .append(spacing(apart ? 0 : spare - before)));
        }
        return list;
    }

    private void join(final Font font) {
        final EnumNumberSpacing spacing = HudRendererLib.getNumberSpacing(this.settings);
        if (spacing != EnumNumberSpacing.OFF) {
            // a later line can outgrow the room that it shares with an earlier one
            for (Line line : this.lines) {
                for (int i = 0; i < line.values.size(); i++) {
                    this.widestValue(font, line, i);
                }
            }
        }
        for (Line line : this.lines) {
            this.join(line, font, spacing);
        }
    }

    private void join(final Line line, final Font font, final EnumNumberSpacing spacing) {
        final LineSettings lineSettings = this.settings.elementOverrides.lines();
        line.built = Component.empty();
        line.room = 0;
        line.showsLabel = lineSettings.showsName(line.name);
        line.gap = line.name() == null ? 0 : lineSettings.gap(line.name);
        if (spacing != EnumNumberSpacing.OFF && line.widestLabel != null && line.showsLabel) {
            line.room = Math.max(0, font.width(line.widestLabel) - line.labelWidth(font));
        }
        for (int i = 0; i < line.values.size(); i++) {
            final Value value = line.values.get(i);
            String shown = value.text;
            if (spacing == EnumNumberSpacing.FILL) {
                shown = fill(shown, this.filledLength(font, line, i));
            }
            line.built.append(line.texts.get(i)).append(line.styled(i, shown));
            if (spacing != EnumNumberSpacing.OFF) {
                final String widest = this.widestValue(font, line, i);
                line.room +=
                        Math.max(
                                0,
                                font.width(line.styled(i, widest))
                                        - font.width(line.styled(i, shown)));
            }
        }
        line.built.append(line.texts.getLast());
    }

    /**
     * The width of the line that needs the most room. The renderer wraps lines at the maximum
     * width, and spacing must not push a line past it.
     */
    private int width(final Font font, final EnumTextAlignment alignment) {
        final boolean atEdges = alignment == EnumTextAlignment.EDGES;
        int width = 0;
        for (Line line : this.lines) {
            final int spaces =
                    line.gap > 0 || !atEdges || line.name() == null ? line.gap : line.leastGap;
            final int ownGap = font.width(" ") * Math.max(0, spaces - 1);
            width =
                    Math.max(
                            width,
                            line.labelWidth(font) + ownGap + font.width(line.built) + line.room);
        }
        return this.limit(width);
    }

    private int limit(final int width) {
        final int maxWidth = HudRendererLib.getMaxWidth(this.settings);
        return maxWidth > 0 ? Math.min(width, maxWidth) : width;
    }

    private int filledLength(final Font font, final Line line, final int index) {
        if (line.values.get(index).widest != null) {
            return this.widestValue(font, line, index).length();
        }
        int length = 0;
        for (Line other : this.lines) {
            if (other.name.equals(line.name)
                    && other.values.size() > index
                    && other.values.get(index).widest == null) {
                length = Math.max(length, other.values.get(index).text.length());
            }
        }
        return length;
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
    public static String fill(final String text, final int length) {
        final Matcher number = NUMBER.matcher(text);
        return number.matches() && text.length() < length
                ? number.group(1) + "0".repeat(length - text.length()) + number.group(2)
                : text;
    }

    /** Text that is {@code width} pixels wide and draws nothing. */
    @ApiStatus.Internal
    public static Component spacing(final int width) {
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
