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
     * Whether the element is not widened to the widest one of its stack. It is then at the side of
     * the stack that its anchor is on.
     */
    default boolean keepsOwnWidth() {
        return false;
    }

    /**
     * Whether the element starts one screen margin below the crosshair while its anchor is Center,
     * whatever its height. Its Y coordinate moves it from there.
     */
    default boolean startsBelowCrosshair() {
        return false;
    }

    /**
     * When a stack of elements has too little room, the one with the highest number gets shorter
     * and is left out first. Among equals it is the one at the end that grows.
     */
    default int leaveOutOrder() {
        return 0;
    }

    /**
     * The least height of the element's box in which it still shows something, when {@code
     * fullHeight} shows everything. An element that can get shorter returns less.
     */
    default int leastHeight(final int fullHeight) {
        return fullHeight;
    }

    /**
     * The height that the box has when it may be {@code maxHeight} high, which is at least {@link
     * #leastHeight}. {@link HudRenderer#place} then returns a box of this height.
     */
    default int heightWithin(final int fullHeight, final int maxHeight) {
        return Math.min(fullHeight, maxHeight);
    }

    default LayerInfo getLayerInfo() {
        return new LayerInfo(EnumVanillaHudLayer.CHAT, true);
    }

    default void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        HudRenderer.render(graphics, deltaTracker, this);
    }

    default void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {}
}
