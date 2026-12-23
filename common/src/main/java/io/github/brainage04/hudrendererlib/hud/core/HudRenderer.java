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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

public class HudRenderer {
    private static final int ALPHA_SHIFT = 24;

    private static final GuiRenderState UNSEEN_STATE = new GuiRenderState();
    private static @Nullable GuiGraphicsExtractor unseen;

    public static final List<ICoreHudElement<? extends ICoreSettingsContainer>>
            REGISTERED_ELEMENTS = new ArrayList<>();
    private static final Set<ICoreHudElement<?>> SKIPPED_ELEMENTS = new HashSet<>();

    /** The lines of this tick, for elements that show the same list in several frames. */
    private static final Map<TextList, WrappedList> WRAPPED = new IdentityHashMap<>();

    /**
     * What a custom element draws on. One without room draws where nothing is shown, which measures
     * it again: it may fit once its size changes.
     */
    private static GuiGraphicsExtractor visible(
            final GuiGraphicsExtractor drawContext, final CoreSettings settings) {
        if (!settings.hasNoRoom) {
            return drawContext;
        }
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
            final CoreSettingsElement element =
                    HudElementEditor.CORE_SETTINGS_ELEMENTS.get(coreSettings.elementId);
            if (element != null) {
                element.corners.left = -1;
                element.corners.top = -1;
                element.corners.right = -1;
                element.corners.bottom = -1;
            }
            return;
        }

        int elementWidth = 0;

        final int elementPadding = HudRendererLib.getPadding(coreSettings);
        final List<WrappedLine> wrappedLines =
                wrapLines(renderer, lines, HudRendererLib.getMaxWidth(coreSettings));

        final int lineHeight = renderer.lineHeight + elementPadding;
        final int elementHeight = lineHeight * wrappedLines.size() + elementPadding;

        final int posY = getPosY(coreSettings, elementHeight);

        for (WrappedLine line : wrappedLines) {
            elementWidth = Math.max(elementWidth, line.width());
        }

        final int posX = getPosX(coreSettings, elementWidth);

        final ElementCorners corners =
                setElementBounds(
                        coreSettings,
                        getCornersWithPadding(
                                posX,
                                posY,
                                posX + elementWidth,
                                posY + elementHeight,
                                coreSettings));
        if (coreSettings.hasNoRoom) {
            return;
        }
        renderBackdrop(drawContext, corners, coreSettings);

        for (int i = 0; i < wrappedLines.size(); i++) {
            final WrappedLine line = wrappedLines.get(i);
            final int linePosX = alignContentX(coreSettings, posX, elementWidth, line.width());

            drawContext.text(
                    renderer,
                    line.text(),
                    linePosX,
                    posY + (lineHeight * i),
                    HudRendererLib.getTextColour(coreSettings),
                    HudRendererLib.getTextShadows(coreSettings));
        }
    }

    private static List<WrappedLine> wrapLines(
            final Font renderer, final TextList lines, final int maxWidth) {
        final WrappedList known = WRAPPED.get(lines);
        if (known != null && known.isFor(renderer, lines, maxWidth)) {
            return known.lines;
        }

        final int wrapWidth = Math.max(1, maxWidth);
        final List<WrappedLine> wrappedLines = new ArrayList<>();

        for (Component line : lines) {
            final List<FormattedCharSequence> splitLines =
                    maxWidth > 0
                            ? renderer.split(line, wrapWidth)
                            : List.of(line.getVisualOrderText());

            if (splitLines.isEmpty()) {
                wrappedLines.add(new WrappedLine(FormattedCharSequence.EMPTY, 0));
                continue;
            }

            for (FormattedCharSequence splitLine : splitLines) {
                wrappedLines.add(new WrappedLine(splitLine, renderer.width(splitLine)));
            }
        }

        WRAPPED.put(
                lines,
                new WrappedList(
                        renderer, lines.toArray(new Component[0]), maxWidth, wrappedLines));
        return wrappedLines;
    }

    /** A new tick may bring other fonts or another language, so nothing is kept for longer. */
    public static void onEndClientTick() {
        WRAPPED.clear();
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

    public static ElementCorners setElementBounds(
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

    private record WrappedList(
            Font font, Component[] texts, int maxWidth, List<WrappedLine> lines) {
        /** Whether nobody put other texts into the list since. */
        boolean isFor(final Font renderer, final TextList list, final int width) {
            if (this.font != renderer
                    || this.maxWidth != width
                    || this.texts.length != list.size()) {
                return false;
            }
            for (int i = 0; i < this.texts.length; i++) {
                if (this.texts[i] != list.get(i)) {
                    return false;
                }
            }
            return true;
        }
    }
}
