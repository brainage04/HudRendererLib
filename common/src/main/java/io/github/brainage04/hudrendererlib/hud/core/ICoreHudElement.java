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

    /**
     * Whether the element keeps clear of the others and of {@link VanillaHud#collectDrawn} itself.
     * It is then never moved, and the others do not make room for it.
     */
    default boolean placesItself() {
        return false;
    }

    /**
     * Whether the game's own HUD moves this element together with the others of its anchor that
     * start level with it and return {@code true} here too.
     */
    default boolean movesAsRow() {
        return false;
    }

    /**
     * When the game's own HUD leaves too little room for a block of elements, the one with the
     * highest number is left out first. Among equals it is the one at the end that grows.
     */
    default int leaveOutOrder() {
        return 0;
    }

    default LayerInfo getLayerInfo() {
        return new LayerInfo(EnumVanillaHudLayer.CHAT, true);
    }

    default void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        HudRenderer.render(graphics, deltaTracker, this);
    }

    default void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {}
}
