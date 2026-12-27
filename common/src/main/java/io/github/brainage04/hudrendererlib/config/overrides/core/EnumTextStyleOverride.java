package io.github.brainage04.hudrendererlib.config.overrides.core;

import io.github.brainage04.hudrendererlib.config.core.EnumTextStyle;
import org.jetbrains.annotations.Nullable;

public enum EnumTextStyleOverride {
    GLOBAL("Global", null),
    SHADOW(EnumTextStyle.SHADOW),
    OUTLINE(EnumTextStyle.OUTLINE),
    BACKDROP(EnumTextStyle.BACKDROP);

    private final String name;

    /** Null follows the global setting. */
    private final @Nullable EnumTextStyle value;

    EnumTextStyleOverride(final EnumTextStyle value) {
        this(value.toString(), value);
    }

    EnumTextStyleOverride(final String name, final @Nullable EnumTextStyle value) {
        this.name = name;
        this.value = value;
    }

    public EnumTextStyle or(final EnumTextStyle global) {
        return this.value == null ? global : this.value;
    }

    @Override
    public String toString() {
        return this.name;
    }
}
