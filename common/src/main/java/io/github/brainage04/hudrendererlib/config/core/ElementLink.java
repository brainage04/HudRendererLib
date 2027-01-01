package io.github.brainage04.hudrendererlib.config.core;

/** The element that another one hangs on. An element without a link has the side NONE. */
@SuppressWarnings("CanBeFinal") // Gson writes the fields
public class ElementLink {
    /** The {@link CoreSettings#elementName} of the other element. */
    public String element = "";

    public EnumLinkSide side = EnumLinkSide.NONE;

    public void set(final String newElement, final EnumLinkSide newSide) {
        this.element = newElement;
        this.side = newSide;
    }

    public void clear() {
        this.set("", EnumLinkSide.NONE);
    }
}
