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

    /** The last frame in which the game drew the layer of the element. */
    @ConfigEntry.Gui.Excluded public transient int extractedFrame;

    /** Whether the game's own HUD leaves no place for the element in this frame. */
    @ConfigEntry.Gui.Excluded public transient boolean hasNoRoom;

    /** Set by an element that puts itself this far to the right of its position. */
    @ConfigEntry.Gui.Excluded public transient int offsetX;

    /** The width of the text that a linked element shares with its stack, or 0. */
    @ConfigEntry.Gui.Excluded public transient int stackWidth;

    /** The width that the lines of a linked element need without {@link #stackWidth}, or 0. */
    @ConfigEntry.Gui.Excluded public transient int ownWidth;

    /** The anchor of the stack that the element is linked into, or its own. */
    @ConfigEntry.Gui.Excluded public transient EnumElementAnchor stackAnchor;

    @ConfigEntry.Gui.Excluded public transient boolean listsNamesAndValues;

    @ConfigEntry.Gui.Excluded public transient boolean placesItself;

    @ConfigEntry.Gui.Excluded public transient boolean movesAsRow;

    @ConfigEntry.Gui.Excluded public transient boolean keepsOwnWidth;

    @ConfigEntry.Gui.Excluded public transient boolean startsBelowCrosshair;

    @ConfigEntry.Gui.Excluded public transient int leaveOutOrder;

    public final String elementName;

    public boolean enabled;
    public int x;
    public int y;
    public EnumElementAnchor elementAnchor;

    /** Changed in the element editor. A linked element does not use its own position. */
    @ConfigEntry.Gui.Excluded public ElementLink link = new ElementLink();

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

    /** Links the element to {@code element} by default, which is another one's name. */
    public CoreSettings linkedTo(final String element, final EnumLinkSide side) {
        this.link.set(element, side);
        return this;
    }

    /** The anchor that the element is drawn by. */
    public EnumElementAnchor drawnAnchor() {
        return this.stackAnchor == null ? this.elementAnchor : this.stackAnchor;
    }

    public boolean isComplete() {
        return this.elementName != null
                && this.link != null
                && this.link.element != null
                && this.link.side != null
                && this.elementAnchor != null
                && this.elementOverrides != null
                && this.elementOverrides.isComplete();
    }
}
