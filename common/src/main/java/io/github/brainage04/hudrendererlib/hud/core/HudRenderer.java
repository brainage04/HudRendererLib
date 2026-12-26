package io.github.brainage04.hudrendererlib.hud.core;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import me.shedaniel.clothconfig2.gui.AbstractConfigScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

public class HudRenderer {
    /**
     * The rows of a line below its letters: {@link Font#lineHeight} is 9 and the letters of the
     * default font are 7 high. The tail of a letter like g is in the first of them.
     */
    public static final int EMPTY_ROWS = 2;

    /** {@link Font#width} counts the empty column behind the last letter. */
    public static final int EMPTY_COLUMNS = 1;

    private static final int ALPHA_SHIFT = 24;

    private static final GuiRenderState UNSEEN_STATE = new GuiRenderState();
    private static @Nullable GuiGraphicsExtractor unseen;

    public static final List<ICoreHudElement<? extends ICoreSettingsContainer>>
            REGISTERED_ELEMENTS = new ArrayList<>();
    private static final Set<ICoreHudElement<?>> SKIPPED_ELEMENTS = new HashSet<>();

    /** What each element wrapped last, so that lines that stay the same are not wrapped again. */
    private static final Map<CoreSettings, WrappedText> WRAPPED_TEXTS = new WeakHashMap<>();

    /**
     * What a custom element draws on. One without room draws where nothing is shown, which measures
     * it again: it may fit once its size changes.
     */
    private static GuiGraphicsExtractor visible(
            final GuiGraphicsExtractor drawContext, final CoreSettings settings) {
        return settings.hasNoRoom ? unseen() : drawContext;
    }

    /** An empty canvas that is never shown. */
    @ApiStatus.Internal
    public static GuiGraphicsExtractor unseen() {
        if (unseen == null) {
            unseen = new GuiGraphicsExtractor(Minecraft.getInstance(), UNSEEN_STATE, 0, 0);
        }
        UNSEEN_STATE.reset();
        return unseen;
    }

    public static void renderElement(
            final Font renderer,
            final GuiGraphicsExtractor drawContext,
            final TextList lines,
            final CoreSettings coreSettings) {
        if (lines.isEmpty()) {
            hide(coreSettings);
            return;
        }
        final List<WrappedLine> wrappedLines = wrapLines(renderer, lines, coreSettings);
        final ElementCorners box = placeLines(renderer, wrappedLines, coreSettings);
        if (!coreSettings.hasNoRoom) {
            drawWrapped(renderer, drawContext, wrappedLines, box, coreSettings);
        }
    }

    private static ElementCorners placeLines(
            final Font renderer,
            final List<WrappedLine> wrappedLines,
            final CoreSettings coreSettings) {
        int width = 0;
        for (WrappedLine line : wrappedLines) {
            width = Math.max(width, line.width());
        }
        // lines that share the width of a stack say how wide they are without it
        if (coreSettings.ownWidth > 0
                && width <= Math.max(coreSettings.ownWidth, coreSettings.stackWidth)) {
            width = coreSettings.ownWidth;
        }
        coreSettings.ownWidth = 0;
        return place(
                coreSettings,
                width + textPadding(coreSettings),
                textBoxHeight(renderer, wrappedLines.size(), coreSettings));
    }

    /** The space between the text of an element and each side of its box. */
    public static int boxPadding(final CoreSettings coreSettings) {
        return HudRendererLib.getPadding(coreSettings) * 2;
    }

    /**
     * What a box is wider than {@link Font#width} of its widest text, so that both sides have the
     * same space.
     */
    public static int textPadding(final CoreSettings coreSettings) {
        return boxPadding(coreSettings) * 2 - EMPTY_COLUMNS;
    }

