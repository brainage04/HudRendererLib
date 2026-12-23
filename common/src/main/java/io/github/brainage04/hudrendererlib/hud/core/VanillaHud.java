package io.github.brainage04.hudrendererlib.hud.core;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * Moves elements out of the way of what the game draws on its own HUD. {@code HudMixin} and {@code
 * BossHealthOverlayMixin} report every rectangle as the game draws it, and the next frame uses
 * them.
 *
 * <p>An element that touches the scoreboard goes to its left, unless it is anchored there, and one
 * that touches anything else goes below it. The elements under or beside a moved one make way for
 * it in turn. One that would end on the hotbar or outside the screen is not drawn.
 */
public final class VanillaHud {
    public enum EnumRegion {
        FIRST_EFFECT_ROW,
        SECOND_EFFECT_ROW,
        BOSS_BARS,
        DEMO_TIME,
        SCOREBOARD;

        private static final EnumRegion[] ALL = values();

        private final Box drawing = new Box();
        private final Box drawn = new Box();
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

        void move(final int x, final int y) {
            this.left += x;
            this.right += x;
            this.top += y;
            this.bottom += y;
        }

        boolean overlaps(final Box other) {
            return this.left < other.right
                    && other.left < this.right
                    && this.top < other.bottom
                    && other.top < this.bottom;
        }
    }

    /** Where an element is, and in {@code home} where it would be without this class. */
    private static final class Placed extends Box {
        private final Box home = new Box();
        private CoreSettings settings;
        private ElementCorners corners;

        boolean isMoved() {
            return this.left != this.home.left || this.top != this.home.top;
        }

        private boolean isOnBarsOrOutside() {
            final int centre = HudRenderer.getScaledWidth() / 2;
            final int screenBottom = HudRenderer.getScaledHeight();
            return this.bottom > screenBottom
                    || this.bottom > screenBottom - BARS_HEIGHT
                            && this.left < centre + BARS_WIDTH / 2
                            && this.right > centre - BARS_WIDTH / 2;
        }

        /** The crosshair's elements and those that grow from the bottom keep their places. */
        boolean makesWay() {
            return switch (this.settings.elementAnchor) {
                case CENTER, BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT -> false;
                default -> true;
            };
        }

        boolean comesBefore(final Placed other) {
            return this.home.top != other.home.top
                    ? this.home.top < other.home.top
                    : this.home.right > other.home.right;
        }
    }

    // The hotbar, the hearts 39 above the bottom and the armour 10 above those (26.3 Hud.java:575,
    // 787-799). The game has no value to ask for them.
    private static final int BARS_WIDTH = 182;
    private static final int BARS_HEIGHT = 49;

    private static final List<Placed> PLACED = new ArrayList<>();
    private static int placedCount;
    private static boolean isAvoided;

    private VanillaHud() {}

