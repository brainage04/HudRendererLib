package io.github.brainage04.hudrendererlib.config.core;

/**
 * Where the name and the value of a line sit in their HUD element: at both edges, meeting in the
 * middle, both on the left or both on the right.
 */
public enum EnumTextAlignment {
    EDGES("Edges"),
    CENTER("Center"),
    LEFT("Left"),
    RIGHT("Right");

    private final String name;

    EnumTextAlignment(final String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return this.name;
    }
}
