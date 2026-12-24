package io.github.brainage04.hudrendererlib.hud.core;

import static io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner.INVALID_ID;
import static io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.joml.Vector2i;

public class HudElementEditor extends Screen {
    private static final int BUTTON_GAP = 4;
    private static final int BUTTON_BOTTOM_OFFSET = 40;
    public static final int TOOLTIP_TEXT_WIDTH = 170;

    /**
     * A tooltip's frame shows 4 pixels around its text: TooltipRenderUtil.java:12-17 (26.3) draws
     * it 12 wide, and the outer 8 of its sprite are transparent. This keeps 2 more free.
     */
    private static final int TOOLTIP_MARGIN = 6;

    /** Added to the 3 pixels that the game leaves beside the text of a tooltip. */
    private static final int TOOLTIP_SIDE_PADDING = 3;

    private static final int PLACE_STEP = 8;
    private static final int SHIFT_STEP_MULTIPLIER = 10;
    private static final int CONTROL_STEP_MULTIPLIER = 5;
    private static final int HIGHLIGHT_COLOUR = 0x7fffffff;
    public static final Map<Integer, CoreSettingsElement> CORE_SETTINGS_ELEMENTS = new HashMap<>();

    /** The same elements, to go through without an iterator in every frame. */
    static final List<CoreSettingsElement> ELEMENTS = new ArrayList<>();

    static {
        populateCoreSettingsElements();
    }

    public int selectedElementIndex = INVALID_ID;

    public double selectedElementX = -1;
    public double selectedElementY = -1;

    public double selectedMouseX = -1;
    public double selectedMouseY = -1;

    public int highlightedElementIndex = INVALID_ID;

    private Integer previousMenuBackgroundBlurriness;
    private List<Placement> unsavedPlacements = List.of();

    public HudElementEditor() {
        super(Component.literal("HUD Element Editor"));

        populateCoreSettingsElements();
    }

    public static void populateCoreSettingsElements() {
        CORE_SETTINGS_ELEMENTS.clear();
        ELEMENTS.clear();

        for (ICoreHudElement<? extends ICoreSettingsContainer> coreHudElement :
                HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = HudRenderer.usableSettings(coreHudElement);
            if (settings == null) {
                continue;
            }
            settings.listsNamesAndValues = coreHudElement.listsNamesAndValues();
            settings.placesItself = coreHudElement.placesItself();
            settings.movesAsRow = coreHudElement.movesAsRow();
            settings.leaveOutOrder = coreHudElement.leaveOutOrder();
            final CoreSettingsElement element =
                    new CoreSettingsElement(new ElementCorners(), settings);
            CORE_SETTINGS_ELEMENTS.put(settings.elementId, element);
            ELEMENTS.add(element);
        }
    }

    public static boolean mouseInRect(
            final int x1,
            final int y1,
            final int x2,
            final int y2,
            final double mouseX,
            final double mouseY) {
        return (x1 <= mouseX && mouseX <= x2 && y1 <= mouseY && mouseY <= y2);
    }

    public void disableBlur() {
        final OptionInstance<Integer> menuBackgroundBlurriness =
                Minecraft.getInstance().options.menuBackgroundBlurriness();
        if (this.previousMenuBackgroundBlurriness == null) {
            this.previousMenuBackgroundBlurriness = menuBackgroundBlurriness.get();
        }
        menuBackgroundBlurriness.set(0);
    }

    public void revertBlur() {
        if (this.previousMenuBackgroundBlurriness != null) {
            Minecraft.getInstance()
                    .options
                    .menuBackgroundBlurriness()
                    .set(this.previousMenuBackgroundBlurriness);
            this.previousMenuBackgroundBlurriness = null;
        }
    }

    public int mouseInElement(final double mouseX, final double mouseY) {
        for (int i : CORE_SETTINGS_ELEMENTS.keySet()) {
            final CoreSettingsElement element = CORE_SETTINGS_ELEMENTS.get(i);
            final ElementCorners corners = element.corners;
            if (!element.coreSettings.enabled || corners.right <= corners.left) {
                continue;
            }

            if (mouseInRect(
                    corners.left, corners.top, corners.right, corners.bottom, mouseX, mouseY)) {
                return i;
            }
        }

        return INVALID_ID;
    }

    public final Button button1 =
            Button.builder(Component.literal("Undo & Close"), button -> this.closeWithoutSaving())
                    .tooltip(
                            Tooltip.create(
                                    Component.literal(
                                            "Reverts the current positions to what they were before and closes the screen.")))
                    .build();
    public final Button button2 =
            Button.builder(Component.literal("Save & Close"), button -> this.onClose())
                    .tooltip(
                            Tooltip.create(
                                    Component.literal(
                                            "Saves the current positions and closes the screen.")))
                    .build();

