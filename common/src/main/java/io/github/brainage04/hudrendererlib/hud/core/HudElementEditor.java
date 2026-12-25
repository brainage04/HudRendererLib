package io.github.brainage04.hudrendererlib.hud.core;

import static io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner.INVALID_ID;
import static io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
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
import org.jetbrains.annotations.Nullable;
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

    /** Added to the game's own 3 pixels (26.3 TooltipRenderUtil.java:13-14). */
    private static final int TOOLTIP_SIDE_PADDING = 3;

    private static final int PLACE_STEP = 8;
    private static final int SHIFT_STEP_MULTIPLIER = 10;
    private static final int CONTROL_STEP_MULTIPLIER = 5;
    private static final int HIGHLIGHT_COLOUR = 0x7fffffff;
    private static final int LINK_COLOUR = 0xff7fd4ff;
    private static final int LINK_BOX_COLOUR = 0xe01b2a38;
    private static final int SNAP_FILL_COLOUR = 0x307fd4ff;

    /** The sign of a link: half its length along the edge, and half its width across it. */
    private static final int CHAIN_BOX_REACH = 7;

    private static final int CHAIN_BOX_SIDE = 3;
    private static final int CHAIN_REACH = 5;
    private static final int CHAIN_SIDE = 2;

    /** How close to an edge a dragged element has to be to snap to it. */
    private static final int SNAP_DISTANCE = 6;

    private static final int UNLINK_DISTANCE = 4;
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

    /** Whether the mouse has moved the selected element since the click on it. */
    private boolean isDragged;

    /** Where the dragged stack is linked when the mouse button is released. */
    private @Nullable Snap snap;

    private Integer previousMenuBackgroundBlurriness;
    private List<Placement> unsavedPlacements = List.of();

    public HudElementEditor() {
        super(Component.literal("HUD Element Editor"));

        populateCoreSettingsElements();
    }

    public static void populateCoreSettingsElements() {
        // their sizes stay known, so that opening the editor moves nothing
        final Map<Integer, CoreSettingsElement> previous = Map.copyOf(CORE_SETTINGS_ELEMENTS);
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
            settings.keepsOwnWidth = coreHudElement.keepsOwnWidth();
            settings.startsBelowCrosshair = coreHudElement.startsBelowCrosshair();
            settings.leaveOutOrder = coreHudElement.leaveOutOrder();
            final CoreSettingsElement known = previous.get(settings.elementId);
            final CoreSettingsElement element =
                    new CoreSettingsElement(
                            new ElementCorners(),
                            known != null && known.coreSettings == settings
                                    ? known.node
                                    : new ElementNode(settings, coreHudElement));
            CORE_SETTINGS_ELEMENTS.put(settings.elementId, element);
            ELEMENTS.add(element);
        }
    }

    private static final class ElementNode extends LinkedLayout.Node {
        private final ICoreHudElement<?> element;

        private ElementNode(final CoreSettings settings, final ICoreHudElement<?> element) {
            super(settings);
            this.element = element;
        }

        @Override
        protected int leastHeight(final int fullHeight) {
            return this.element.leastHeight(fullHeight);
        }

        @Override
        protected int heightWithin(final int fullHeight, final int maxHeight) {
            return maxHeight >= fullHeight
                    ? fullHeight
                    : this.element.heightWithin(fullHeight, maxHeight);
        }
    }

    /** A free edge that the dragged stack is close to. */
    private record Snap(LinkedLayout.Node target, EnumLinkSide side) {}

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

    /** Moves the stack that the selected element is in. */
    public void updateElementPosition(final int deltaX, final int deltaY) {
        final CoreSettingsElement element = CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex);
        final ElementCorners corners = element.corners;
        final LinkedLayout.Column column = column(element);
        final int width = column == null ? corners.right - corners.left : column.width();
        final int height = column == null ? corners.bottom - corners.top : column.height();
        final CoreSettings position = position(element);
        final int margin = getConfig().screenMargin;
        final int left = column == null ? corners.left : column.left();
        final int top = column == null ? corners.top : column.top() + column.raise();
        final int minX = position.x + margin - left;
        final int minY = position.y + margin - top;
        final int freeX = HudRenderer.getScaledWidth() - margin * 2 - width;
        final int freeY = HudRenderer.getScaledHeight() - margin * 2 - height;
        position.x = (int) Mth.clamp(this.selectedElementX - deltaX, minX, minX + freeX);
        position.y = (int) Mth.clamp(this.selectedElementY - deltaY, minY, minY + freeY);
    }

    /** The settings with the position of the element, which are those of the first in its stack. */
    private static CoreSettings position(final CoreSettingsElement element) {
        return element.node.isLinked() && element.node.isDrawn()
                ? element.node.origin().settings()
                : element.coreSettings;
    }

    /** The column that the position is for, or null for an element that places itself. */
    private static @Nullable LinkedLayout.Column column(final CoreSettingsElement element) {
        return element.node.isDrawn() && !element.node.isFixed()
                ? element.node.root().column()
                : null;
    }

    private static void cycleAnchor(final CoreSettingsElement element) {
        final CoreSettings position = position(element);
        final EnumElementAnchor before = position.elementAnchor;
        final EnumElementAnchor[] anchors = EnumElementAnchor.values();
        final EnumElementAnchor after = anchors[(before.ordinal() + 1) % anchors.length];
        final LinkedLayout.Column column = column(element);
        if (column == null) {
            final ElementCorners corners = element.corners;
            final int beforeX = HudRenderer.getEditorPosX(position, corners);
            final int beforeY = HudRenderer.getEditorPosY(position, corners);
            position.elementAnchor = after;
            position.x += beforeX - HudRenderer.getEditorPosX(position, corners);
            position.y += beforeY - HudRenderer.getEditorPosY(position, corners);
            return;
        }
        position.elementAnchor = after;
        moveTo(position, element.node.root(), column.left(), column.top());
    }

    /** Sets the position that puts the column of {@code root} at a place on the screen. */
    private static void moveTo(
            final CoreSettings position,
            final LinkedLayout.Node root,
            final int left,
            final int top) {
        final EnumElementAnchor anchor = position.elementAnchor;
        final LinkedLayout.Column column = root.column();
        position.x =
                left
                        - position.offsetX
                        - anchor.offsetX(HudRenderer.getScaledWidth() - column.width());
        // in the middle the position is that of the first element, without those above it
        final boolean isMiddle = !anchor.isTop() && !anchor.isBottom();
        position.y =
                top
                        + (isMiddle ? root.top() - column.top() : 0)
                        - LinkedLayout.startY(
                                position,
                                isMiddle ? root.bottom() - root.top() : column.height(),
                                HudRenderer.getScaledHeight(),
                                getConfig().screenMargin);
    }

    /** Gives the element its own position, and its place in the stack to the next one. */
    private static void unlink(final CoreSettingsElement element) {
        final LinkedLayout.Node node = element.node;
        final CoreSettings settings = element.coreSettings;
        final CoreSettings next =
                linkedTo(
                        settings.elementName,
                        settings.link.side == EnumLinkSide.ABOVE
                                ? EnumLinkSide.ABOVE
                                : EnumLinkSide.BELOW);
        if (next != null) {
            next.link.set(settings.link.element, settings.link.side);
        }
        settings.link.clear();
        settings.elementAnchor = node.origin().settings().elementAnchor;
        settings.x =
                node.left()
                        - settings.elementAnchor.offsetX(
                                HudRenderer.getScaledWidth() - (node.right() - node.left()));
        settings.y =
                node.top()
                        - LinkedLayout.startY(
                                settings,
                                node.bottom() - node.top(),
                                HudRenderer.getScaledHeight(),
                                getConfig().screenMargin);
        VanillaHud.arrange();
    }

    /** The settings of the element that is linked to this side of {@code name}, or null. */
    private static @Nullable CoreSettings linkedTo(final String name, final EnumLinkSide side) {
        for (CoreSettingsElement element : ELEMENTS) {
            final CoreSettings settings = element.coreSettings;
            if (settings.link.side == side && settings.link.element.equals(name)) {
                return settings;
            }
        }
        return null;
    }

    /** Links a stack to an element. One that is there already goes to the end of the stack. */
    private static void link(final CoreSettings stack, final Snap snap) {
        final CoreSettings target = snap.target.settings();
        final boolean isBetween = target.link.side == snap.side.opposite();
        final EnumLinkSide side = isBetween ? target.link.side : snap.side;
        final CoreSettings next = isBetween ? target : linkedTo(target.elementName, side);
        final String to = isBetween ? target.link.element : target.elementName;
        if (next != null) {
            String last = stack.elementName;
            for (CoreSettings behind = linkedTo(last, side);
                    behind != null;
                    behind = linkedTo(last, side)) {
                last = behind.elementName;
            }
            next.link.set(last, side);
        }
        stack.link.set(to, side);
        VanillaHud.arrange();
    }

    /** The nearest edge of another stack within reach of the dragged one. */
    private static @Nullable Snap findSnap(final CoreSettingsElement dragged) {
        final LinkedLayout.Column own = column(dragged);
        if (own == null) {
            return null;
        }
        final int right = own.left() + own.width();
        final int bottom = own.top() + own.height();
        Snap best = null;
        int bestDistance = SNAP_DISTANCE + 1;
        int bestLevel = Integer.MAX_VALUE;
        for (CoreSettingsElement element : ELEMENTS) {
            final LinkedLayout.Node node = element.node;
            if (!node.isDrawn() || node.isFixed() || node.origin() == dragged.node.origin()) {
                continue;
            }
            final boolean isAbove = own.left() < node.right() && node.left() < right;
            final boolean isBeside = own.top() < node.bottom() && node.top() < bottom;
            for (EnumLinkSide side : EnumLinkSide.values()) {
                final int distance =
                        switch (side) {
                            case NONE -> Integer.MAX_VALUE;
                            case ABOVE -> Math.abs(node.top() - bottom);
                            case BELOW -> Math.abs(node.bottom() - own.top());
                            case LEFT -> Math.abs(node.left() - right);
                            case RIGHT -> Math.abs(node.right() - own.left());
                        };
                // of elements above each other, the one that it is level with
                final int level = side.isVertical() ? 0 : Math.abs(node.top() - own.top());
                if ((distance < bestDistance || distance == bestDistance && level < bestLevel)
                        && (side.isVertical() ? isAbove : isBeside)) {
                    best = new Snap(node, side);
                    bestDistance = distance;
                    bestLevel = level;
                }
            }
        }
        return best;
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

    private record Placement(
            CoreSettings settings,
            int x,
            int y,
            EnumElementAnchor anchor,
            String linkedTo,
            EnumLinkSide side) {
        private Placement(final CoreSettings settings) {
            this(
                    settings,
                    settings.x,
                    settings.y,
                    settings.elementAnchor,
                    settings.link.element,
                    settings.link.side);
        }

        private void restore() {
            this.settings.x = this.x;
            this.settings.y = this.y;
            this.settings.elementAnchor = this.anchor;
            this.settings.link.set(this.linkedTo, this.side);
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
            final CoreSettings coreSettings = position(coreSettingsElement);

            if (scancode == InputConstants.KEY_SPACE) {
                cycleAnchor(coreSettingsElement);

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
                VanillaHud.arrange();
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

        this.drawLinks(context);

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

    private void drawLinks(final GuiGraphicsExtractor context) {
        final CoreSettingsElement highlighted =
                CORE_SETTINGS_ELEMENTS.get(this.highlightedElementIndex);
        if (highlighted != null && highlighted.node.isLinked() && !highlighted.node.isFollower()) {
            for (CoreSettingsElement element : ELEMENTS) {
                final LinkedLayout.Node node = element.node;
                if (node.isDrawn()
                        && node.origin() == highlighted.node.origin()
                        && node.column().nodes().getFirst() == node) {
                    final LinkedLayout.Column column = node.column();
                    outline(
                            context,
                            column.left() - 1,
                            column.top() - 1,
                            column.left() + column.width() + 1,
                            column.top() + column.height() + 1);
                }
            }
        }
        for (CoreSettingsElement element : ELEMENTS) {
            final LinkedLayout.Node node = element.node;
            if (!node.isDrawn() || !node.isFollower()) {
                continue;
            }
            final LinkedLayout.Node other = node.parent();
            final int space =
                    Math.min(
                            HudRenderer.boxPadding(node.settings()),
                            HudRenderer.boxPadding(other.settings()));
            // the tail of a letter like g takes one row of it
            if (space <= CHAIN_BOX_SIDE) {
                continue;
            }
            if (style > 0) {
                this.drawSign(context, element, node.column() == other.column());
                continue;
            }
            if (node.column() == other.column()) {
                drawChainAcross(
                        context,
                        (node.left() + node.right()) / 2,
                        Math.max(node.top(), other.top()));
            } else {
                drawChainUpright(
                        context,
                        Math.max(node.left(), other.left()),
                        (Math.max(node.top(), other.top())
                                        + Math.min(node.bottom(), other.bottom()))
                                / 2);
            }
        }
        final CoreSettingsElement selected = CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex);
        if (this.snap != null && selected != null && column(selected) != null) {
            drawSnap(context, this.snap, column(selected));
        }
    }

    /** Prototype: 0 is the old sign. */
    public static int style = 0;

    private static final String[] BOLD = {
        ".###...###.", "#...###...#", ".###...###.",
    };
    private static final String[] FINE = {
        ".#####...#####.",
        "#.....#.#.....#",
        "#...#######...#",
        "#.....#.#.....#",
        ".#####...#####.",
    };

    private void drawSign(
            final GuiGraphicsExtractor context,
            final CoreSettingsElement element,
            final boolean isAcross) {
        CoreSettingsElement linked = null;
        for (CoreSettingsElement candidate : ELEMENTS) {
            if (candidate.node == element.node.parent()) {
                linked = candidate;
            }
        }
        if (linked == null) {
            return;
        }
        final ElementCorners a = element.corners;
        final ElementCorners b = linked.corners;
        final CoreSettingsElement hovered = CORE_SETTINGS_ELEMENTS.get(this.highlightedElementIndex);
        final CoreSettingsElement held = CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex);
        final boolean isActive =
                hovered == element || hovered == linked || held == element || held == linked;
        final int scale = Minecraft.getInstance().getWindow().getGuiScale();
        final String[] rows = style == 1 ? BOLD : FINE;
        final int unit = style == 1 ? scale : (scale + 1) / 2;
        final int colour = isActive ? 0xff7fd4ff : style == 3 ? 0x59ffffff : 0x997fd4ff;
        final int length = rows[0].length() * unit;
        final int thickness = rows.length * unit;
        final int along;
        final int across;
        if (isAcross) {
            final ElementCorners smaller = a.right - a.left <= b.right - b.left ? a : b;
            along = ((smaller.left + smaller.right) * scale - length) / 2;
            across = ((Math.max(a.top, b.top) + Math.min(a.bottom, b.bottom)) * scale - thickness) / 2;
        } else {
            final ElementCorners smaller = a.bottom - a.top <= b.bottom - b.top ? a : b;
            along = ((smaller.top + smaller.bottom) * scale - length) / 2;
            across = ((Math.max(a.left, b.left) + Math.min(a.right, b.right)) * scale - thickness) / 2;
        }
        context.pose().pushMatrix();
        context.pose().scale(1.0F / scale);
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length(); column++) {
                if (rows[row].charAt(column) == '#') {
                    final int first = along + column * unit;
                    final int second = across + row * unit;
                    final int x = isAcross ? first : second;
                    final int y = isAcross ? second : first;
                    context.fill(x, y, x + unit, y + unit, colour);
                }
            }
        }
        context.pose().popMatrix();
    }

    /** The edge that the stack links to, and the box that it gets there. */
    private static void drawSnap(
            final GuiGraphicsExtractor context, final Snap snap, final LinkedLayout.Column own) {
        final LinkedLayout.Node target = snap.target;
        final boolean isVertical = snap.side.isVertical();
        final int width =
                isVertical ? Math.max(own.width(), target.right() - target.left()) : own.width();
        final int left =
                switch (snap.side) {
                    case LEFT -> target.left() - width;
                    case RIGHT -> target.right();
                    default ->
                            target.left()
                                    + target.origin()
                                            .settings()
                                            .elementAnchor
                                            .offsetX(target.right() - target.left() - width);
                };
        final int top =
                switch (snap.side) {
                    case ABOVE -> target.top() - own.height();
                    case BELOW -> target.bottom();
                    default -> target.top();
                };
        context.fill(left, top, left + width, top + own.height(), SNAP_FILL_COLOUR);
        outline(context, left, top, left + width, top + own.height());
        switch (snap.side) {
            case ABOVE ->
                    context.fill(
                            target.left(),
                            target.top() - 1,
                            target.right(),
                            target.top() + 1,
                            LINK_COLOUR);
            case BELOW ->
                    context.fill(
                            target.left(),
                            target.bottom() - 1,
                            target.right(),
                            target.bottom() + 1,
                            LINK_COLOUR);
            case LEFT ->
                    context.fill(
                            target.left() - 1,
                            target.top(),
                            target.left() + 1,
                            target.bottom(),
                            LINK_COLOUR);
            default ->
                    context.fill(
                            target.right() - 1,
                            target.top(),
                            target.right() + 1,
                            target.bottom(),
                            LINK_COLOUR);
        }
    }

    /**
     * Two links of a chain in a small box along the edge between an upper and a lower element, in
     * the space that both keep free of text. There is none where that space is too narrow for it.
     */
    private static void drawChainAcross(
            final GuiGraphicsExtractor context, final int x, final int y) {
        context.fill(
                x - CHAIN_BOX_REACH,
                y - CHAIN_BOX_SIDE,
                x + CHAIN_BOX_REACH,
                y + CHAIN_BOX_SIDE,
                LINK_BOX_COLOUR);
        outline(context, x - CHAIN_REACH, y - CHAIN_SIDE, x + 1, y + CHAIN_SIDE);
        outline(context, x - 1, y - CHAIN_SIDE, x + CHAIN_REACH, y + CHAIN_SIDE);
    }

    /** The same between two elements beside each other. */
    private static void drawChainUpright(
            final GuiGraphicsExtractor context, final int x, final int y) {
        context.fill(
                x - CHAIN_BOX_SIDE,
                y - CHAIN_BOX_REACH,
                x + CHAIN_BOX_SIDE,
                y + CHAIN_BOX_REACH,
                LINK_BOX_COLOUR);
        outline(context, x - CHAIN_SIDE, y - CHAIN_REACH, x + CHAIN_SIDE, y + 1);
        outline(context, x - CHAIN_SIDE, y - 1, x + CHAIN_SIDE, y + CHAIN_REACH);
    }

    private static void outline(
            final GuiGraphicsExtractor context,
            final int left,
            final int top,
            final int right,
            final int bottom) {
        context.fill(left, top, right, top + 1, LINK_COLOUR);
        context.fill(left, bottom - 1, right, bottom, LINK_COLOUR);
        context.fill(left, top + 1, left + 1, bottom - 1, LINK_COLOUR);
        context.fill(right - 1, top + 1, right, bottom - 1, LINK_COLOUR);
    }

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
        lines.add("Drop beside another to link");
        lines.add("Drag away to unlink");
        lines.add("Arrow keys for precise movement");
        lines.add("Ctrl = x5, Shift = x10");
        lines.add("Space to cycle anchor");
        lines.add("Escape to close without saving");
        return lines;
    }

    private TextList details() {
        final TextList lines = new TextList();
        final boolean highlighted = this.highlightedElementIndex != INVALID_ID;
        final int shown =
                highlighted && this.snap == null
                        ? this.highlightedElementIndex
                        : this.selectedElementIndex;
        if (shown == INVALID_ID) {
            return lines;
        }
        final CoreSettingsElement element = CORE_SETTINGS_ELEMENTS.get(shown);
        lines.add(element.coreSettings.elementName);
        if (this.snap != null) {
            lines.add(
                    "Release to link %s %s"
                            .formatted(this.snap.side, this.snap.target.settings().elementName));
            return lines;
        }
        if (element.node.isDrawn() && element.node.isFollower()) {
            lines.add(
                    "Linked %s %s"
                            .formatted(
                                    element.node.side(),
                                    element.node.parent().settings().elementName));
        } else {
            final CoreSettings position = position(element);
            lines.add("X: %d Y: %d".formatted(position.x, position.y));
            lines.add("Anchor: %s".formatted(position.elementAnchor.toString()));
        }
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
        this.snap = null;

        if (this.selectedElementIndex != INVALID_ID) {
            this.isDragged = false;
            this.selectPosition();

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
            final CoreSettingsElement element =
                    CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex);
            if (!this.isDragged && element.node.isDrawn() && element.node.isFollower()) {
                // an unsteady click must not unlink the element
                if (Math.abs(mouseX - this.selectedMouseX) < UNLINK_DISTANCE
                        && Math.abs(mouseY - this.selectedMouseY) < UNLINK_DISTANCE) {
                    return super.mouseDragged(event, deltaX, deltaY);
                }
                unlink(element);
                this.selectPosition();
            }
            this.isDragged = true;
            this.updateElementPosition(
                    (int) (this.selectedMouseX - mouseX), (int) (this.selectedMouseY - mouseY));
            VanillaHud.arrange();
            this.snap = findSnap(element);
        }

        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(final MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.snap != null) {
            link(position(CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex)), this.snap);
            this.snap = null;
        }
        return super.mouseReleased(event);
    }

    private void selectPosition() {
        final CoreSettings position =
                position(CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex));
        this.selectedElementX = position.x;
        this.selectedElementY = position.y;
    }
}
