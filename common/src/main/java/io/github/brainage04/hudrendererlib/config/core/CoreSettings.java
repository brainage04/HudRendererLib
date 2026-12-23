package io.github.brainage04.hudrendererlib.config.core;

import io.github.brainage04.hudrendererlib.config.overrides.core.ElementOverrides;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class CoreSettings {
    @ConfigEntry.Gui.Excluded public transient int elementId = CoreSettingsIdAssigner.nextId();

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
        // an element in the middle of the screen stays small when its names and values meet
        this.elementOverrides.textAlignment =
                switch (elementAnchor) {
                    case TOP, CENTER, BOTTOM -> EnumTextAlignmentOverride.CENTER;
                    default -> EnumTextAlignmentOverride.GLOBAL;
                };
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