    /**
     * The height of the box around {@code lineCount} lines of text, with as much space below the
     * letters as above them.
     */
    public static int textBoxHeight(
            final Font renderer, final int lineCount, final CoreSettings coreSettings) {
        final int padding = HudRendererLib.getPadding(coreSettings);
        return (renderer.lineHeight + padding) * lineCount
                - padding
                - EMPTY_ROWS
                + boxPadding(coreSettings) * 2;
    }

    /** The most lines of text that a box of {@code boxHeight} has room for. */
    public static int linesWithin(
            final Font renderer, final int boxHeight, final CoreSettings coreSettings) {
        final int padding = HudRendererLib.getPadding(coreSettings);
        return (boxHeight - boxPadding(coreSettings) * 2 + padding + EMPTY_ROWS)
                / (renderer.lineHeight + padding);
    }

    /** Draws lines and their backdrop in a box from {@link #place}. */
    public static void drawLines(
            final Font renderer,
            final GuiGraphicsExtractor drawContext,
            final TextList lines,
            final ElementCorners box,
            final CoreSettings coreSettings) {
        drawWrapped(
                renderer, drawContext, wrapLines(renderer, lines, coreSettings), box, coreSettings);
    }

    private static void drawWrapped(
            final Font renderer,
            final GuiGraphicsExtractor drawContext,
            final List<WrappedLine> wrappedLines,
            final ElementCorners box,
            final CoreSettings coreSettings) {
        renderBackdrop(drawContext, box, coreSettings);
        final int padding = HudRendererLib.getPadding(coreSettings);
        int posY = box.top + boxPadding(coreSettings);
        for (WrappedLine line : wrappedLines) {
            drawText(
                    drawContext,
                    renderer,
                    line.text(),
                    alignContentX(
                            coreSettings,
                            box.left + boxPadding(coreSettings),
                            box.right - box.left - textPadding(coreSettings),
                            line.width()),
                    posY,
                    HudRendererLib.getTextColour(coreSettings),
                    coreSettings);
            posY += renderer.lineHeight + padding;
        }
    }

    /**
     * Where the element's box is in this frame. A custom element calls this once in every frame,
     * and draws in the box that it returns. That box can be wider than {@code width}, because
     * elements above each other in a stack are equally wide, and it is lower than {@code height}
     * when the element allows it ({@link ICoreHudElement#heightWithin}).
     *
     * @param width the width of the box, with the space around its content
     * @param height the height of the box when it shows everything
     */
    public static ElementCorners place(
            final CoreSettings coreSettings, final int width, final int height) {
        final CoreSettingsElement element =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(coreSettings.elementId);
        if (element == null) {
            return keepBounds(coreSettings, new ElementCorners(0, 0, width, height));
        }
        final LinkedLayout.Node node = element.node;
        if (node.show(width, height)) {
            VanillaHud.arrange();
        }
        if (node.isLeftOut()) {
            element.corners = new ElementCorners();
            // off the screen, for an element that has begun to draw
            return new ElementCorners(-width, -height, 0, 0);
        }
        element.corners =
                new ElementCorners(
                        node.left() + coreSettings.shiftX,
                        node.top() + coreSettings.shiftY,
                        node.right() + coreSettings.shiftX,
                        node.bottom() + coreSettings.shiftY);
        return element.corners;
    }

    /**
     * For an element that grows from its place into the free room around it: says where it is
     * drawn. The others keep their places, so it has to stay clear of them itself.
     */
    public static void setGrownBounds(final CoreSettings coreSettings, final ElementCorners box) {
        keepBounds(coreSettings, box);
    }

    /** Whether both elements are drawn above each other in one stack. */
    public static boolean areStacked(final CoreSettings first, final CoreSettings second) {
        final CoreSettingsElement element =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(first.elementId);
        final CoreSettingsElement other =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(second.elementId);
        return element != null
                && other != null
                && element.node.isDrawn()
                && other.node.isDrawn()
                && element.node.column() == other.node.column();
    }

