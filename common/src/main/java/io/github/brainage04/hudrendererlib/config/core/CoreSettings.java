package io.github.brainage04.hudrendererlib.config.core;

import io.github.brainage04.hudrendererlib.config.overrides.core.ElementOverrides;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class CoreSettings {
    /** Read it through {@link #elementId()}, which also covers settings Gson built. */
    @ConfigEntry.Gui.Excluded
    public transient int elementId = CoreSettingsIdAssigner.nextId();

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
     * Unique to this instance. Assigned here when it is missing, because Gson skips the
     * constructors of a subclass that has no no-argument one.
     */
    public int elementId() {
        if (this.elementId == CoreSettingsIdAssigner.INVALID_ID) {
            this.elementId = CoreSettingsIdAssigner.nextId();
        }
        return this.elementId;
    }
}
