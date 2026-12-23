package io.github.brainage04.hudrendererlib.config.core;

/** What keeps a HUD element as wide as its longest numbers: nothing, spaces or leading zeros. */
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