    /** Says that the element has nothing to show in this frame, which closes its gap. */
    public static void hide(final CoreSettings coreSettings) {
        final CoreSettingsElement element =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(coreSettings.elementId);
        if (element != null) {
            element.corners = new ElementCorners();
            if (element.node.hide()) {
                VanillaHud.arrange();
            }
        }
    }

    /** Draws text in the element's text style. {@link #renderBackdrop} belongs to it. */
    public static void drawText(
            final GuiGraphicsExtractor drawContext,
            final Font renderer,
            final FormattedCharSequence text,
            final int x,
            final int y,
            final int colour,
            final CoreSettings coreSettings) {
        final boolean hasShadow = HudRendererLib.getTextShadows(coreSettings);
        if (!hasShadow) {
            TextOutline.draw(drawContext, renderer, text, x, y, colour);
        }
        drawContext.text(renderer, text, x, y, colour, hasShadow);
    }

    public static int widestText(final CoreSettings coreSettings) {
        final int screenWidth =
                Math.max(
                        1,
                        getScaledWidth()
                                - Math.max(0, ConfigUtils.getConfig().screenMargin) * 2
                                - textPadding(coreSettings));
        final int maxWidth = HudRendererLib.getMaxWidth(coreSettings);
        return maxWidth > 0 ? Math.min(maxWidth, screenWidth) : screenWidth;
    }

    private static List<WrappedLine> wrapLines(
            final Font renderer, final TextList lines, final CoreSettings coreSettings) {
        final int widest = widestText(coreSettings);
        final boolean hasMaxWidth = HudRendererLib.getMaxWidth(coreSettings) > 0;
        int textWidth = 0;
        for (int i = 0; i < lines.size(); i++) {
            textWidth += renderer.width(lines.get(i));
        }
        final WrappedText last = WRAPPED_TEXTS.get(coreSettings);
        if (last != null
                && last.widest == widest
                && last.hasMaxWidth == hasMaxWidth
                && last.textWidth == textWidth
                && last.lines.equals(lines)) {
            return last.wrappedLines;
        }
        final List<WrappedLine> wrappedLines = new ArrayList<>();

        for (Component line : lines) {
            if (!hasMaxWidth) {
                final FormattedCharSequence text = line.getVisualOrderText();
                final int width = renderer.width(text);
                if (width <= widest) {
                    wrappedLines.add(new WrappedLine(text, width));
                    continue;
                }
            }
            final List<FormattedCharSequence> splitLines = renderer.split(line, widest);

            if (splitLines.isEmpty()) {
                wrappedLines.add(new WrappedLine(FormattedCharSequence.EMPTY, 0));
                continue;
            }

            for (FormattedCharSequence splitLine : splitLines) {
                wrappedLines.add(new WrappedLine(splitLine, renderer.width(splitLine)));
            }
        }

        WRAPPED_TEXTS.put(
                coreSettings,
                new WrappedText(List.copyOf(lines), widest, hasMaxWidth, textWidth, wrappedLines));
        return wrappedLines;
    }

    public static int getXOffset(final CoreSettings coreSettings, final int elementWidth) {
        final int elementPadding = HudRendererLib.getPadding(coreSettings);

        return switch (coreSettings.elementAnchor) {
            case TOP_RIGHT, RIGHT, BOTTOM_RIGHT ->
                    getScaledWidth() - elementWidth - elementPadding * 2;
            case TOP, CENTER, BOTTOM -> Math.floorDiv(getScaledWidth() - elementWidth, 2);
            default -> elementPadding * 2;
        };
    }

    public static int getXOffsetNoPadding(
            final EnumElementAnchor elementAnchor, final int elementWidth) {
        return switch (elementAnchor) {
            case TOP_RIGHT, RIGHT, BOTTOM_RIGHT -> getScaledWidth() - elementWidth;
            case TOP, CENTER, BOTTOM -> Math.floorDiv(getScaledWidth() - elementWidth, 2);
            default -> 0;
        };
    }

