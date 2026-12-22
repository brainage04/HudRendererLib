package io.github.brainage04.hudrendererlib.config.core;

import io.github.brainage04.hudrendererlib.config.overrides.core.ElementOverrides;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class CoreSettings {
    @ConfigEntry.Gui.Excluded private transient int elementId;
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
        this.elementName = elementName;

        this.enabled = enabled;
        this.x = x;
        this.y = y;
        this.elementAnchor = elementAnchor;
    }

    /**
     * Without it Gson allocates through Unsafe and skips the field initialisers above (Gson 2.14.0
     * {@code ConstructorConstructor#newUnsafeAllocator}), so a config file that leaves {@code
     * elementOverrides} out would load it null. The name is only ever read from the file.
     */
    private CoreSettings() {
        this.elementName = null;
    }

    /**
     * Unique to this instance. Assigned on first use, because Gson skips the constructors of a
     * subclass that has no no-argument one.
     */
    public int elementId() {
        if (this.elementId == CoreSettingsIdAssigner.INVALID_ID) {
            this.elementId = CoreSettingsIdAssigner.nextId();
        }
        return this.elementId;
    }
}
