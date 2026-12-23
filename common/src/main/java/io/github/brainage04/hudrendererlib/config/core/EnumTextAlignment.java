package io.github.brainage04.hudrendererlib.config.core;

/**
 * Where the name and the value of a line sit in their HUD element: at both edges, or together in
 * the middle, on the left or on the right. Automatic is both edges for a
 * list of names and values, and for other elements the side of the screen that they are anchored to.
 */
public enum EnumTextAlignment {
    AUTOMATIC("Automatic"),
    EDGES("Edges"),
    CENTER("Center"),
    LEFT("Left"),
    RIGHT("Right");

    private final String name;

    EnumTextAlignment(final String name) {
        this.name = name;
    }

    /** The alignment of an element at {@code anchor}, which is never Automatic. */
    public EnumTextAlignment in(
            final EnumElementAnchor anchor, final boolean listsNamesAndValues) {
        if (this != AUTOMATIC) {
            return this;
        }
        if (listsNamesAndValues) {
            return EDGES;
        }
        return switch (anchor) {
            case TOP_LEFT, LEFT, BOTTOM_LEFT -> LEFT;
            case TOP, CENTER, BOTTOM -> CENTER;
            case TOP_RIGHT, RIGHT, BOTTOM_RIGHT -> RIGHT;
        };
    }

    @Override
    public String toString() {
        return this.name;
    }
}
