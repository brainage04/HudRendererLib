package io.github.brainage04.hudrendererlib.config.core;

public enum EnumElementAnchor {
    TOP_LEFT("Top Left"),
    TOP("Top"),
    TOP_RIGHT("Top Right"),
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
    BOTTOM_LEFT("Bottom Left"),
    BOTTOM("Bottom"),
    BOTTOM_RIGHT("Bottom Right");

    private final String name;

    EnumElementAnchor(final String name) {
        this.name = name;
    }

    /** Where a box starts when {@code free} is the width of the screen that it leaves. */
    public int offsetX(final int free) {
        return this.isRight() ? free : this.isLeft() ? 0 : Math.floorDiv(free, 2);
    }

    /** Where a box starts when {@code free} is the height of the screen that it leaves. */
    public int offsetY(final int free) {
        return this.isBottom() ? free : this.isTop() ? 0 : Math.floorDiv(free, 2);
    }

    public boolean isTop() {
        return this == TOP_LEFT || this == TOP || this == TOP_RIGHT;
    }

    public boolean isBottom() {
        return this == BOTTOM_LEFT || this == BOTTOM || this == BOTTOM_RIGHT;
    }

    public boolean isLeft() {
        return this == TOP_LEFT || this == LEFT || this == BOTTOM_LEFT;
    }

    public boolean isRight() {
        return this == TOP_RIGHT || this == RIGHT || this == BOTTOM_RIGHT;
    }

    @Override
    public String toString() {
        return this.name;
    }
}
