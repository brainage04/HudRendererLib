package io.github.brainage04.hudrendererlib.hud.core;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Moves elements out of the way of what the game draws on its own HUD. {@code HudMixin} and {@code
 * BossHealthOverlayMixin} report every rectangle as the game draws it, and the next frame uses
 * them.
 *
 * <p>Elements with the same anchor that lie directly below each other are one block, and so are
 * those that say that they move as a row. A block that is closer to one of those rectangles than
 * the screen margin goes to the nearest free place that keeps the margin, on the same side of the
 * screen. If there is none for the whole block, some of its elements are not drawn. A block at the
 * bottom rather leaves elements out than move, except for subtitles, which come and go all the
 * time.
 */
public final class VanillaHud {
    public enum EnumRegion {
        FIRST_EFFECT_ROW,
        SECOND_EFFECT_ROW,
        BOSS_BARS,
        DEMO_TIME,
        SCOREBOARD,
        SUBTITLES,
        HOTBAR;

        private static final EnumRegion[] ALL = values();

        private final Box drawing = new Box();
        private final Box drawn = new Box();
        private final ElementCorners kept = new ElementCorners(0, 0, 0, 0);
    }

    private static class Box {
        int left;
        int top;
        int right;
        int bottom;

        boolean isEmpty() {
            return this.right <= this.left || this.bottom <= this.top;
        }

        void clear() {
            this.set(0, 0, 0, 0);
        }

        void set(final int newLeft, final int newTop, final int newRight, final int newBottom) {
            this.left = newLeft;
            this.top = newTop;
            this.right = newRight;
            this.bottom = newBottom;
        }

        void add(
                final int otherLeft,
                final int otherTop,
                final int otherRight,
                final int otherBottom) {
            if (this.isEmpty()) {
                this.set(otherLeft, otherTop, otherRight, otherBottom);
            } else {
                this.set(
                        Math.min(this.left, otherLeft),
                        Math.min(this.top, otherTop),
                        Math.max(this.right, otherRight),
                        Math.max(this.bottom, otherBottom));
            }
        }

        boolean overlaps(
                final int otherLeft,
                final int otherTop,
                final int otherRight,
                final int otherBottom) {
            return this.left < otherRight
                    && otherLeft < this.right
                    && this.top < otherBottom
                    && otherTop < this.bottom;
        }
    }

    /** An element and where it is without this class. */
    private static final class Element extends Box {
        private CoreSettings settings;
        private LinkedLayout.Node node;
        private EnumElementAnchor anchor;

        /** The first element of its block, or itself. */
        private Element block;

        /** The bounds of the whole block, in its first element. */
        private final Box blockBox = new Box();

        private boolean isPlaced;

        /** Whether the rest of its block is tried without it. */
        private boolean isSkipped;

        /**
         * In a block with the Center anchor that is clear of the game's HUD: it stays, and others
         * may be moved over it, so that they keep still while a target's text comes and goes.
         */
        private boolean isFixed;

        boolean comesBefore(final Element other) {
            return this.top != other.top ? this.top < other.top : this.right > other.right;
        }

        boolean overlapsMoved(final Box other, final int x, final int y) {
            return other.overlaps(this.left + x, this.top + y, this.right + x, this.bottom + y);
        }

        boolean isTriedWith(final Element first) {
            return this.block == first && !this.isPlaced && !this.isSkipped;
        }

        /** Takes the box that the layout gives the element without the game's own HUD. */
        void takeBox() {
            this.isSkipped = !this.node.isDrawn();
            this.set(this.node.left(), this.node.top(), this.node.right(), this.node.bottom());
        }

        boolean isInRowOf(final Element other, final int margin) {
            return this.settings.movesAsRow
                    && other.settings.movesAsRow
                    && this.anchor == other.anchor
                    && Math.abs(this.top - other.top) <= margin;
        }

