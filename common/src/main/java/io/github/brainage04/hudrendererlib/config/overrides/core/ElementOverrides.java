package io.github.brainage04.hudrendererlib.config.overrides.core;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.overrides.custom.ColourOverride;
import io.github.brainage04.hudrendererlib.config.overrides.custom.OpacityOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("CanBeFinal")
public class ElementOverrides {
    // todo: create generic override class with custom gui handlers
    @ConfigEntry.Gui.CollapsibleObject
    public IntegerOverride padding = new IntegerOverride(false, 2);

    @ConfigEntry.Gui.CollapsibleObject
    public IntegerOverride maxWidth = new IntegerOverride(false, 0);

    @ConfigEntry.Gui.CollapsibleObject
    public BooleanOverride textShadows = new BooleanOverride(false, true);

    @ConfigEntry.Gui.CollapsibleObject
    public ColourOverride textColour =
            new ColourOverride(false, HudRendererLib.DEFAULT_TEXT_COLOUR);

    @ConfigEntry.Gui.CollapsibleObject
    public OpacityOverride backdropOpacity =
            new OpacityOverride(false, HudRendererLib.DEFAULT_BACKDROP_OPACITY);

    /**
     * Null after a load from a config file without it, so that {@code RepairingSerializer} puts the
     * element's own default there. Without that repair it follows the global setting.
     */
    @ConfigEntry.Gui.Tooltip public @Nullable EnumNumberSpacingOverride numberSpacing;

    public EnumTextAlignmentOverride textAlignment = EnumTextAlignmentOverride.GLOBAL;

    public boolean isComplete() {
        return this.padding != null
                && this.maxWidth != null
                && this.textShadows != null
                && this.textColour != null
                && this.backdropOpacity != null
                && this.textAlignment != null;
    }
}
