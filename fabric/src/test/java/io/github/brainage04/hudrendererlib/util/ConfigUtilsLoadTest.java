package io.github.brainage04.hudrendererlib.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.ConfigData;
import org.junit.jupiter.api.Test;

class ConfigUtilsLoadTest {
    // The Gson that Cloth Config's GsonConfigSerializer(Config, Class) builds (cloth-config
    // 26.3.159).
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    @Test
    void aValidFileLoadsUnchanged() {
        final String saved =
                """
                {
                  "keys": {
                    "coreSettings": {
                      "elementName": "Keys",
                      "enabled": false,
                      "x": -12,
                      "y": 30,
                      "elementAnchor": "BOTTOM_LEFT",
                      "elementOverrides": {
                        "padding": { "enabled": true, "value": 4 },
                        "maxWidth": { "enabled": true, "value": 120 },
                        "textShadows": { "enabled": true, "value": false },
                        "textColour": { "enabled": true, "value": 255 },
                        "backdropOpacity": { "enabled": true, "value": 50 }
                      }
                    }
                  }
                }
                """;

        final TestConfig config = load(saved);

        final CoreSettings settings = config.keys.coreSettings;
        assertFalse(settings.enabled);
        assertEquals(-12, settings.x);
        assertEquals(30, settings.y);
        assertEquals(EnumElementAnchor.BOTTOM_LEFT, settings.elementAnchor);
        assertTrue(settings.elementOverrides.padding.enabled);
        assertEquals(4, settings.elementOverrides.padding.value);
        assertEquals(120, settings.elementOverrides.maxWidth.value);
        assertFalse(settings.elementOverrides.textShadows.value);
        assertEquals(255, settings.elementOverrides.textColour.value);
        assertEquals(50, settings.elementOverrides.backdropOpacity.value);
    }

    @Test
    void aMisspeltAnchorFallsBackToTheElementDefault() {
        // Gson reads an enum name it does not know as null, and every frame switches on the anchor.
        final TestConfig config =
                load(
                        """
                        { "keys": { "coreSettings": {
                          "elementName": "Keys", "enabled": true, "x": 3, "y": 4,
                          "elementAnchor": "TOP_Left"
                        } } }
                        """);

        assertEquals(EnumElementAnchor.TOP_RIGHT, config.keys.coreSettings.elementAnchor);
        assertEquals(3, config.keys.coreSettings.x);
        assertEquals(4, config.keys.coreSettings.y);
    }

    @Test
    void nullOverridesFallBackToTheDefaults() {
        TestConfig config =
                load(
                        """
                        { "keys": { "coreSettings": {
                          "elementName": "Keys", "enabled": true, "x": 3, "y": 4,
                          "elementAnchor": "TOP_LEFT", "elementOverrides": null
                        } } }
                        """);
        assertNotNull(config.keys.coreSettings.elementOverrides);
        assertNotNull(config.keys.coreSettings.elementOverrides.padding);

        config =
                load(
                        """
                        { "keys": { "coreSettings": {
                          "elementName": "Keys", "enabled": true, "x": 3, "y": 4,
                          "elementAnchor": "TOP_LEFT",
                          "elementOverrides": {
                            "padding": null,
                            "maxWidth": { "enabled": true, "value": 90 }
                          }
                        } } }
                        """);
        assertNotNull(config.keys.coreSettings.elementOverrides.padding);
        assertEquals(90, config.keys.coreSettings.elementOverrides.maxWidth.value);
    }

    @Test
    void nullElementSettingsFallBackToTheDefaults() {
        TestConfig config = load("{ \"keys\": { \"coreSettings\": null } }");
        assertNotNull(config.keys.coreSettings);
        assertEquals(EnumElementAnchor.TOP_RIGHT, config.keys.coreSettings.elementAnchor);

        config = load("{ \"keys\": null }");
        assertNotNull(config.keys);
        assertNotNull(config.keys.coreSettings);
    }

    private static TestConfig load(final String json) {
        final TestConfig config = GSON.fromJson(json, TestConfig.class);
        ConfigUtils.onLoad(null, config);
        return config;
    }

    private static final class TestConfig implements ConfigData {
        TestElement keys = new TestElement();
    }

    private static final class TestElement implements ICoreSettingsContainer {
        CoreSettings coreSettings =
                new CoreSettings("Keys", true, 5, 5, EnumElementAnchor.TOP_RIGHT);

        @Override
        public CoreSettings getCoreSettings() {
            return this.coreSettings;
        }

        @Override
        public void setCoreSettings(final CoreSettings coreSettings) {
            this.coreSettings = coreSettings;
        }
    }
}
