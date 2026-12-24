package io.github.brainage04.hudrendererlib.config.core;

import io.github.brainage04.hudrendererlib.hud.core.LinkedLayout;

public class CoreSettingsElement {
    /** Where the element was last drawn. */
    public ElementCorners corners;

    public final CoreSettings coreSettings;

    /** The size and the place of the element. */
    public final LinkedLayout.Node node;

    public CoreSettingsElement(final ElementCorners corners, final LinkedLayout.Node node) {
        this.corners = corners;
        this.coreSettings = node.settings();
        this.node = node;
    }
}
