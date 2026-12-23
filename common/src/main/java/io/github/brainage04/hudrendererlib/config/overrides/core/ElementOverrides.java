package io.github.brainage04.hudrendererlib.config.overrides.core;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.overrides.custom.ColourOverride;
import io.github.brainage04.hudrendererlib.config.overrides.custom.LineSettings;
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

    // Both are null after a load from a config file without them, so that RepairingSerializer puts
    // the element's own defaults there. Without that repair they follow the global settings.
    @ConfigEntry.Gui.Tooltip public @Nullable EnumNumberSpacingOverride numberSpacing;

    @ConfigEntry.Gui.Tooltip public @Nullable EnumTextAlignmentOverride textAlignment;

    /** The lines that the element lists for its own settings. Null after such a load, too. */
    public @Nullable LineSettings lines;

    public LineSettings lines() {
        return this.lines == null ? LineSettings.NONE : this.lines;
    }

    public boolean isComplete() {
        return this.padding != null
                && this.maxWidth != null
                && this.textShadows != null
                && this.textColour != null
                && this.backdropOpacity != null;
    }
}
