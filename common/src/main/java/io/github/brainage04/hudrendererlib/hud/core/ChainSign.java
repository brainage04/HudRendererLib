package io.github.brainage04.hudrendererlib.hud.core;

import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Ease;

/**
 * The sign of a link in the element editor: two links of a chain, along the edge between the
 * elements. They hook into each other when elements are linked, and are torn apart when a drag
 * unlinks them.
 */
final class ChainSign {
    static final int LINKED_COLOUR = 0xff7fd4ff;
    static final int COLOUR = 0xffffffff;

    static final int LINK_MILLIS = 280;
    private static final int UNLINK_MILLIS = 260;

    /** The part of {@link #LINK_MILLIS} after which {@link Ease#outBack} first reaches its end. */
    private static final float HOOKED = 0.37F;

    /** The part of {@link #UNLINK_MILLIS} in which the links hold against the drag. */
    private static final float SNAPPED = 0.3F;

    private static final String[] LINKS = {
        ".#####...#####.",
        "#.....#.#.....#",
        "#...#######...#",
        "#.....#.#.....#",
        ".#####...#####.",
    };
    private static final int LENGTH = LINKS[0].length();

    /** Where both links meet. */
    private static final int MIDDLE = LENGTH / 2;

    /** Distances in dots of the sign. */
    private static final float APART = 6.0F;

    private static final float STRAIN = 1.0F;
    private static final float THROW = 10.0F;
    private static final float RECOIL = 3.0F;

    /** How fast the links appear, as a multiple of the whole motion. */
    private static final float FADE_IN = 6.0F;

    /** The upper left corner, in pixels of the screen. */
    private int left;

    private int top;
    private boolean isAcross;

    private long startMillis;
    private float dragX;
    private float dragY;

    /**
     * On the middle of the smaller box, between both. In pixels of the screen, because that middle
     * can be between two pixels of the GUI.
     */
    void place(final ElementCorners a, final ElementCorners b, final boolean isAcrossEdge) {
        final int middleX;
        final int middleY;
        if (isAcrossEdge) {
            final ElementCorners smaller = a.right - a.left <= b.right - b.left ? a : b;
            middleX = smaller.left + smaller.right;
            middleY = Math.max(a.top, b.top) + Math.min(a.bottom, b.bottom);
        } else {
            final ElementCorners smaller = a.bottom - a.top <= b.bottom - b.top ? a : b;
            middleX = Math.max(a.left, b.left) + Math.min(a.right, b.right);
            middleY = smaller.top + smaller.bottom;
        }
        final int scale = guiScale();
        final int length = LENGTH * dot(scale);
        final int thickness = LINKS.length * dot(scale);
        this.isAcross = isAcrossEdge;
        this.left = (middleX * scale - (isAcrossEdge ? length : thickness)) / 2;
        this.top = (middleY * scale - (isAcrossEdge ? thickness : length)) / 2;
    }

    void draw(final GuiGraphicsExtractor context, final int colour) {
        this.draw(context, 0.0F, 0.0F, 0.0F, 0.0F, colour);
    }

    /** The links come along the edge from both sides, so they cover no letter on their way. */
    void drawLinking(final GuiGraphicsExtractor context, final int colour, final long millis) {
        final float time = millis / (float) LINK_MILLIS;
        final float distance = linkingDistance(time);
        this.draw(
                context,
                this.isAcross ? -distance : 0.0F,
                this.isAcross ? 0.0F : -distance,
                this.isAcross ? distance : 0.0F,
                this.isAcross ? 0.0F : distance,
                linkingColour(time, colour));
    }

    /** From the place of the last {@link #place}, in the direction of the drag. */
    void tear(final long millis, final double x, final double y) {
        final double length = Math.hypot(x, y);
        this.startMillis = millis;
        this.dragX = length == 0.0 ? 0.0F : (float) (x / length);
        this.dragY = length == 0.0 ? 0.0F : (float) (y / length);
    }

    /** Whether there is still something to see. */
    boolean drawTorn(final GuiGraphicsExtractor context, final long now) {
        final long millis = now - this.startMillis;
        if (millis >= UNLINK_MILLIS) {
            return false;
        }
        final float time = millis / (float) UNLINK_MILLIS;
        final float strain = STRAIN * Ease.outCubic(Math.min(1.0F, time / SNAPPED));
        final float flight = Ease.outCubic(flight(time));
        // the link on the side that the drag goes to flies with it, the other one jumps back
        final boolean isSecondDragged = (this.isAcross ? this.dragX : this.dragY) >= 0.0F;
        final float side = isSecondDragged ? 1.0F : -1.0F;
        final float along = side * strain;
        final float draggedX = (this.isAcross ? along : 0.0F) + this.dragX * THROW * flight;
        final float draggedY = (this.isAcross ? 0.0F : along) + this.dragY * THROW * flight;
        final float back = -along - side * RECOIL * flight;
        final float backX = this.isAcross ? back : 0.0F;
        final float backY = this.isAcross ? 0.0F : back;
        final int colour = tornColour(time);
        if (isSecondDragged) {
            this.draw(context, backX, backY, draggedX, draggedY, colour);
        } else {
            this.draw(context, draggedX, draggedY, backX, backY, colour);
        }
        return true;
    }

    /** How far each link is from its place, below 0 while they are pushed into each other. */
    private static float linkingDistance(final float time) {
        return APART * (1.0F - Ease.outBack(time));
    }

    /** White until the links hook in, then a flash of blue that fades to the colour at rest. */
    private static int linkingColour(final float time, final int colour) {
        if (time < HOOKED) {
            return ARGB.multiplyAlpha(COLOUR, Math.min(1.0F, time * FADE_IN));
        }
        return ARGB.srgbLerp((time - HOOKED) / (1.0F - HOOKED), LINKED_COLOUR, colour);
    }

    /** Not blue, because the line that offers to link the element again can be behind it. */
    private static int tornColour(final float time) {
        return ARGB.multiplyAlpha(COLOUR, 1.0F - flight(time));
    }

    private static float flight(final float time) {
        return Math.max(0.0F, (time - SNAPPED) / (1.0F - SNAPPED));
    }

    private static int guiScale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    private static int dot(final int scale) {
        return (scale + 1) / 2;
    }

    /** Draws both links, each this many dots away from its place. */
    private void draw(
            final GuiGraphicsExtractor context,
            final float firstX,
            final float firstY,
            final float secondX,
            final float secondY,
            final int colour) {
        final int scale = guiScale();
        final int dot = dot(scale);
        // whole pixels, so that every dot keeps its size
        final int firstLeft = this.left + Math.round(firstX * dot);
        final int firstTop = this.top + Math.round(firstY * dot);
        final int secondLeft = this.left + Math.round(secondX * dot);
        final int secondTop = this.top + Math.round(secondY * dot);
        final boolean isWhole = firstLeft == secondLeft && firstTop == secondTop;
        context.pose().pushMatrix();
        context.pose().scale(1.0F / scale);
        for (int row = 0; row < LINKS.length; row++) {
            for (int column = 0; column < LENGTH; column++) {
                if (LINKS[row].charAt(column) == '#' && (isWhole || column != MIDDLE)) {
                    final boolean isFirst = column <= MIDDLE;
                    final int x =
                            (isFirst ? firstLeft : secondLeft)
                                    + (this.isAcross ? column : row) * dot;
                    final int y =
                            (isFirst ? firstTop : secondTop) + (this.isAcross ? row : column) * dot;
                    context.fill(x, y, x + dot, y + dot, colour);
                }
            }
        }
        context.pose().popMatrix();
    }
}
