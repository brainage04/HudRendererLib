package io.github.brainage04.hudrendererlib.recording;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.TextList;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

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
                    }
                    return lines;
                }
            };

    static final IBasicCoreHudElement<Settings> DIRECTION =
            new IBasicCoreHudElement<>() {
                @Override
                public Settings getElementConfig() {
                    return config().direction;
                }

                @Override
                public TextList getLines() {
                    final TextList lines = new TextList();
                    final LocalPlayer player = Minecraft.getInstance().player;
                    if (player != null) {
                        lines.add("Yaw: " + Math.round(Mth.wrapDegrees(player.getYRot())));
                        lines.add("Pitch: " + Math.round(player.getXRot()));
                    }
                    return lines;
                }
            };

    private static final String CONFIG_NAME = "hudrendererlib-demo";

    /** Below the recorder's panel at the top left. */
    private static final int POSITION_Y = 10;

    private static final int APART_X = 130;
    private static final int APART_Y = 50;

    private DemoElements() {}

    /** Client thread. Every setting is the library's default afterwards. */
    static void register() {
        AutoConfig.getConfigHolder(HudRendererLibConfig.class)
                .setConfig(new HudRendererLibConfig());
        HudRendererLib.register(DemoConfig.class, GsonConfigSerializer::new);
        AutoConfig.getConfigHolder(DemoConfig.class).setConfig(new DemoConfig());
        HudRendererLib.registerHudElement(POSITION);
        HudRendererLib.registerHudElement(DIRECTION);
        save();
    }

    /** Client thread. Stacks both elements at the right, where the scoreboard comes up. */
    static void stackAtRight() {
        final CoreSettings position = settings(POSITION);
        position.elementAnchor = EnumElementAnchor.RIGHT;
        position.x = 0;
        position.y = 0;
        settings(DIRECTION).link.set(position.elementName, EnumLinkSide.BELOW);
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

    private static DemoConfig config() {
        return AutoConfig.getConfigHolder(DemoConfig.class).getConfig();
    }

    @Config(name = CONFIG_NAME)
    static final class DemoConfig implements ConfigData {
        private Settings position = new Settings("Position", 0, POSITION_Y);
        private Settings direction = new Settings("Direction", APART_X, APART_Y);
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
