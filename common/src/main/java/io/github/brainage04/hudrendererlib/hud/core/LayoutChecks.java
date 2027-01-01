package io.github.brainage04.hudrendererlib.hud.core;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

/**
 * Lists what overlaps, overflows or leaves the window, in GUI units. Only tests call it: it draws
 * the HUD or the screen once more where nothing is shown, so a frame of the game does no work for
 * it.
 */
public final class LayoutChecks {
    private static final int NO_MOUSE = -1;

    record Box(String name, int left, int top, int right, int bottom) {
        boolean overlaps(final Box other) {
            return this.left < other.right
                    && other.left < this.right
                    && this.top < other.bottom
                    && other.top < this.bottom;
        }

        boolean holds(final Box other) {
            return other.left >= this.left
                    && other.top >= this.top
                    && other.right <= this.right
                    && other.bottom <= this.bottom;
        }

        @Override
        public String toString() {
            return "%s [%d,%d to %d,%d]"
                    .formatted(this.name, this.left, this.top, this.right, this.bottom);
        }
    }

    private LayoutChecks() {}

    /**
     * Checks the elements that are shown against each other, the window, their own texts and what
     * the game drew in the last frame.
     *
     * @param ignored the names of elements that others may cover
     */
    public static List<String> hudFaults(final String... ignored) {
        final List<String> faults = new ArrayList<>();
        final List<Box> boxes = new ArrayList<>();
        final Box window = window();
        for (ICoreHudElement<?> element : HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = HudRenderer.usableSettings(element);
            if (settings == null
                    || !settings.enabled
                    || settings.extractedFrame != VanillaHud.frame()
                    || List.of(ignored).contains(settings.elementName)) {
                continue;
            }
            final CoreSettingsElement drawn =
                    HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId);
            final List<Box> texts =
                    texts(graphics -> element.extractRenderState(graphics, DeltaTracker.ZERO));
            if (drawn == null || settings.hasNoRoom) {
                continue;
            }
            final ElementCorners corners = drawn.corners;
            if (corners.right <= corners.left || corners.bottom <= corners.top) {
                continue;
            }
            final Box box =
                    new Box(
                            settings.elementName,
                            corners.left,
                            corners.top,
                            corners.right,
                            corners.bottom);
            checkInside(window, box, faults);
            checkTexts(box, texts, faults);
            boxes.add(box);
        }
        checkOverlaps(boxes, faults);
        final List<Box> vanilla = new ArrayList<>();
        VanillaHud.collectShown(vanilla);
        for (Box box : boxes) {
            for (Box other : vanilla) {
                if (box.overlaps(other)) {
                    faults.add(box + " overlaps " + other);
                }
            }
        }
        return faults;
    }

    /** Checks the texts of a screen against the window, its buttons and the rows of its lists. */
    public static List<String> screenFaults(final Screen screen) {
        final List<String> faults = new ArrayList<>();
        final Box window = window();
        for (Box text :
                texts(
                        graphics ->
                                screen.extractRenderStateWithTooltipAndSubtitles(
                                        graphics, NO_MOUSE, NO_MOUSE, 1))) {
            checkInside(window, text, faults);
        }
        checkParts(screen, faults);
        return faults;
    }

    private static void checkParts(final ContainerEventHandler parent, final List<String> faults) {
        for (GuiEventListener child : parent.children()) {
            if (child instanceof ObjectSelectionList.Entry<?> row) {
                checkTexts(
                        new Box(
                                "a row",
                                row.getContentX(),
                                row.getContentY(),
                                row.getContentRight(),
                                row.getContentBottom()),
                        texts(
                                graphics ->
                                        row.extractContent(graphics, NO_MOUSE, NO_MOUSE, false, 1)),
                        faults);
            } else if (child instanceof AbstractButton button && button.visible) {
                final Box box =
                        new Box(
                                "a button",
                                button.getX(),
                                button.getY(),
                                button.getRight(),
                                button.getBottom());
                checkInside(window(), box, faults);
                checkTexts(
                        box,
                        texts(
                                graphics ->
                                        button.extractRenderState(graphics, NO_MOUSE, NO_MOUSE, 1)),
                        faults);
            } else if (child instanceof ContainerEventHandler container) {
                checkParts(container, faults);
            }
        }
    }

    private static Box window() {
        return new Box(
                "the window", 0, 0, HudRenderer.getScaledWidth(), HudRenderer.getScaledHeight());
    }

    private static void checkInside(
            final Box container, final Box content, final List<String> faults) {
        if (!container.holds(content)) {
            faults.add(content + " leaves " + container);
        }
    }

    private static void checkTexts(
            final Box container, final List<Box> texts, final List<String> faults) {
        for (Box text : texts) {
            checkInside(container, text, faults);
        }
        checkOverlaps(texts, faults);
    }

    private static void checkOverlaps(final List<Box> boxes, final List<String> faults) {
        for (int i = 0; i < boxes.size(); i++) {
            for (Box other : boxes.subList(i + 1, boxes.size())) {
                if (boxes.get(i).overlaps(other)) {
                    faults.add(boxes.get(i) + " overlaps " + other);
                }
            }
        }
    }

    private static List<Box> texts(final Consumer<GuiGraphicsExtractor> draw) {
        final GuiRenderState state = new GuiRenderState();
        draw.accept(new GuiGraphicsExtractor(Minecraft.getInstance(), state, NO_MOUSE, NO_MOUSE));
        final List<Box> texts = new ArrayList<>();
        state.forEachText(
                drawn -> {
                    final IMeasuredText text = (IMeasuredText) (Object) drawn;
                    if (!text.hudrendererlib$isOutline() && !text.hudrendererlib$text().isBlank()) {
                        final ScreenRectangle letters = text.hudrendererlib$letters();
                        texts.add(
                                new Box(
                                        "\"" + text.hudrendererlib$text() + "\"",
                                        letters.left(),
                                        letters.top(),
                                        letters.right(),
                                        letters.bottom()));
                    }
                });
        return texts;
    }
}
