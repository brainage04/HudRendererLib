package io.github.brainage04.hudrendererlib.config.core;

/** Where lines that are narrower than their HUD element start. */
public enum EnumTextAlignment {
    LEFT("Left"),
    CENTER("Center"),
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
