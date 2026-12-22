package io.github.brainage04.hudrendererlib.hud.core;

import static io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner.INVALID_ID;
import static io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.TextList;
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
import net.minecraft.util.Mth;

public class HudElementEditor extends Screen {
    private static final int BUTTON_GAP = 20;
    private static final int BUTTON_BOTTOM_OFFSET = 40;
    private static final int SHIFT_STEP_MULTIPLIER = 10;
    private static final int CONTROL_STEP_MULTIPLIER = 5;
    private static final int HIGHLIGHT_COLOUR = 0x7fffffff;
    private static final int LINES_TOP_MARGIN = 10;
    public static final Map<Integer, CoreSettingsElement> CORE_SETTINGS_ELEMENTS = new HashMap<>();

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

        for (ICoreHudElement<? extends ICoreSettingsContainer> coreHudElement :
                HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = coreHudElement.getElementConfig().getCoreSettings();
            if (settings.elementId == INVALID_ID) {
                throw new IllegalStateException(
                        settings.getClass().getName()
                                + " needs a constructor without parameters, which Gson calls when it"
                                + " loads the config");
            }
            CORE_SETTINGS_ELEMENTS.put(
                    settings.elementId, new CoreSettingsElement(new ElementCorners(), settings));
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
            if (!element.coreSettings.enabled) {
                continue;
            }
            final ElementCorners corners = element.corners;

            if (mouseInRect(
                    corners.left, corners.top, corners.right, corners.bottom, mouseX, mouseY)) {
                return i;
            }
        }

        return INVALID_ID;
    }

    public final Button button1 =
            Button.builder(Component.literal("Undo & Close"), button -> this.closeWithoutSaving())
                    .size(Button.BIG_WIDTH, Button.DEFAULT_HEIGHT)
                    .tooltip(
                            Tooltip.create(
                                    Component.literal(
                                            "Reverts the current positions to what they were before and closes the screen.")))
                    .build();
    public final Button button2 =
            Button.builder(Component.literal("Save & Close"), button -> this.onClose())
                    .size(Button.BIG_WIDTH, Button.DEFAULT_HEIGHT)
                    .tooltip(
                            Tooltip.create(
                                    Component.literal(
                                            "Saves the current positions and closes the screen.")))
                    .build();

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
        final int buttonWidth = Math.min(Button.BIG_WIDTH, (this.width - BUTTON_GAP) / 2);
        final int left = (this.width - (buttonWidth * 2 + BUTTON_GAP)) / 2;
        this.button1.setWidth(buttonWidth);
        this.button2.setWidth(buttonWidth);
        this.button1.setPosition(left, this.height - BUTTON_BOTTOM_OFFSET);
        this.button2.setPosition(
                left + buttonWidth + BUTTON_GAP, this.height - BUTTON_BOTTOM_OFFSET);
        this.addRenderableWidget(this.button1);
        this.addRenderableWidget(this.button2);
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

        final TextList lines = new TextList();
        lines.addHeader(this.title);
        lines.add("Click to select, hold click and drag to move");
        lines.add("Arrow keys for precise movement, Ctrl = x5, Shift = x10");
        lines.add("Space to cycle alignment");
        lines.add("Escape to close without saving");
        lines.addEmpty();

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

        if (this.highlightedElementIndex != INVALID_ID) {
            final CoreSettingsElement coreSettingsElement =
                    CORE_SETTINGS_ELEMENTS.get(this.highlightedElementIndex);
            final CoreSettings coreSettings = coreSettingsElement.coreSettings;

            lines.add(coreSettings.elementName);
            lines.add("X: %d Y: %d".formatted(coreSettings.x, coreSettings.y));
            lines.add("Anchor: %s".formatted(coreSettings.elementAnchor.toString()));

            if (this.highlightedElementIndex == this.selectedElementIndex) {
                lines.add("Highlighted & Selected");
            } else {
                lines.add("Highlighted");
            }
        } else if (this.selectedElementIndex != INVALID_ID) {
            final CoreSettings coreSettings =
                    CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex).coreSettings;

            lines.add(coreSettings.elementName);
            lines.add("X: %d Y: %d".formatted(coreSettings.x, coreSettings.y));
            lines.add("Anchor: %s".formatted(coreSettings.elementAnchor.toString()));
            lines.add("Selected");
        }

        for (int i = 0; i < lines.size(); i++) {
            context.centeredText(
                    this.font,
                    lines.get(i),
                    this.width / 2,
                    LINES_TOP_MARGIN + (font.lineHeight + 2) * i,
                    HudRendererLib.OPAQUE_ALPHA + getConfig().textColour);
        }

        super.extractRenderState(context, mouseX, mouseY, delta);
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
