package io.github.brainage04.hudrendererlib.hud.core;

import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.util.EnumVanillaHudLayer;
import io.github.brainage04.hudrendererlib.util.LayerInfo;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public interface ICoreHudElement<T extends ICoreSettingsContainer> {
    T getElementConfig();

    /** Whether Automatic puts the names and values of this element at its two edges. */
    default boolean listsNamesAndValues() {
        return false;
    }

    default LayerInfo getLayerInfo() {
        return new LayerInfo(EnumVanillaHudLayer.CHAT, true);
    }

    default void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        HudRenderer.render(graphics, deltaTracker, this);
    }

    default void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {}
}
