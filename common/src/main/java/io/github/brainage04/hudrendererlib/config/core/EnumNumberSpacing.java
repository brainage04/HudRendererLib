package io.github.brainage04.hudrendererlib.config.core;

/** What keeps the numbers of a HUD element's lines in columns: nothing, spaces or leading zeros. */
public enum EnumNumberSpacing {
    OFF("Off"),
    SPACES("Spaces"),
    FILL("Fill");

    private final String name;

    EnumNumberSpacing(final String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return this.name;
    }
}
