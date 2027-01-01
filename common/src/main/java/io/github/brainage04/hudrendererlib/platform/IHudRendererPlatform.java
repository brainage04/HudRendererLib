package io.github.brainage04.hudrendererlib.platform;

import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.EnumVanillaHudLayer;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Loader-specific registrations required by HudRendererLib's shared client implementation. */
public interface IHudRendererPlatform {
    void registerClientCommand(String literal, Consumer<Minecraft> action);

    void registerKeyCategory(KeyMapping.Category category);

    void registerKeyMapping(KeyMapping keyMapping);

    void registerEndClientTick(Consumer<Minecraft> listener);

    /**
     * Draws {@code element} just before or after {@code anchor}, under the same conditions the game
     * draws {@code anchor} itself (F1, game mode, ...).
     */
    void registerHudElement(
            EnumVanillaHudLayer anchor, boolean before, Identifier id, ICoreHudElement<?> element);
}