    public final Button helpButton = Button.builder(Component.literal("Help"), _ -> {}).build();

    public void updateElementPosition(final int deltaX, final int deltaY) {
        final CoreSettingsElement coreSettingsElement =
                CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex);
        final ElementCorners corners = coreSettingsElement.corners;
        final CoreSettings coreSettings = coreSettingsElement.coreSettings;
        final int elementWidth = corners.right - corners.left;
        final int elementHeight = corners.bottom - corners.top;

        final int minX =
                switch (coreSettings.elementAnchor) {
                    case TOP_RIGHT, RIGHT, BOTTOM_RIGHT ->
                            getConfig().screenMargin
                                    - (HudRenderer.getScaledWidth() - elementWidth);
                    case TOP, CENTER, BOTTOM ->
                            getConfig().screenMargin
                                    - Math.floorDiv(HudRenderer.getScaledWidth() - elementWidth, 2);
                    default -> getConfig().screenMargin;
                };
        final int minY =
                switch (coreSettings.elementAnchor) {
                    case BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT ->
                            getConfig().screenMargin
                                    - (HudRenderer.getScaledHeight() - elementHeight);
                    case LEFT, CENTER, RIGHT ->
                            getConfig().screenMargin
                                    - Math.floorDiv(
                                            HudRenderer.getScaledHeight() - elementHeight, 2);
                    default -> getConfig().screenMargin;
                };

