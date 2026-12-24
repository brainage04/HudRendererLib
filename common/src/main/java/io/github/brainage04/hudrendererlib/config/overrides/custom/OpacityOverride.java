package io.github.brainage04.hudrendererlib.config.overrides.custom;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class OpacityOverride {
    public boolean enabled;

    @ConfigEntry.BoundedDiscrete(max = HudRendererLib.MAX_OPACITY_PERCENT)
    public int value;

    public OpacityOverride(final boolean enabled, final int value) {
        this.enabled = enabled;
        this.value = value;
    }
}
