package io.github.brainage04.hudrendererlib.recording;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.Locale;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Two elements of an imagined mod, because the library draws none of its own. */
final class DemoElements {
    static final IBasicCoreHudElement<Settings> POSITION =
            new IBasicCoreHudElement<>() {
                @Override
                public Settings getElementConfig() {
                    return config().position;
                }

                @Override
                public TextList getLines() {
                    final TextList lines = new TextList();
                    final LocalPlayer player = Minecraft.getInstance().player;
                    if (player != null) {
                        lines.add("X: " + player.getBlockX());
                        lines.add("Y: " + player.getBlockY());
                        lines.add("Z: " + player.getBlockZ());
                        lines.add("Facing: " + facing(player.getDirection()));
                        lines.add("Biome: " + biome(player));
                    }
                    return lines;
                }
            };

    static final IBasicCoreHudElement<Settings> HELD_ITEM =
            new IBasicCoreHudElement<>() {
                @Override
                public Settings getElementConfig() {
                    return config().heldItem;
                }

                @Override
                public TextList getLines() {
                    final TextList lines = new TextList();
                    final LocalPlayer player = Minecraft.getInstance().player;
                    if (player == null) {
                        return lines;
                    }
                    // In the off-hand scene the tool changes hands.
                    final ItemStack stack =
                            player.getMainHandItem().isEmpty()
                                    ? player.getOffhandItem()
                                    : player.getMainHandItem();
                    if (stack.isEmpty()) {
                        return lines;
                    }
                    lines.add(stack.getHoverName().getString());
                    lines.add(
                            "Durability: "
                                    + (stack.getMaxDamage() - stack.getDamageValue())
                                    + "/"
                                    + stack.getMaxDamage());
                    EnchantmentHelper.getEnchantmentsForCrafting(stack)
                            .entrySet()
                            .forEach(
                                    enchantment ->
                                            lines.add(
                                                    Enchantment.getFullname(
                                                                    enchantment.getKey(),
                                                                    enchantment.getIntValue())
                                                            .getString()));
                    return lines;
                }
            };

    private static final String CONFIG_NAME = "hudrendererlib-demo";

    private static final int POSITION_X = 190;
    private static final int POSITION_Y = -60;
    private static final int APART_X = 350;
    private static final int APART_Y = 20;

    /** The scoreboard hangs in the middle of the right edge. */
    private static final int STACK_AT_RIGHT_Y = -30;

    /**
     * Half the hotbar and the pixel by which the frame of the first slot stands out, both literals
     * in Hud.java:575-579 of 26.3.
     */
    private static final int HOTBAR_LEFT_OF_MIDDLE = 91 + 1;

    private DemoElements() {}

    /** Client thread. Every setting is the library's default afterwards. */
    static void register() {
        AutoConfig.getConfigHolder(HudRendererLibConfig.class)
                .setConfig(new HudRendererLibConfig());
        HudRendererLib.register(DemoConfig.class, GsonConfigSerializer::new);
        AutoConfig.getConfigHolder(DemoConfig.class).setConfig(new DemoConfig());
        HudRendererLib.registerHudElement(POSITION);
        HudRendererLib.registerHudElement(HELD_ITEM);
        save();
    }

    /** Client thread. Stacks both elements at the right, where the scoreboard comes up. */
    static void stackAtRight() {
        final CoreSettings position = settings(POSITION);
        position.elementAnchor = EnumElementAnchor.RIGHT;
        position.x = 0;
        position.y = STACK_AT_RIGHT_Y;
        settings(HELD_ITEM).link.set(position.elementName, EnumLinkSide.BELOW);
        save();
    }

    /** Client thread. Stacks both elements at the top, this far from the right side. */
    static void stackAtTop(final int distance) {
        final CoreSettings position = settings(POSITION);
        position.elementAnchor = EnumElementAnchor.TOP_RIGHT;
        position.x = -distance;
        position.y = HudRendererLib.DEFAULT_SCREEN_MARGIN;
        settings(HELD_ITEM).link.set(position.elementName, EnumLinkSide.BELOW);
        save();
    }

    /** Client thread. Stacks both elements where the subtitles come up. */
    static void stackAtSubtitles() {
        final CoreSettings position = settings(POSITION);
        position.elementAnchor = EnumElementAnchor.BOTTOM_RIGHT;
        position.x = -HudRendererLib.DEFAULT_SCREEN_MARGIN;
        position.y = -HudRendererLib.DEFAULT_SCREEN_MARGIN;
        settings(HELD_ITEM).link.set(position.elementName, EnumLinkSide.BELOW);
        save();
    }

    /**
     * Client thread. Takes the stack apart and puts one element where the off-hand slot comes up.
     */
    static void standBesideHotbar() {
        final CoreSettings position = settings(POSITION);
        position.elementAnchor = EnumElementAnchor.BOTTOM_RIGHT;
        position.x =
                -(HudRenderer.getScaledWidth() / 2
                        + HOTBAR_LEFT_OF_MIDDLE
                        + HudRendererLib.DEFAULT_SCREEN_MARGIN);
        position.y = -HudRendererLib.DEFAULT_SCREEN_MARGIN;
        final CoreSettings heldItem = settings(HELD_ITEM);
        heldItem.link.clear();
        heldItem.elementAnchor = EnumElementAnchor.LEFT;
        heldItem.x = APART_X;
        heldItem.y = APART_Y;
        save();
    }

    static CoreSettings settings(final IBasicCoreHudElement<Settings> element) {
        return element.getElementConfig().getCoreSettings();
    }

    /** Where the element was last drawn. */
    static ElementCorners corners(final IBasicCoreHudElement<Settings> element) {
        return HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings(element).elementId).corners;
    }

    private static void save() {
        ConfigUtils.saveConfigClasses();
        HudElementEditor.populateCoreSettingsElements();
    }

    private static String facing(final Direction direction) {
        return direction.getName().substring(0, 1).toUpperCase(Locale.ROOT)
                + direction.getName().substring(1);
    }

    private static String biome(final LocalPlayer player) {
        return player.level()
                .getBiome(player.blockPosition())
                .unwrapKey()
                .map(
                        key ->
                                Component.translatable(key.identifier().toLanguageKey("biome"))
                                        .getString())
                .orElse("");
    }

    private static DemoConfig config() {
        return AutoConfig.getConfigHolder(DemoConfig.class).getConfig();
    }

    @Config(name = CONFIG_NAME)
    static final class DemoConfig implements ConfigData {
        private Settings position = new Settings("Position", POSITION_X, POSITION_Y);
        private Settings heldItem = new Settings("Held Item", APART_X, APART_Y);
    }

    static final class Settings implements ICoreSettingsContainer {
        private CoreSettings coreSettings;

        private Settings(final String name, final int x, final int y) {
            this.coreSettings = new CoreSettings(name, true, x, y, EnumElementAnchor.LEFT);
        }

        @Override
        public CoreSettings getCoreSettings() {
            return this.coreSettings;
        }

        @Override
        public void setCoreSettings(final CoreSettings settings) {
            this.coreSettings = settings;
        }
    }
}