    /** Adds a rectangle that the game draws now to {@code region}. */
    public static void add(
            final EnumRegion region,
            final int left,
            final int top,
            final int right,
            final int bottom) {
        final Box box = region.drawing;
        if (box.isEmpty()) {
            box.set(left, top, right, bottom);
        } else {
            box.set(
                    Math.min(box.left, left),
                    Math.min(box.top, top),
                    Math.max(box.right, right),
                    Math.max(box.bottom, bottom));
        }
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

    /** Before the game draws its HUD: moves the elements for what it drew in the last frame. */
    public static void startFrame() {
        boolean isEmpty = true;
        for (EnumRegion region : EnumRegion.ALL) {
            region.drawn.set(
                    region.drawing.left,
                    region.drawing.top,
                    region.drawing.right,
                    region.drawing.bottom);
            region.drawing.clear();
            isEmpty &= region.drawn.isEmpty();
        }
        isAvoided =
                !isEmpty
                        && ConfigUtils.getConfig().avoidVanillaHud
                        && !(Minecraft.getInstance().gui.screen() instanceof HudElementEditor);
        placedCount = 0;
        for (int i = 0; i < HudElementEditor.ELEMENTS.size(); i++) {
            final CoreSettingsElement element = HudElementEditor.ELEMENTS.get(i);
            final CoreSettings settings = element.coreSettings;
            if (isAvoided
                    && settings.enabled
                    && element.corners.right > element.corners.left
                    && settings.elementAnchor != null) {
                insert(element);
            } else {
                settings.shiftX = 0;
                settings.shiftY = 0;
                settings.hasNoRoom = false;
            }
        }
        for (int i = 0; i < placedCount; i++) {
            final Placed placed = PLACED.get(i);
            makeRoom(placed, i);
            final CoreSettings settings = placed.settings;
            final int shiftX = placed.left - placed.home.left;
            final int shiftY = placed.top - placed.home.top;
            // an element can get shorter at a new place, so it is drawn there once before this
            settings.hasNoRoom =
                    placed.isMoved()
                            && settings.shiftX == shiftX
                            && settings.shiftY == shiftY
                            && placed.isOnBarsOrOutside();
            settings.shiftX = shiftX;
            settings.shiftY = shiftY;
            if (settings.hasNoRoom) {
                // it is not drawn, so its size stays known from here
                placed.corners.left = placed.left;
                placed.corners.top = placed.top;
                placed.corners.right = placed.right;
                placed.corners.bottom = placed.bottom;
            }
        }
    }

    /**
     * Where the lowest rectangle ends that the game draws between {@code left} and {@code right},
     * or 0. An element that grows up from the bottom of the screen can end there.
     */
    public static int bottomBetween(final int left, final int right) {
        int bottom = 0;
        if (isAvoided) {
            for (EnumRegion region : EnumRegion.ALL) {
                if (region.drawn.left < right && region.drawn.right > left) {
                    bottom = Math.max(bottom, region.drawn.bottom);
                }
            }
        }
        return bottom;
    }

    /** Keeps the elements in order from the top down, and from the right in one row. */
    private static void insert(final CoreSettingsElement element) {
        if (placedCount == PLACED.size()) {
            PLACED.add(new Placed());
        }
        final Placed placed = PLACED.get(placedCount);
        placed.settings = element.coreSettings;
        placed.corners = element.corners;
        placed.home.set(
                element.corners.left - placed.settings.shiftX,
                element.corners.top - placed.settings.shiftY,
                element.corners.right - placed.settings.shiftX,
                element.corners.bottom - placed.settings.shiftY);
        placed.set(placed.home.left, placed.home.top, placed.home.right, placed.home.bottom);
        int index = placedCount;
        while (index > 0 && placed.comesBefore(PLACED.get(index - 1))) {
            PLACED.set(index, PLACED.get(index - 1));
            index--;
        }
        PLACED.set(index, placed);
        placedCount++;
    }

    private static void makeRoom(final Placed placed, final int before) {
        // every pass moves the element left or down, so it ends at the latest outside the screen
        while (placed.top < HudRenderer.getScaledHeight()
                && (leavesRegions(placed)
                        || placed.makesWay() && leavesElements(placed, before))) {}
    }

    private static boolean leavesRegions(final Placed placed) {
        for (EnumRegion region : EnumRegion.ALL) {
            if (!region.drawn.isEmpty() && placed.overlaps(region.drawn)) {
                leave(placed, region.drawn, region == EnumRegion.SCOREBOARD);
                return true;
            }
        }
        return false;
    }

    private static boolean leavesElements(final Placed placed, final int before) {
        for (int i = 0; i < before; i++) {
            final Placed other = PLACED.get(i);
            if ((placed.isMoved() || other.isMoved())
                    && other.makesWay()
                    && placed.overlaps(other)
                    && !placed.home.overlaps(other.home)) {
                leave(placed, other, placed.home.right <= other.home.left);
                return true;
            }
        }
        return false;
    }

    private static void leave(final Placed placed, final Box box, final boolean toTheLeft) {
        final int x = box.left - placed.right;
        final boolean isOnLeftSide =
                switch (placed.settings.elementAnchor) {
                    case TOP_LEFT, LEFT, BOTTOM_LEFT -> true;
                    default -> false;
                };
        if (toTheLeft && !isOnLeftSide && placed.left + x >= 0) {
            placed.move(x, 0);
        } else {
            placed.move(0, box.bottom - placed.top);
        }
    }
}
