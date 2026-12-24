package io.github.brainage04.hudrendererlib.config.core;

/** What keeps the text of an element readable on a bright background. */
public enum EnumTextStyle {
    /** The game's own shadow. */
    SHADOW("Shadow"),
    /** The outline of a glowing sign. */
    OUTLINE("Outline"),
    /** A see-through box behind the element, as dark as Backdrop Opacity, and the shadow. */
    BACKDROP("Backdrop");

    private final String name;

    EnumTextStyle(final String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return this.name;
    }
}
