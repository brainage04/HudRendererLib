package io.github.brainage04.hudrendererlib.util;

import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import me.shedaniel.autoconfig.AutoConfigClient;
import me.shedaniel.autoconfig.ConfigData;
import net.minecraft.client.Minecraft;

public class ScreenUtils {
    public static void openConfig(
            final Minecraft client, final Class<? extends ConfigData> configClass) {
        client.setScreenAndShow(
                AutoConfigClient.getConfigScreen(configClass, client.gui.screen()).get());
    }

    public static void openElementEditor(final Minecraft client) {
        client.setScreenAndShow(new HudElementEditor());
    }
}