        boolean isDirectlyBelow(final Element other, final int margin) {
            return this.anchor == other.anchor
                    && this.left < other.right
                    && other.left < this.right
                    && this.top >= other.bottom - margin
                    && this.top <= other.bottom + margin;
        }
    }

    private static final class Obstacle extends Box {
        /** The element that is there now, or null for what the game draws. */
        private Element element;
    }

    // The hotbar, the hearts 39 above the bottom and the armour 10 above those (26.3 Hud.java:575,
    // 787-799). The game has no value to ask for them.
    private static final int BARS_WIDTH = 182;
    private static final int BARS_HEIGHT = 49;

    /** What stays free below and around the crosshair: the texts of a target or a bobber. */
    private static final int AIM_WIDTH = 90;

    private static final int AIM_TOP = 20;

    /** The hearts, and the crosshair with what is below it. Nothing may be moved there. */
    private static final Box BARS = new Box();

    private static final Box AIM = new Box();

    /** The hearts, armor and food that the game draws now. */
    private static final List<Box> STATUS_ICONS = new ArrayList<>();

    private static int statusIconCount;

    /** Where they end the room of a stack. */
    private static final Box STATUS = new Box();

    private static final HeldTop STATUS_TOP = new HeldTop();

    private static int frame;

    private static final Box[] MIDDLE = {BARS, AIM};

    /** The attack indicator below the crosshair, with the space that is kept below it. */
    private static final Box INDICATOR = new Box();

    /**
     * How long its space is kept once the crosshair has left the target, so that nothing jumps at
     * the edge of a mob or while a hit throws it back. A sword needs 12.5 ticks to charge.
     */
    private static final int INDICATOR_TICKS = SharedConstants.TICKS_PER_SECOND;

    private static final List<Element> ELEMENTS = new ArrayList<>();
    private static final List<Obstacle> OBSTACLES = new ArrayList<>();
    private static final LinkedLayout LAYOUT = new LinkedLayout();
    private static int elementCount;
    private static int obstacleCount;

    /** When the crosshair was last on a target that the weapon can hit. */
    private static int indicatorTick;

    /** The size of the screen in the last frame. */
    private static int lastWidth;

    private static int lastHeight;

    private static int bestX;
    private static int bestY;
    private static boolean hasBest;

    private VanillaHud() {}

    /** Adds a rectangle that the game draws now to {@code region}. */
    public static void add(
            final EnumRegion region,
            final int left,
            final int top,
            final int right,
            final int bottom) {
        region.drawing.add(left, top, right, bottom);
    }

    public static void addStatusIcon(
            final int left, final int top, final int right, final int bottom) {
        if (statusIconCount == STATUS_ICONS.size()) {
            STATUS_ICONS.add(new Box());
        }
        STATUS_ICONS.get(statusIconCount).set(left, top, right, bottom);
        statusIconCount++;
    }

    static int frame() {
        return frame;
    }

