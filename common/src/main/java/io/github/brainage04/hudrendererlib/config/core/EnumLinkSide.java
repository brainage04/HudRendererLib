package io.github.brainage04.hudrendererlib.config.core;

/** The side of another element that a linked element is on. */
public enum EnumLinkSide {
    NONE("None"),
    ABOVE("above"),
    BELOW("below"),
    LEFT("left of"),
    RIGHT("right of");

    private final String name;

    EnumLinkSide(final String name) {
        this.name = name;
    }

    public boolean isVertical() {
        return this == ABOVE || this == BELOW;
    }

    public EnumLinkSide opposite() {
        return switch (this) {
            case NONE -> NONE;
            case ABOVE -> BELOW;
            case BELOW -> ABOVE;
            case LEFT -> RIGHT;
            case RIGHT -> LEFT;
        };
    }

    @Override
    public String toString() {
        return this.name;
    }
}