        coreSettings.x =
                (int)
                        (Mth.clamp(
                                this.selectedElementX - deltaX,
                                minX,
                                minX
                                        + HudRenderer.getScaledWidth()
                                        - elementWidth
                                        - getConfig().screenMargin * 2));
        coreSettings.y =
                (int)
                        (Mth.clamp(
                                this.selectedElementY - deltaY,
                                minY,
                                minY
                                        + HudRenderer.getScaledHeight()
                                        - elementHeight
                                        - getConfig().screenMargin * 2));
    }

    @Override
    protected void init() {
        this.disableBlur();
        // init() runs again on every resize and GUI scale change, so place the buttons here.
        final int textPadding = (Button.DEFAULT_HEIGHT - this.font.lineHeight + 1) / 2;
        final int textWidth =
                Math.max(
                        this.font.width(this.button1.getMessage()),
                        this.font.width(this.button2.getMessage()));
        final int buttonWidth =
                Math.min(textWidth + textPadding * 2, (this.width - BUTTON_GAP) / 2);
        final int width = buttonWidth * 2 + BUTTON_GAP;
        final int left = (this.width - width) / 2;
        final int helpY = this.height - BUTTON_BOTTOM_OFFSET;
        final int closeY = helpY - BUTTON_GAP - Button.DEFAULT_HEIGHT;
        this.button1.setRectangle(buttonWidth, Button.DEFAULT_HEIGHT, left, closeY);
        this.button2.setRectangle(
                buttonWidth, Button.DEFAULT_HEIGHT, left + buttonWidth + BUTTON_GAP, closeY);
        this.helpButton.setRectangle(width, Button.DEFAULT_HEIGHT, left, helpY);
        this.addRenderableWidget(this.button1);
        this.addRenderableWidget(this.button2);
        this.addRenderableWidget(this.helpButton);
    }

    @Override
    public void added() {
        this.unsavedPlacements =
                CORE_SETTINGS_ELEMENTS.values().stream()
                        .map(element -> new Placement(element.coreSettings))
                        .toList();
        // Undo reloads the configs, which gives every element a new ID, so when another screen
        // returns to this editor its old selection would point at no element.
        this.selectedElementIndex = INVALID_ID;
        this.highlightedElementIndex = INVALID_ID;
        super.added();
    }

    @Override
    public void onClose() {
        ConfigUtils.saveConfigClasses();
        this.unsavedPlacements = List.of();
        this.revertBlur();
        super.onClose();
    }

    @Override
    public void removed() {
        this.unsavedPlacements.forEach(Placement::restore);
        this.unsavedPlacements = List.of();
        this.revertBlur();
        super.removed();
    }

    public void closeWithoutSaving() {
        ConfigUtils.loadConfigClasses();
        this.unsavedPlacements = List.of();
        this.revertBlur();
        super.onClose();
    }

    private record Placement(CoreSettings settings, int x, int y, EnumElementAnchor anchor) {
        private Placement(final CoreSettings settings) {
            this(settings, settings.x, settings.y, settings.elementAnchor);
        }

        private void restore() {
            this.settings.x = this.x;
            this.settings.y = this.y;
            this.settings.elementAnchor = this.anchor;
        }
    }

    @Override
    public boolean keyPressed(final KeyEvent event) {
        final int scancode = event.key();

        if (event.isEscape() && this.shouldCloseOnEsc()) {
            this.closeWithoutSaving();
            return true;
        }

        if (this.selectedElementIndex != INVALID_ID) {
            final CoreSettingsElement coreSettingsElement =
                    CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex);
            final CoreSettings coreSettings = coreSettingsElement.coreSettings;

            if (scancode == InputConstants.KEY_SPACE) {
                final ElementCorners corners = coreSettingsElement.corners;

                final int beforeX = HudRenderer.getEditorPosX(coreSettings, corners);
                final int beforeY = HudRenderer.getEditorPosY(coreSettings, corners);
                final EnumElementAnchor[] anchors = EnumElementAnchor.values();
                coreSettings.elementAnchor =
                        anchors[(coreSettings.elementAnchor.ordinal() + 1) % anchors.length];
                coreSettings.x += beforeX - HudRenderer.getEditorPosX(coreSettings, corners);
                coreSettings.y += beforeY - HudRenderer.getEditorPosY(coreSettings, corners);

                this.selectedElementX = coreSettings.x;
                this.selectedElementY = coreSettings.y;
            } else {
                int xDirection = 0;
                int yDirection = 0;

                switch (scancode) {
                    case InputConstants.KEY_UP:
                        yDirection = 1;
                        break;
                    case InputConstants.KEY_DOWN:
                        yDirection = -1;
                        break;
                    case InputConstants.KEY_LEFT:
                        xDirection = 1;
                        break;
                    case InputConstants.KEY_RIGHT:
                        xDirection = -1;
                        break;
                }

                if (xDirection == 0 && yDirection == 0) {
                    return super.keyPressed(event);
                }

                // shift moves 10 times as far, control 5 times (both: 50)
                if (event.hasShiftDown()) {
                    xDirection *= SHIFT_STEP_MULTIPLIER;
                    yDirection *= SHIFT_STEP_MULTIPLIER;
                }
                if (event.hasControlDown()) {
                    xDirection *= CONTROL_STEP_MULTIPLIER;
                    yDirection *= CONTROL_STEP_MULTIPLIER;
                }

                this.selectedElementX = coreSettings.x;
                this.selectedElementY = coreSettings.y;

                this.updateElementPosition(xDirection, yDirection);
            }
            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(
            final GuiGraphicsExtractor context,
            final int mouseX,
            final int mouseY,
            final float delta) {
        this.highlightedElementIndex = this.mouseInElement(mouseX, mouseY);

        if (this.highlightedElementIndex != INVALID_ID
                && this.highlightedElementIndex == this.selectedElementIndex) {
            final ElementCorners corners =
                    CORE_SETTINGS_ELEMENTS.get(this.highlightedElementIndex).corners;
            context.fill(
                    corners.left, corners.top, corners.right, corners.bottom, HIGHLIGHT_COLOUR);
        } else {
            if (this.highlightedElementIndex != INVALID_ID) {
                final ElementCorners corners =
                        CORE_SETTINGS_ELEMENTS.get(this.highlightedElementIndex).corners;
                context.fill(
                        corners.left, corners.top, corners.right, corners.bottom, HIGHLIGHT_COLOUR);
            }

            if (this.selectedElementIndex != INVALID_ID) {
                final ElementCorners corners =
                        CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex).corners;
                context.fill(
                        corners.left, corners.top, corners.right, corners.bottom, HIGHLIGHT_COLOUR);
            }
        }

        super.extractRenderState(context, mouseX, mouseY, delta);

        final TextList lines = this.helpButton.isHovered() ? this.help() : this.details();
        context.setTooltipForNextFrame(
                this.font,
                this.centred(lines),
                (screenWidth, _, _, _, width, height) ->
                        vacantPlace(
                                width,
                                height,
                                (screenWidth - width) / 2,
                                this.button1.getY() - TOOLTIP_MARGIN - height,
                                screenWidth),
                mouseX,
                mouseY,
                false);
    }

    /** Every line in the middle of a box with the same space on both sides. */
    private List<FormattedCharSequence> centred(final TextList lines) {
        final List<FormattedCharSequence> rows = new ArrayList<>();
        int widest = 0;
        for (Component line : lines) {
            for (FormattedCharSequence row : this.font.split(line, TOOLTIP_TEXT_WIDTH)) {
                rows.add(row);
                widest = Math.max(widest, this.font.width(row));
            }
        }
        final int boxWidth = widest + TOOLTIP_SIDE_PADDING * 2;
        rows.replaceAll(
                row -> {
                    final int spare = boxWidth - this.font.width(row);
                    final int before = spare / 2;
                    return FormattedCharSequence.composite(
                            NumberLines.spacing(before).getVisualOrderText(),
                            row,
                            NumberLines.spacing(spare - before).getVisualOrderText());
                });
        return rows;
    }

    private TextList help() {
        final TextList lines = new TextList();
        lines.addHeader(this.title);
        lines.add("Click to select");
        lines.add("Hold click and drag to move");
        lines.add("Arrow keys for precise movement");
        lines.add("Ctrl = x5, Shift = x10");
        lines.add("Space to cycle anchor");
        lines.add("Escape to close without saving");
        return lines;
    }

    private TextList details() {
        final TextList lines = new TextList();
        final boolean highlighted = this.highlightedElementIndex != INVALID_ID;
        final int shown = highlighted ? this.highlightedElementIndex : this.selectedElementIndex;
        if (shown == INVALID_ID) {
            return lines;
        }
        final CoreSettings coreSettings = CORE_SETTINGS_ELEMENTS.get(shown).coreSettings;
        lines.add(coreSettings.elementName);
        lines.add("X: %d Y: %d".formatted(coreSettings.x, coreSettings.y));
        lines.add("Anchor: %s".formatted(coreSettings.elementAnchor.toString()));
        if (!highlighted) {
            lines.add("Selected");
        } else if (shown == this.selectedElementIndex) {
            lines.add("Highlighted & Selected");
        } else {
            lines.add("Highlighted");
        }
        return lines;
    }

    /**
     * The place nearest to {@code homeX}, {@code homeY}, and no lower, where a tooltip clears every
     * shown element, or the one that covers the least of them.
     */
    private static Vector2i vacantPlace(
            final int width,
            final int height,
            final int homeX,
            final int homeY,
            final int screenWidth) {
        int bestX = homeX;
        int bestY = homeY;
        int bestArea = coveredArea(homeX, homeY, width, height);
        int bestDistance = 0;
        for (int y = homeY; y >= TOOLTIP_MARGIN && bestArea + bestDistance > 0; y -= PLACE_STEP) {
            for (int x = TOOLTIP_MARGIN;
                    x + width + TOOLTIP_MARGIN <= screenWidth;
                    x += PLACE_STEP) {
                final int area = coveredArea(x, y, width, height);
                final int distance = Math.abs(x - homeX) + homeY - y;
                if (area < bestArea || area == bestArea && distance < bestDistance) {
                    bestX = x;
                    bestY = y;
                    bestArea = area;
                    bestDistance = distance;
                }
            }
        }
        return new Vector2i(bestX, bestY);
    }

    private static int coveredArea(final int x, final int y, final int width, final int height) {
        int area = 0;
        for (CoreSettingsElement element : CORE_SETTINGS_ELEMENTS.values()) {
            final ElementCorners corners = element.corners;
            if (element.coreSettings.enabled) {
                final int coveredWidth =
                        Math.min(x + width + TOOLTIP_MARGIN, corners.right)
                                - Math.max(x - TOOLTIP_MARGIN, corners.left);
                final int coveredHeight =
                        Math.min(y + height + TOOLTIP_MARGIN, corners.bottom)
                                - Math.max(y - TOOLTIP_MARGIN, corners.top);
                area += Math.max(0, coveredWidth) * Math.max(0, coveredHeight);
            }
        }
        return area;
    }

    @Override
    public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }

        final double mouseX = event.x();
        final double mouseY = event.y();

        this.selectedElementIndex = this.mouseInElement(mouseX, mouseY);

        if (this.selectedElementIndex != INVALID_ID) {
            final CoreSettings coreSettings =
                    CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex).coreSettings;

            this.selectedElementX = coreSettings.x;
            this.selectedElementY = coreSettings.y;

            this.selectedMouseX = mouseX;
            this.selectedMouseY = mouseY;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(
            final MouseButtonEvent event, final double deltaX, final double deltaY) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && this.selectedElementIndex != INVALID_ID) {
            final double mouseX = event.x();
            final double mouseY = event.y();
            this.updateElementPosition(
                    (int) (this.selectedMouseX - mouseX), (int) (this.selectedMouseY - mouseY));
        }

        return super.mouseDragged(event, deltaX, deltaY);
    }
}