    /** Only elements that start below the crosshair make room for it. */
    public static void addCrosshairIndicator(
            final int left, final int top, final int right, final int bottom) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            INDICATOR.clear();
            return;
        }
        INDICATOR.set(left, top, right, bottom);
        indicatorTick = player.tickCount;
    }

    private static boolean keepsIndicator(final int width, final int height) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null
                || width != lastWidth
                || height != lastHeight
                || !ConfigUtils.getConfig().avoidVanillaHud
                || Minecraft.getInstance().gui.screen() instanceof HudElementEditor) {
            return false;
        }
        final int age = player.tickCount - indicatorTick;
        return age >= 0 && age < INDICATOR_TICKS;
    }

    /** The game puts helpful effects in one row and harmful ones in another. */
    public static void addEffect(final int left, final int top, final int right, final int bottom) {
        final Box first = EnumRegion.FIRST_EFFECT_ROW.drawing;
        add(
                first.isEmpty() || first.top == top
                        ? EnumRegion.FIRST_EFFECT_ROW
                        : EnumRegion.SECOND_EFFECT_ROW,
                left,
                top,
                right,
                bottom);
    }

    /** Adds what the game drew in the last frame with the margin around it, if it is avoided. */
    public static void collectDrawn(final List<ElementCorners> corners) {
        if (!ConfigUtils.getConfig().avoidVanillaHud
                || Minecraft.getInstance().gui.screen() instanceof HudElementEditor) {
            return;
        }
        for (EnumRegion region : EnumRegion.ALL) {
            if (!region.drawn.isEmpty()) {
                corners.add(region.kept);
            }
        }
    }

    /** Adds what the game drew in the last frame, and the place of its crosshair. */
    static void collectShown(final List<LayoutChecks.Box> boxes) {
        for (EnumRegion region : EnumRegion.ALL) {
            final Box box = region.drawing;
            if (!box.isEmpty()) {
                boxes.add(
                        new LayoutChecks.Box(
                                "the game's " + region, box.left, box.top, box.right, box.bottom));
            }
        }
        final int left = (HudRenderer.getScaledWidth() - LinkedLayout.CROSSHAIR_SIZE) / 2;
        final int top = (HudRenderer.getScaledHeight() - LinkedLayout.CROSSHAIR_SIZE) / 2;
        boxes.add(
                new LayoutChecks.Box(
                        "the crosshair",
                        left,
                        top,
                        left + LinkedLayout.CROSSHAIR_SIZE,
                        top + LinkedLayout.CROSSHAIR_END));
        for (int i = 0; i < statusIconCount; i++) {
            final Box icon = STATUS_ICONS.get(i);
            boxes.add(
                    new LayoutChecks.Box(
                            "the game's hearts, armor or food",
                            icon.left,
                            icon.top,
                            icon.right,
                            icon.bottom));
        }
    }

    /** Before the game draws its HUD: places the elements for what it drew in the last frame. */
    public static void startFrame() {
        final HudRendererLibConfig config = ConfigUtils.getConfig();
        final int margin = config.screenMargin;
        frame++;
        takeStatus();
        elementCount = 0;
        obstacleCount = 0;
        final int width = HudRenderer.getScaledWidth();
        final int height = HudRenderer.getScaledHeight();
        BARS.set((width - BARS_WIDTH) / 2, height - BARS_HEIGHT, (width + BARS_WIDTH) / 2, height);
        AIM.set((width - AIM_WIDTH) / 2, height / 2 - AIM_TOP, (width + AIM_WIDTH) / 2, height);
        if (!keepsIndicator(width, height)) {
            INDICATOR.clear();
        }
        keepSubtitles(width, height);
        for (EnumRegion region : EnumRegion.ALL) {
            region.drawn.set(
                    region.drawing.left,
                    region.drawing.top,
                    region.drawing.right,
                    region.drawing.bottom);
            region.drawing.clear();
            if (!region.drawn.isEmpty()) {
                final ElementCorners kept = region.kept;
                kept.left = region.drawn.left - margin;
                kept.top = region.drawn.top - margin;
                kept.right = region.drawn.right + margin;
                kept.bottom = region.drawn.bottom + margin;
                addObstacle(null, kept.left, kept.top, kept.right, kept.bottom);
            }
        }
        LAYOUT.clear();
        for (int i = 0; i < HudElementEditor.ELEMENTS.size(); i++) {
            LAYOUT.add(HudElementEditor.ELEMENTS.get(i).node);
        }
        LAYOUT.resetLimits();
        LAYOUT.setEdited(Minecraft.getInstance().gui.screen() instanceof HudElementEditor);
        LAYOUT.setBars(STATUS.left, STATUS.top, STATUS.right);
        LAYOUT.setIndicator(INDICATOR.left, INDICATOR.top, INDICATOR.right, INDICATOR.bottom);
        arrange();
        final boolean isAvoided =
                obstacleCount > 0
                        && config.avoidVanillaHud
                        && !(Minecraft.getInstance().gui.screen() instanceof HudElementEditor);
        for (int i = 0; i < HudElementEditor.ELEMENTS.size(); i++) {
            final LinkedLayout.Node node = HudElementEditor.ELEMENTS.get(i).node;
            final CoreSettings settings = node.settings();
            if (isAvoided
                    && node.isDrawn()
                    && !settings.placesItself
                    && settings.elementAnchor != null) {
                insert(node);
            } else {
                settings.shiftX = 0;
                settings.shiftY = 0;
                settings.hasNoRoom = node.isLeftOut();
            }
        }
        if (elementCount > 0) {
            findBlocks(margin);
            placeAll(margin);
            releaseUnmoved();
            shareWidths();
        }
    }

    /** So that a stack at its own place can get larger in this frame already. */
    private static void releaseUnmoved() {
        for (int i = 0; i < elementCount; i++) {
            final CoreSettings settings = ELEMENTS.get(i).settings;
            if (settings.shiftX == 0 && settings.shiftY == 0) {
                ELEMENTS.get(i).node.hold(Integer.MAX_VALUE);
            }
        }
    }

    /** Gives the elements their places next to each other, for the sizes that are known now. */
    static void arrange() {
        LAYOUT.arrange(
                HudRenderer.getScaledWidth(),
                HudRenderer.getScaledHeight(),
                ConfigUtils.getConfig().screenMargin);
        shareWidths();
    }

    private static void shareWidths() {
        for (LinkedLayout.Node node : LAYOUT.nodes()) {
            final CoreSettings settings = node.settings();
            final boolean isDrawn = node.isLinked() && node.isDrawn();
            settings.stackAnchor = isDrawn ? node.origin().settings().elementAnchor : null;
            settings.stackWidth =
                    isDrawn && node.column().nodes().size() > 1 && !settings.keepsOwnWidth
                            ? node.right() - node.left() - HudRenderer.textPadding(settings)
                            : 0;
            if (node.isLeftOut()) {
                settings.hasNoRoom = true;
            }
        }
    }

    /** Their place only gets larger until the last one is gone, so that elements keep still. */
    private static void keepSubtitles(final int width, final int height) {
        final Box drawing = EnumRegion.SUBTITLES.drawing;
        final Box drawn = EnumRegion.SUBTITLES.drawn;
        final boolean isSameScreen = width == lastWidth && height == lastHeight;
        lastWidth = width;
        lastHeight = height;
        if (!isSameScreen) {
            drawing.clear();
        } else if (!drawing.isEmpty() && !drawn.isEmpty()) {
            drawing.add(drawn.left, drawn.top, drawn.right, drawn.bottom);
        }
    }

    private static void takeStatus() {
        STATUS.clear();
        for (int i = 0; i < statusIconCount; i++) {
            final Box icon = STATUS_ICONS.get(i);
            STATUS.add(icon.left, icon.top, icon.right, icon.bottom);
        }
        statusIconCount = 0;
        if (!STATUS.isEmpty()) {
            final LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                STATUS.top = STATUS_TOP.at(STATUS.top, player.tickCount);
            }
        }
    }

    private static void addObstacle(
            final Element element,
            final int left,
            final int top,
            final int right,
            final int bottom) {
        if (obstacleCount == OBSTACLES.size()) {
            OBSTACLES.add(new Obstacle());
        }
        final Obstacle obstacle = OBSTACLES.get(obstacleCount);
        obstacle.element = element;
        obstacle.set(left, top, right, bottom);
        obstacleCount++;
    }

    /** Keeps the elements in order from the top down, and from the right in one row. */
    private static void insert(final LinkedLayout.Node node) {
        if (elementCount == ELEMENTS.size()) {
            ELEMENTS.add(new Element());
        }
        final Element element = ELEMENTS.get(elementCount);
        element.settings = node.settings();
        element.node = node;
        element.anchor = element.settings.drawnAnchor();
        element.isPlaced = false;
        element.takeBox();
        element.isFixed = false;
        int index = elementCount;
        while (index > 0 && element.comesBefore(ELEMENTS.get(index - 1))) {
            ELEMENTS.set(index, ELEMENTS.get(index - 1));
            index--;
        }
        ELEMENTS.set(index, element);
        elementCount++;
    }

    private static void findBlocks(final int margin) {
        for (int i = 0; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            element.block = element;
            for (int j = i - 1; j >= 0; j--) {
                if (ELEMENTS.get(j).node.column() == element.node.column()) {
                    element.block = ELEMENTS.get(j).block;
                    break;
                }
            }
            for (int j = i - 1; j >= 0 && element.block == element; j--) {
                final Element above = ELEMENTS.get(j);
                if (element.isInRowOf(above, margin) || element.isDirectlyBelow(above, margin)) {
                    element.block = above.block;
                    break;
                }
            }
            element.blockBox.clear();
            element.block.blockBox.add(element.left, element.top, element.right, element.bottom);
        }
    }

    /** First the blocks that can stay, then the others from the top down. */
    private static void placeAll(final int margin) {
        final int vanillaCount = obstacleCount;
        for (int i = 0; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.block != element) {
                continue;
            }
            if (element.anchor.isBottom()
                    && !isLinked(element, i)
                    && !isUnderSubtitles(element, i)) {
                keepBlock(element, i, vanillaCount);
            } else if (element.anchor == EnumElementAnchor.CENTER
                    && fits(element, i, 0, 0, vanillaCount)) {
                fixBlock(element, i);
            }
        }
        // a stack goes before those that hang on its sides
        placeBlocks(false, true, vanillaCount, margin);
        placeBlocks(false, false, vanillaCount, margin);
        placeBlocks(true, true, vanillaCount, margin);
        placeBlocks(true, false, vanillaCount, margin);
        for (int i = 0; i < elementCount; i++) {
            for (int j = 0; j < elementCount; j++) {
                if (ELEMENTS.get(i).isInRowOf(ELEMENTS.get(j), margin)) {
                    keepLevel(ELEMENTS.get(i), ELEMENTS.get(j), margin);
                }
            }
        }
    }

    /** Moves the stack of an element down to another one that was in its row, if it has room. */
    private static void keepLevel(final Element element, final Element lower, final int margin) {
        final int y = lower.settings.shiftY - element.settings.shiftY;
        final LinkedLayout.Column column = element.node.column();
        if (y <= 0
                || element.settings.hasNoRoom
                || lower.settings.hasNoRoom
                || column == lower.node.column()) {
            return;
        }
        for (int i = 0; i < obstacleCount; i++) {
            final Obstacle obstacle = OBSTACLES.get(i);
            if (isIn(obstacle.element, column)) {
                obstacle.clear();
            }
        }
        boolean hasRoom = true;
        for (int i = 0; i < elementCount; i++) {
            final Element moved = ELEMENTS.get(i);
            final int x = moved.settings.shiftX;
            final int newY = moved.settings.shiftY + y;
            hasRoom &=
                    !isIn(moved, column)
                            || moved.bottom + newY <= HudRenderer.getScaledHeight() - margin
                                    && !moved.overlapsMoved(BARS, x, newY)
                                    && !moved.overlapsMoved(AIM, x, newY)
                                    && isFree(moved, x, newY, obstacleCount);
        }
        for (int i = 0; i < elementCount; i++) {
            final Element moved = ELEMENTS.get(i);
            if (isIn(moved, column)) {
                setPlace(moved, moved.settings.shiftX, moved.settings.shiftY + (hasRoom ? y : 0));
            }
        }
    }

    private static boolean isIn(final Element element, final LinkedLayout.Column column) {
        return element != null
                && !element.settings.hasNoRoom
                && element.node.isDrawn()
                && element.node.column() == column;
    }

    private static void placeBlocks(
            final boolean areAllAllowed,
            final boolean canStay,
            final int vanillaCount,
            final int margin) {
        for (int i = 0; i < elementCount; i++) {
            final Element first = ELEMENTS.get(i);
            if (first.block == first
                    && !first.isPlaced
                    && (areAllAllowed || !first.node.isBeside())
                    && (!canStay || isLinked(first, i) && fits(first, i, 0, 0, vanillaCount))) {
                placeBlock(first, i, margin);
                if (areAllAllowed) {
                    LAYOUT.keepLeftOut();
                }
            }
        }
    }

    private static boolean isUnderSubtitles(final Element first, final int start) {
        if (EnumRegion.SUBTITLES.drawn.isEmpty()) {
            return false;
        }
        final ElementCorners subtitles = EnumRegion.SUBTITLES.kept;
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.block == first
                    && element.overlaps(
                            subtitles.left, subtitles.top, subtitles.right, subtitles.bottom)) {
                return true;
            }
        }
        return false;
    }

    private static void fixBlock(final Element first, final int start) {
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.block == first) {
                element.isFixed = true;
                setPlace(element, 0, 0);
            }
        }
    }

    /** Keeps a block where it is, if the game leaves room there for at least one element. */
    private static void keepBlock(final Element first, final int start, final int vanillaCount) {
        while (!first.blockBox.isEmpty() && !fits(first, start, 0, 0, vanillaCount)) {
            nextToLeaveOut(first, start).isSkipped = true;
            measureBlock(first, start);
        }
        final boolean isKept = !first.blockBox.isEmpty();
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.block != first) {
                continue;
            }
            if (isKept && element.isSkipped) {
                leaveOut(element);
            } else if (isKept) {
                setPlace(element, 0, 0);
            }
            element.isSkipped = false;
        }
        if (!isKept) {
            measureBlock(first, start);
        }
    }

    private static Element nextToLeaveOut(final Element first, final int start) {
        Element next = null;
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (!element.isTriedWith(first)) {
                continue;
            }
            final int order = element.settings.leaveOutOrder;
            if (next == null
                    || order > next.settings.leaveOutOrder
                    || order == next.settings.leaveOutOrder && !first.anchor.isBottom()) {
                next = element;
            }
        }
        return next;
    }

    private static void measureBlock(final Element first, final int start) {
        first.blockBox.clear();
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.isTriedWith(first)) {
                first.blockBox.add(element.left, element.top, element.right, element.bottom);
            }
        }
    }

    private static boolean isLinked(final Element first, final int start) {
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.block == first && element.node.isLinked()) {
                return true;
            }
        }
        return false;
    }

    /** Leaves out one element after the other until the rest has a place. */
    private static void placeBlock(final Element first, final int start, final int margin) {
        if (isLinked(first, start)) {
            findLinkedPlace(first, start, margin);
        } else {
            while (!findPlace(first, start, margin)) {
                leaveOut(nextToLeaveOut(first, start));
                measureBlock(first, start);
                if (first.blockBox.isEmpty()) {
                    return;
                }
            }
        }
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.block != first || element.isPlaced) {
                continue;
            }
            if (element.isSkipped) {
                leaveOut(element);
            } else {
                setPlace(element, bestX, bestY);
            }
        }
    }

    /**
     * A stack first gets lower where it is, if none of its elements has to go. Then it moves, and
     * then it gets as low as its nearest free place needs.
     */
    private static void findLinkedPlace(final Element first, final int start, final int margin) {
        if (fits(first, start, 0, 0, obstacleCount)) {
            bestX = 0;
            bestY = 0;
            return;
        }
        final int height = first.blockBox.bottom - first.blockBox.top;
        final int room = roomInPlace(first, start);
        if (room < height && canGetLower(first, start, room)) {
            limit(first, start, room);
            if (fits(first, start, 0, 0, obstacleCount)) {
                bestX = 0;
                bestY = 0;
                return;
            }
            limit(first, start, Integer.MAX_VALUE);
        }
        if (findPlace(first, start, margin)) {
            return;
        }
        if (split(first, start)) {
            findLinkedPlace(first, start, margin);
            return;
        }
        int least = 0;
        int most = height;
        while (least < most) {
            final int middle = (least + most + 1) / 2;
            limit(first, start, middle);
            // so low that nothing is left also counts, as the search has to go up from there
            if (findPlace(first, start, margin)) {
                least = middle;
            } else {
                most = middle - 1;
            }
        }
        limit(first, start, least);
        findPlace(first, start, margin);
    }

    /**
     * Makes each stack of a block that is a row a block of its own. Returns whether there was more
     * than one.
     */
    private static boolean split(final Element first, final int start) {
        final LinkedLayout.Column column = first.node.column();
        Element other = null;
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.block == first && element.node.column() != column) {
                if (other == null) {
                    other = element;
                }
                element.block = other;
            }
        }
        if (other == null) {
            return false;
        }
        measureBlock(first, start);
        measureBlock(other, start);
        return true;
    }

    /** The height above the first part of the game's HUD that is below the top of the block. */
    private static int roomInPlace(final Element first, final int start) {
        final Box box = first.blockBox;
        int bottom = box.bottom;
        for (int i = 0; i < obstacleCount; i++) {
            final Obstacle obstacle = OBSTACLES.get(i);
            if (obstacle.element == null
                    && obstacle.top > box.top
                    && isUnder(obstacle, first, start)) {
                bottom = Math.min(bottom, obstacle.top);
            }
        }
        return bottom - box.top;
    }

    private static boolean isUnder(final Box obstacle, final Element first, final int start) {
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.isTriedWith(first)
                    && element.left < obstacle.right
                    && obstacle.left < element.right) {
                return true;
            }
        }
        return false;
    }

    private static boolean canGetLower(final Element first, final int start, final int room) {
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.isTriedWith(first) && !element.node.fitsIn(room)) {
                return false;
            }
        }
        return true;
    }

    /** Arranges the stacks again with columns in this block that are at most this high. */
    private static void limit(final Element first, final int start, final int maxHeight) {
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.block == first) {
                element.node.setLimit(maxHeight);
            }
        }
        LAYOUT.arrange(
                HudRenderer.getScaledWidth(),
                HudRenderer.getScaledHeight(),
                ConfigUtils.getConfig().screenMargin);
        for (int i = 0; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (!element.isPlaced) {
                element.takeBox();
            } else if (!element.settings.hasNoRoom) {
                // it stays where it is, also when the stack that it hangs on gets another size
                element.settings.shiftX += element.left - element.node.left();
                element.settings.shiftY +=
                        element.anchor.isBottom()
                                ? element.bottom - element.node.bottom()
                                : element.top - element.node.top();
                element.set(
                        element.node.left(),
                        element.node.top(),
                        element.node.right(),
                        element.node.bottom());
            }
        }
        for (int i = 0; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.block == element) {
                measureBlock(element, i);
            }
        }
    }

    private static void setPlace(final Element element, final int x, final int y) {
        element.isPlaced = true;
        element.settings.shiftX = x;
        element.settings.shiftY = y;
        element.settings.hasNoRoom = false;
        if (element.node.isLinked()) {
            // it would grow into a place that the stacks after it leave or take
            element.node.hold(element.node.column().height());
        }
        if (!element.isFixed) {
            addObstacle(
                    element,
                    element.left + x,
                    element.top + y,
                    element.right + x,
                    element.bottom + y);
        }
    }

    private static void leaveOut(final Element element) {
        element.isPlaced = true;
        element.settings.shiftX = 0;
        element.settings.shiftY = 0;
        element.settings.hasNoRoom = true;
    }

    /** Looks for the shortest way to a free place: only edges of obstacles can end it. */
    private static boolean findPlace(final Element first, final int start, final int margin) {
        hasBest = false;
        if (fits(first, start, 0, 0, obstacleCount)) {
            bestX = 0;
            bestY = 0;
            return true;
        }
        tryColumn(first, start, 0, margin);
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (!element.isTriedWith(first)) {
                continue;
            }
            for (int j = 0; j < MIDDLE.length + obstacleCount; j++) {
                tryColumn(first, start, edge(j).left - element.right, margin);
                tryColumn(first, start, edge(j).right - element.left, margin);
            }
        }
        return hasBest;
    }

    /** What an element can end next to: the two places in the middle, then the obstacles. */
    private static Box edge(final int index) {
        return index < MIDDLE.length ? MIDDLE[index] : OBSTACLES.get(index - MIDDLE.length);
    }

    private static void tryColumn(
            final Element first, final int start, final int x, final int margin) {
        final Box box = first.blockBox;
        final EnumElementAnchor anchor = first.anchor;
        final int centre = box.left + box.right + x * 2;
        final int middle = HudRenderer.getScaledWidth();
        if (hasBest && Math.abs(x) >= Math.abs(bestX) + Math.abs(bestY)
                || x != 0
                        && (anchor.isRight() && centre < middle
                                || anchor.isLeft() && centre > middle)) {
            return;
        }
        tryPlace(first, start, x, 0, margin);
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (!element.isTriedWith(first)) {
                continue;
            }
            for (int j = 0; j < MIDDLE.length + obstacleCount; j++) {
                tryPlace(first, start, x, edge(j).top - element.bottom, margin);
                tryPlace(first, start, x, edge(j).bottom - element.top, margin);
            }
        }
    }

    private static void tryPlace(
            final Element first, final int start, final int x, final int y, final int margin) {
        final Box box = first.blockBox;
        if (hasBest && Math.abs(x) + Math.abs(y) >= Math.abs(bestX) + Math.abs(bestY)) {
            return;
        }
        final int width = HudRenderer.getScaledWidth();
        final int height = HudRenderer.getScaledHeight();
        final int left = box.left + x;
        final int top = box.top + y;
        final int right = box.right + x;
        final int bottom = box.bottom + y;
        if (left < Math.min(margin, box.left)
                || top < Math.min(margin, box.top)
                || right > Math.max(width - margin, box.right)
                || bottom > Math.max(height - margin, box.bottom)
                || isInTheMiddle(first, start, x, y)
                || !fits(first, start, x, y, obstacleCount)) {
            return;
        }
        hasBest = true;
        bestX = x;
        bestY = y;
    }

    private static boolean isInTheMiddle(
            final Element first, final int start, final int x, final int y) {
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.isTriedWith(first)
                    && (element.overlapsMoved(BARS, x, y) || element.overlapsMoved(AIM, x, y))) {
                return true;
            }
        }
        return false;
    }

    /** By element, as one of a row may be lower than the others. */
    private static boolean fits(
            final Element first, final int start, final int x, final int y, final int count) {
        for (int i = start; i < elementCount; i++) {
            final Element element = ELEMENTS.get(i);
            if (element.isTriedWith(first) && !isFree(element, x, y, count)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isFree(final Box box, final int x, final int y, final int count) {
        for (int i = 0; i < count; i++) {
            final Obstacle obstacle = OBSTACLES.get(i);
            // the player may have put two elements over each other
            final boolean overlapsAnyway =
                    obstacle.element != null
                            && obstacle.element.overlaps(box.left, box.top, box.right, box.bottom);
            if (!overlapsAnyway
                    && obstacle.overlaps(
                            box.left + x, box.top + y, box.right + x, box.bottom + y)) {
                return false;
            }
        }
        return true;
    }
}
