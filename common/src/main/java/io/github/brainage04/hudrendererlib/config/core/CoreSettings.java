package io.github.brainage04.hudrendererlib.config.core;

import io.github.brainage04.hudrendererlib.config.overrides.core.ElementOverrides;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextStyleOverride;
import io.github.brainage04.hudrendererlib.config.overrides.custom.LineSettings;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class CoreSettings {
    @ConfigEntry.Gui.Excluded public transient int elementId = CoreSettingsIdAssigner.nextId();

    /** How far the element is moved out of the way of the game's own HUD in this frame. */
    @ConfigEntry.Gui.Excluded public transient int shiftX;

    @ConfigEntry.Gui.Excluded public transient int shiftY;

    /** Whether the game's own HUD leaves no place for the element in this frame. */
    @ConfigEntry.Gui.Excluded public transient boolean hasNoRoom;

    @ConfigEntry.Gui.Excluded public transient boolean listsNamesAndValues;

    @ConfigEntry.Gui.Excluded public transient boolean placesItself;

    @ConfigEntry.Gui.Excluded public transient boolean movesAsRow;

    @ConfigEntry.Gui.Excluded public transient int leaveOutOrder;

    public final String elementName;

    public boolean enabled;
    public int x;
    public int y;
    public EnumElementAnchor elementAnchor;

    @ConfigEntry.Gui.CollapsibleObject
    public ElementOverrides elementOverrides = new ElementOverrides();

    public CoreSettings(
            final String elementName,
            final boolean enabled,
            final int x,
            final int y,
            final EnumElementAnchor elementAnchor) {
        this(elementName, enabled, x, y, elementAnchor, EnumNumberSpacingOverride.GLOBAL);
    }

    public CoreSettings(
            final String elementName,
            final boolean enabled,
            final int x,
            final int y,
            final EnumElementAnchor elementAnchor,
            final EnumNumberSpacingOverride numberSpacing) {
        this.elementName = elementName;

        this.enabled = enabled;
        this.x = x;
        this.y = y;
        this.elementAnchor = elementAnchor;
        this.elementOverrides.numberSpacing = numberSpacing;
        this.elementOverrides.textAlignment = EnumTextAlignmentOverride.GLOBAL;
        this.elementOverrides.textStyle = EnumTextStyleOverride.GLOBAL;
        this.elementOverrides.lines = new LineSettings();
    }

    /**
     * Without it Gson allocates through Unsafe and skips the field initialisers above (Gson 2.14.0
     * {@code ConstructorConstructor#newUnsafeAllocator}), so a config file that leaves {@code
     * elementOverrides} out would load it null. The name is only ever read from the file.
     */
    private CoreSettings() {
        this.elementName = null;
    }

    public boolean isComplete() {
        return this.elementName != null
                && this.elementAnchor != null
                && this.elementOverrides != null
                && this.elementOverrides.isComplete();
    }
}
