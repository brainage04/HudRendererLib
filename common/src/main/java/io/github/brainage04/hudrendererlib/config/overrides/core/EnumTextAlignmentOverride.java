package io.github.brainage04.hudrendererlib.config.overrides.core;

import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import org.jetbrains.annotations.Nullable;

public enum EnumTextAlignmentOverride {
    GLOBAL("Global", null),
    AUTOMATIC(EnumTextAlignment.AUTOMATIC),
    EDGES(EnumTextAlignment.EDGES),
    CENTER(EnumTextAlignment.CENTER),
    LEFT(EnumTextAlignment.LEFT),
    RIGHT(EnumTextAlignment.RIGHT);

    private final String name;

    /** Null follows the global setting. */
    private final @Nullable EnumTextAlignment value;

    EnumTextAlignmentOverride(final EnumTextAlignment value) {
        this(value.toString(), value);
    }

    EnumTextAlignmentOverride(final String name, final @Nullable EnumTextAlignment value) {
        this.name = name;
        this.value = value;
    }

    public EnumTextAlignment or(final EnumTextAlignment global) {
        return this.value == null ? global : this.value;
    }

    @Override
    public String toString() {
        return this.name;
    }
}
