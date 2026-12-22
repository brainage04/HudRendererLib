package io.github.brainage04.hudrendererlib;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.Gson;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.ConfigSerializer;
import me.shedaniel.autoconfig.serializer.PartitioningSerializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HudRendererLibRegisterTest {
    private static final int DEFAULT_LIMIT = 7;
    private static String file = "";

    @BeforeAll
    static void anEmptyFileDoesNotStopRegistration() {
        HudRendererLib.register(
                HudConfig.class,
                (definition, configClass) ->
                        new FileSerializer<>(configClass, () -> new HudConfig(DEFAULT_LIMIT)));
        assertDefaults(AutoConfig.getConfigHolder(HudConfig.class).getConfig());
    }

    @Test
    void anEmptyFileLoadsTheDefaults() {
        assertDefaults(load(""));
    }

    @Test
    void aMissingSectionLoadsItsDefaults() {
        assertDefaults(load("{ \"limit\": 7, \"keys\": null, \"limits\": null }"));
        assertDefaults(load("{ \"limit\": 7, \"keys\": { \"coreSettings\": null } }"));
    }

    @Test
    void aFileTheSerializerCannotReadLoadsTheDefaults() {
        assertDefaults(load("{ \"limits\": [null] }"));
    }

    @Test
    void aNumberGsonReadsButCannotWriteDoesNotStopTheGame() {
        load("{ \"scale\": NaN }");
        AutoConfig.getConfigHolder(HudConfig.class).save();
    }

    @Test
    void unknownEnumNamesLoadTheDefaultsAndKeepTheOtherValues() {
        final HudConfig config =
                load(
                        """
                        { "limit": 9, "keys": { "format": "Bohf", "coreSettings": {
                          "elementName": "Keys", "enabled": false, "x": -12, "y": 30,
                          "elementAnchor": "TOP_Left",
                          "elementOverrides": {
                            "padding": null,
                            "maxWidth": { "enabled": true, "value": 90 }
                          }
                        } } }
                        """);

        final CoreSettings settings = config.keys.coreSettings;
        assertEquals(EnumElementAnchor.TOP_RIGHT, settings.elementAnchor);
        assertEquals(EnumFormat.BOTH, config.keys.format);
        assertFalse(settings.elementOverrides.padding.enabled);
        assertEquals(9, config.limit);
        assertFalse(settings.enabled);
        assertEquals(-12, settings.x);
        assertEquals(30, settings.y);
        assertEquals(90, settings.elementOverrides.maxWidth.value);
    }

    @Test
    void brokenModulesOfAPartitionedConfigLoadTheirDefaults() {
        file = "";
        HudRendererLib.register(
                PartitionedConfig.class,
                PartitioningSerializer.<PartitionedConfig, Module>wrap(
                        (definition, moduleClass) ->
                                new FileSerializer<>(moduleClass, Module::new)));
        assertEquals(DEFAULT_LIMIT, partitionedLimits());

        file = "{ \"limits\": null }";
        AutoConfig.getConfigHolder(PartitionedConfig.class).load();
        assertEquals(DEFAULT_LIMIT, partitionedLimits());
    }

    @Test
    void loadedSettingsHaveTheirOwnIdsAndSavingKeepsThem() {
        HudRendererLib.register(
                ChildConfig.class,
                (definition, configClass) -> new FileSerializer<>(configClass, ChildConfig::new));
        file =
                """
                { "inherited": { "coreSettings": {} }, "child": { "coreSettings": {} },
                  "withoutDefault": { "coreSettings": {} } }
                """;
        final int shared = CoreSettingsIdAssigner.INVALID_ID;
        ParentConfig.SHARED.coreSettings.elementId = shared;
        final var holder = AutoConfig.getConfigHolder(ChildConfig.class);
        holder.load();

        final List<CoreSettings> settings = new ArrayList<>(holder.getConfig().settings());
        holder.load();
        settings.addAll(holder.getConfig().settings());
        settings.add(new CoreSettings("created", true, 0, 0, EnumElementAnchor.TOP_LEFT));
        final List<Integer> ids = settings.stream().map(each -> each.elementId).toList();
        assertEquals(settings.size(), Set.copyOf(ids).size());
        assertFalse(ids.contains(CoreSettingsIdAssigner.INVALID_ID));
        assertEquals(shared, ParentConfig.SHARED.coreSettings.elementId);

        holder.save();
        assertEquals(ids, settings.stream().map(each -> each.elementId).toList());
    }

    private static int partitionedLimits() {
        return AutoConfig.getConfigHolder(PartitionedConfig.class).getConfig().module.limits.length;
    }

    private static HudConfig load(final String json) {
        file = json;
        AutoConfig.getConfigHolder(HudConfig.class).load();
        return AutoConfig.getConfigHolder(HudConfig.class).getConfig();
    }

    private static void assertDefaults(final HudConfig config) {
        assertEquals(DEFAULT_LIMIT, config.limit);
        assertEquals(DEFAULT_LIMIT, config.limits.length);
        assertEquals(EnumFormat.BOTH, config.keys.format);
        assertEquals(EnumElementAnchor.TOP_RIGHT, config.keys.coreSettings.elementAnchor);
    }

    private record FileSerializer<T extends ConfigData>(Class<T> configClass, Supplier<T> defaults)
            implements ConfigSerializer<T> {
        @Override
        public void serialize(final T config) {
            new Gson().toJson(config);
        }

        @Override
        public T deserialize() {
            return new Gson().fromJson(file, this.configClass);
        }

        @Override
        public T createDefault() {
            return this.defaults.get();
        }
    }

    private enum EnumFormat {
        NONE,
        BOTH
    }

    @Config(name = "hudrendererlib-register-test")
    static final class HudConfig implements ConfigData {
        private int limit;
        private double scale;
        private final int[] limits;
        private final Element keys = new Element();

        private HudConfig(final int limit) {
            this.limit = limit;
            this.limits = new int[limit];
        }

        @Override
        public void validatePostLoad() {
            this.limit = Math.max(this.limit, this.limits.length);
        }
    }

    @Config(name = "hudrendererlib-partitioned-test")
    static final class PartitionedConfig extends PartitioningSerializer.GlobalData {
        private final Module module = new Module();
    }

    @Config(name = "module")
    static final class Module implements ConfigData {
        private int[] limits = new int[DEFAULT_LIMIT];

        @Override
        public void validatePostLoad() {
            this.limits = this.limits.clone();
        }
    }

    static final class Element implements ICoreSettingsContainer {
        CoreSettings coreSettings =
                new CoreSettings("Keys", true, 5, 5, EnumElementAnchor.TOP_RIGHT);
        EnumFormat format = EnumFormat.BOTH;

        @Override
        public CoreSettings getCoreSettings() {
            return this.coreSettings;
        }

        @Override
        public void setCoreSettings(final CoreSettings coreSettings) {
            this.coreSettings = coreSettings;
        }
    }

    static class ParentConfig implements ConfigData {
        static final NamedElement SHARED = new NamedElement();
        final NamedElement inherited = new NamedElement();
    }

    @Config(name = "hudrendererlib-id-test")
    static final class ChildConfig extends ParentConfig {
        final NamedElement child = new NamedElement();
        NamedElement withoutDefault;

        private List<CoreSettings> settings() {
            return List.of(
                    this.inherited.coreSettings,
                    this.child.coreSettings,
                    this.withoutDefault.coreSettings);
        }
    }

    static final class NamedElement implements ICoreSettingsContainer {
        NamedSettings coreSettings = new NamedSettings("Named");

        @Override
        public CoreSettings getCoreSettings() {
            return this.coreSettings;
        }

        @Override
        public void setCoreSettings(final CoreSettings coreSettings) {
            this.coreSettings = (NamedSettings) coreSettings;
        }
    }

    static final class NamedSettings extends CoreSettings {
        NamedSettings(final String name) {
            super(name, true, 0, 0, EnumElementAnchor.TOP_LEFT);
        }
    }
}
