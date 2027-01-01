package io.github.brainage04.hudrendererlib.config.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.DummyConfigSerializer;
import org.junit.jupiter.api.Test;

class CoreSettingsGsonTest {
    // The Gson that Cloth Config's GsonConfigSerializer(Config, Class) builds (cloth-config
    // 26.3.159).
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    @Test
    void aFileWithoutElementOverridesUsesTheGlobalPadding() {
        final HudRendererLibConfig global =
                AutoConfig.register(HudRendererLibConfig.class, DummyConfigSerializer::new)
                        .getConfig();
        final CoreSettings settings =
                GSON.fromJson(
                        """
                        { "elementName": "Fishing", "enabled": true, "x": 4, "y": 4,
                          "elementAnchor": "TOP_LEFT" }
                        """,
                        CoreSettings.class);
        settings.elementOverrides.padding.value = global.elementPadding + 1;
        assertEquals(global.elementPadding, HudRendererLib.getPadding(settings));
    }
}