    public static int getPosX(final CoreSettings coreSettings, final int elementWidth) {
        return coreSettings.x + coreSettings.shiftX + getXOffset(coreSettings, elementWidth);
    }

    public static int getYOffset(final CoreSettings coreSettings, final int elementHeight) {
        final int elementPadding = HudRendererLib.getPadding(coreSettings);

        return switch (coreSettings.elementAnchor) {
            case BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT -> getScaledHeight() - elementHeight;
            case LEFT, CENTER, RIGHT ->
                    Math.floorDiv(getScaledHeight() - elementHeight, 2) + elementPadding;
            default -> elementPadding * 2;
        };
    }

    public static int getYOffsetNoPadding(
            final EnumElementAnchor elementAnchor, final int elementHeight) {
        return switch (elementAnchor) {
            case BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT -> getScaledHeight() - elementHeight;
            case LEFT, CENTER, RIGHT -> Math.floorDiv(getScaledHeight() - elementHeight, 2);
            default -> 0;
        };
    }

    public static int getPosY(final CoreSettings coreSettings, final int elementHeight) {
        return coreSettings.y + coreSettings.shiftY + getYOffset(coreSettings, elementHeight);
    }

    /** Draws an element, but not behind a settings screen, whose text it would run into. */
    public static void extract(
            final ICoreHudElement<?> element,
            final GuiGraphicsExtractor graphics,
            final DeltaTracker deltaTracker) {
        if (!(Minecraft.getInstance().gui.screen() instanceof AbstractConfigScreen)) {
            final CoreSettings settings = usableSettings(element);
            if (settings != null) {
                settings.extractedFrame = VanillaHud.frame();
            }
            element.extractRenderState(graphics, deltaTracker);
        }
    }

    static CoreSettings usableSettings(
            final ICoreHudElement<? extends ICoreSettingsContainer> coreHudElement) {
        final ICoreSettingsContainer config = coreHudElement.getElementConfig();
        final CoreSettings settings = config == null ? null : config.getCoreSettings();
        if (settings == null) {
            warnSkipped(coreHudElement);
            return null;
        }
        if (settings.elementId == CoreSettingsIdAssigner.INVALID_ID) {
            throw new IllegalStateException(
                    settings.getClass().getName()
                            + " needs a constructor without parameters, which Gson calls when it"
                            + " loads the config");
        }
        if (!settings.isComplete()) {
            warnSkipped(coreHudElement);
            return null;
        }
        return settings;
    }

    private static void warnSkipped(final ICoreHudElement<?> coreHudElement) {
        if (SKIPPED_ELEMENTS.add(coreHudElement)) {
            HudRendererLib.LOGGER.warn(
                    "HUD element {} is not drawn, because some of its settings are missing. Config files that could not be repaired: {}",
                    coreHudElement.getClass().getName(),
                    ConfigUtils.unrepairedConfigs());
        }
    }

    public static void render(
            final GuiGraphicsExtractor drawContext,
            final DeltaTracker tickCounter,
            final ICoreHudElement<? extends ICoreSettingsContainer> coreHudElement) {
        final CoreSettings settings = usableSettings(coreHudElement);
        if (settings == null || !settings.enabled) {
            return;
        }
        if (coreHudElement instanceof IBasicCoreHudElement<?> basicHudElement) {
            renderElement(
                    Minecraft.getInstance().font,
                    drawContext,
                    basicHudElement.getLines(),
                    settings);
        } else {
            coreHudElement.render(visible(drawContext, settings), tickCounter);
        }
    }

    /** Where content narrower than its element starts, by the element's text alignment. */
    public static int alignContentX(
            final CoreSettings coreSettings,
            final int elementX,
            final int elementWidth,
            final int contentWidth) {
        return switch (HudRendererLib.getTextAlignment(coreSettings)) {
            case AUTOMATIC, EDGES, LEFT -> elementX;
            case CENTER -> elementX + (elementWidth - contentWidth) / 2;
            case RIGHT -> elementX + elementWidth - contentWidth;
        };
    }

