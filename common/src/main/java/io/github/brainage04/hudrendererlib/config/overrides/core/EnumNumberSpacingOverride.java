package io.github.brainage04.hudrendererlib.config.overrides.core;

import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import org.jetbrains.annotations.Nullable;

public enum EnumNumberSpacingOverride {
    GLOBAL("Global", null),
    OFF(EnumNumberSpacing.OFF),
    SPACES(EnumNumberSpacing.SPACES),
    FILL(EnumNumberSpacing.FILL);

    private final String name;

    /** Null follows the global setting. */
    private final @Nullable EnumNumberSpacing value;

    EnumNumberSpacingOverride(final EnumNumberSpacing value) {
        this(value.toString(), value);
    }

    EnumNumberSpacingOverride(final String name, final @Nullable EnumNumberSpacing value) {
        this.name = name;
        this.value = value;
    }

    public EnumNumberSpacing or(final EnumNumberSpacing global) {
        return this.value == null ? global : this.value;
    }

    @Override
    public String toString() {
        return this.name;
    }
}