    public static ElementCorners setElementBounds(
            final CoreSettings coreSettings,
            final int left,
            final int top,
            final int right,
            final int bottom) {
        return setElementBounds(coreSettings, new ElementCorners(left, top, right, bottom));
    }

    /**
     * For an element that finds its own place, for example with {@link #getPosX}. It cannot be
     * linked to others: {@link #place} is for one that can.
     */
    public static ElementCorners setElementBounds(
            final CoreSettings coreSettings, final ElementCorners corners) {
        final CoreSettingsElement element =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(coreSettings.elementId);
        if (element != null) {
            element.node.showAt(
                    corners.left - coreSettings.shiftX,
                    corners.top - coreSettings.shiftY,
                    corners.right - corners.left,
                    corners.bottom - corners.top);
        }
        return keepBounds(coreSettings, corners);
    }

    private static ElementCorners keepBounds(
            final CoreSettings coreSettings, final ElementCorners corners) {
        final CoreSettingsElement coreSettingsElement =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(coreSettings.elementId);
        if (coreSettingsElement == null) {
            HudRendererLib.LOGGER.error(
                    "Core settings element with element ID {} in HudElementEditor.CORE_SETTINGS_ELEMENTS does not exist - this shouldn't happen!",
                    coreSettings.elementId);
        } else {
            coreSettingsElement.corners = corners;
        }
        return corners;
    }

    public static void renderBackdrop(
            final GuiGraphicsExtractor drawContext,
            final ElementCorners corners,
            final CoreSettings coreSettings) {
        final int backdropOpacity = HudRendererLib.getOpacity(coreSettings);
        if (backdropOpacity > 0) {
            drawContext.fill(
                    corners.left,
                    corners.top,
                    corners.right,
                    corners.bottom,
                    backdropOpacity << ALPHA_SHIFT);
        }
    }

    public static ElementCorners getCornersWithPadding(
            final int left,
            final int top,
            final int right,
            final int bottom,
            final CoreSettings coreSettings) {
        final int elementPadding = HudRendererLib.getPadding(coreSettings);

        return new PaddedElementCorners(
                left - elementPadding * 2,
                top - elementPadding * 2,
                right + elementPadding * 2,
                bottom);
    }

    static int getEditorPosX(final CoreSettings settings, final ElementCorners corners) {
        final int width = corners.right - corners.left;
        return corners instanceof PaddedElementCorners
                ? settings.x + getXOffsetNoPadding(settings.elementAnchor, width)
                : getPosX(settings, width);
    }

    static int getEditorPosY(final CoreSettings settings, final ElementCorners corners) {
        int y = getPosY(settings, corners.bottom - corners.top);
        if (corners instanceof PaddedElementCorners) {
            final int padding = HudRendererLib.getPadding(settings);
            y -=
                    switch (settings.elementAnchor) {
                        case TOP_LEFT, TOP, TOP_RIGHT -> padding * 2;
                        case LEFT, CENTER, RIGHT -> padding;
                        default -> 0;
                    };
        }
        return y;
    }

    // Keep the padding contract with the bounds, not the element interface: custom renderers can
    // use the same padded bounds as IBasicCoreHudElement, and can extend them before registration.
    private static final class PaddedElementCorners extends ElementCorners {
        private PaddedElementCorners(
                final int left, final int top, final int right, final int bottom) {
            super(left, top, right, bottom);
        }
    }

    public static int getScaledWidth() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    public static int getScaledHeight() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    private record WrappedLine(FormattedCharSequence text, int width) {}

    /** The width of the text also changes when a resource pack brings another font. */
    private record WrappedText(
            List<Component> lines,
            int widest,
            boolean hasMaxWidth,
            int textWidth,
            List<WrappedLine> wrappedLines) {}
}
