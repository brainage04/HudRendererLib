package io.github.brainage04.hudrendererlib;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumTextStyle;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextStyleOverride;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.ConfigSerializer;
import me.shedaniel.autoconfig.serializer.PartitioningSerializer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HudRendererLibRegisterTest {
    private static final Logger LOGGER = (Logger) LogManager.getLogger(HudRendererLib.MOD_ID);
    private static final int DEFAULT_LIMIT = 7;
    private static final double DEFAULT_SCALE = 1.5;
    private static String file = "";
    private static String saved = "";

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
    void numbersGsonCannotWriteAreReplacedAndTheOtherValuesSaved() {
        for (String number : List.of("NaN", "Infinity", "-Infinity")) {
            final HudConfig config =
                    load(
                            """
                            { "scale": %1$s, "limit": 9, "limits": [1, 2], "scales": [9, %1$s, %1$s],
                              "named": { "kept": 4, "broken": %1$s },
                              "entries": [{ "size": %1$s }, null], "nested": [[3, %1$s]] }
                            """
                                    .formatted(number));
            saved = "";
            AutoConfig.getConfigHolder(HudConfig.class).save();
            final HudConfig written = new Gson().fromJson(saved, HudConfig.class);
            for (HudConfig each : List.of(config, written)) {
                assertEquals(DEFAULT_SCALE, each.scale);
                assertEquals(9, each.limit);
                assertEquals(2, each.limits.length);
                assertArrayEquals(new double[] {9, 2, 0}, each.scales);
                assertEquals(Map.of("kept", 4.0, "broken", 0.0), each.named);
                assertEquals(2, each.entries.size());
                assertNull(each.entries.getFirst().name());
                assertEquals(1, each.entries.getFirst().size());
                assertArrayEquals(new double[] {3, 6}, each.nested[0]);
                assertNull(each.entries.getLast());
            }
        }
    }

    @Test
    void aNumberThatBreaksAfterLoadingIsSavedAsItsDefault() {
        for (double number :
                new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            final HudConfig config = load("{ \"scale\": 3, \"limit\": 9 }");
            config.scale = number;
            saved = "";
            AutoConfig.getConfigHolder(HudConfig.class).save();
            final HudConfig written = new Gson().fromJson(saved, HudConfig.class);
            assertEquals(DEFAULT_SCALE, written.scale);
            assertEquals(9, written.limit);
        }
    }

    @Test
    void aValidFileLoadsWithoutCreatingTheDefaults() {
        final AtomicInteger defaultsCreated = new AtomicInteger();
        file = "{ \"limits\": [1, 2] }";
        HudRendererLib.register(
                NoDefaultsConfig.class,
                (definition, configClass) ->
                        new FileSerializer<>(
                                configClass,
                                () -> {
                                    defaultsCreated.incrementAndGet();
                                    return new NoDefaultsConfig(DEFAULT_LIMIT);
                                }));
        assertEquals(
                2, AutoConfig.getConfigHolder(NoDefaultsConfig.class).getConfig().limits.length);
        assertEquals(0, defaultsCreated.get());
    }

    @Test
    void aFileWithANullLoadsWhenTheDefaultsCannotBeCreated() {
        file = "{ \"limits\": [1, 2] }";
        HudRendererLib.register(
                NullableConfig.class,
                (definition, configClass) ->
                        new FileSerializer<>(
                                configClass,
                                () -> {
                                    throw new IllegalStateException("No constructor");
                                }));
        final NullableConfig config = AutoConfig.getConfigHolder(NullableConfig.class).getConfig();
        assertNull(config.name);
        assertEquals(2, config.limits.length);
    }

    @Test
    void aNumberNoGsonWritesDoesNotEmptyAFilePlainGsonCannotRead() {
        final Gson gson =
                new GsonBuilder()
                        .registerTypeAdapter(
                                Pattern.class,
                                (JsonSerializer<Pattern>)
                                        (pattern, type, context) ->
                                                new JsonPrimitive(pattern.pattern()))
                        .registerTypeAdapter(
                                Class.class,
                                (JsonSerializer<Class<?>>)
                                        (kind, type, context) -> new JsonPrimitive(kind.getName()))
                        .registerTypeAdapter(
                                Class.class,
                                (JsonDeserializer<Class<?>>) (json, type, context) -> Pattern.class)
                        .registerTypeAdapter(
                                Pattern.class,
                                (JsonDeserializer<Pattern>)
                                        (json, type, context) ->
                                                Pattern.compile(json.getAsString()))
                        .create();
        final String broken = "{ \"hidden\": \"zombie\", \"limit\": 4, \"scale\": NaN }";
        final AtomicReference<String> onDisk = new AtomicReference<>(broken);
        HudRendererLib.register(
                NumberConfig.class,
                (definition, configClass) -> new EmptyingSerializer(onDisk, gson));
        final var holder = AutoConfig.getConfigHolder(NumberConfig.class);
        assertEquals("zombie", holder.getConfig().hidden.pattern());
        final List<String> errors = new ArrayList<>();
        final AbstractAppender appender = collectLog(errors);
        try {
            holder.save();
        } finally {
            LOGGER.removeAppender(appender);
        }
        assertEquals(broken, onDisk.get());
        assertTrue(
                errors.stream()
                        .anyMatch(
                                error ->
                                        error.startsWith("Could not save")
                                                && error.contains("hudrendererlib-number-test")
                                                && error.contains(NumberConfig.class.getName())));

        holder.getConfig().scale = 2;
        holder.save();
        final NumberConfig saved = gson.fromJson(onDisk.get(), NumberConfig.class);
        assertEquals("zombie", saved.hidden.pattern());
        assertEquals(4, saved.limit);
        assertEquals(2, saved.scale);
    }

    @Test
    void anEmptyModuleBesideAnUnreadableOneDoesNotStopTheGame() {
        HudRendererLib.register(
                HalfEmptyConfig.class,
                PartitioningSerializer.<HalfEmptyConfig, ConfigData>wrap(
                        (definition, moduleClass) ->
                                definition.name().endsWith("/module")
                                        ? new MemorySerializer<>(null, Module::new)
                                        : new MemorySerializer<>(
                                                new HiddenModule(), HiddenModule::new)));
        assertEquals(
                DEFAULT_LIMIT,
                AutoConfig.getConfigHolder(HalfEmptyConfig.class).getConfig().module.limits.length);
    }

    @Test
    void aMissingSettingTheModValidatesLoadsTheDefaults() {
        final AtomicReference<ValidatedConfig> written = new AtomicReference<>();
        HudRendererLib.register(
                ValidatedConfig.class,
                (definition, configClass) ->
                        new MemorySerializer<>(
                                () -> {
                                    final ValidatedConfig broken = new ValidatedConfig();
                                    broken.module = null;
                                    return broken;
                                },
                                ValidatedConfig::new,
                                written));
        final var holder = AutoConfig.getConfigHolder(ValidatedConfig.class);
        assertEquals(DEFAULT_LIMIT, holder.getConfig().module.limits.length);
        assertNull(written.get());

        holder.load();
        assertEquals(DEFAULT_LIMIT, holder.getConfig().module.limits.length);
    }

    @Test
    void anUnreadableConfigIsValidatedOnceAfterOneTryOnACopy() {
        CountingConfig.allValidations = 0;
        HudRendererLib.register(
                CountingConfig.class,
                (definition, configClass) ->
                        new MemorySerializer<>(
                                CountingConfig::new, CountingConfig::new, new AtomicReference<>()));
        assertEquals(1, AutoConfig.getConfigHolder(CountingConfig.class).getConfig().validations);
        assertEquals(2, CountingConfig.allValidations);
    }

    @Test
    void aFiniteNumberTooLargeForADoubleIsKept() {
        final BigDecimal large = new BigDecimal("1e400");
        final BigConfig loaded = new BigConfig();
        loaded.large = large;
        loaded.scale = Double.NaN;
        HudRendererLib.register(
                BigConfig.class,
                (definition, configClass) -> new MemorySerializer<>(loaded, BigConfig::new));
        final BigConfig config = AutoConfig.getConfigHolder(BigConfig.class).getConfig();
        assertEquals(large, config.large);
        assertEquals(1, config.scale);
    }

    @Test
    void aConfigThatRefersToItselfLoadsAndSaves() {
        final CyclicConfig loaded = new CyclicConfig();
        loaded.child.parent = loaded;
        final MemorySerializer<CyclicConfig> serializer =
                new MemorySerializer<>(loaded, CyclicConfig::new);
        HudRendererLib.register(CyclicConfig.class, (definition, configClass) -> serializer);
        final var holder = AutoConfig.getConfigHolder(CyclicConfig.class);
        assertSame(loaded, holder.getConfig());
        serializer.written.set(null);
        holder.save();
        assertSame(loaded, serializer.written.get());
    }

    @Test
    void aSaveTheSerializerRefusesNamesTheConfig() {
        final List<String> errors = new ArrayList<>();
        final AbstractAppender appender = collectLog(errors);
        try {
            HudRendererLib.register(
                    RefusedConfig.class, (definition, configClass) -> new RefusingSerializer());
        } finally {
            LOGGER.removeAppender(appender);
        }
        assertTrue(
                errors.stream()
                        .anyMatch(
                                error ->
                                        error.startsWith("Could not save")
                                                && error.contains("hudrendererlib-refused-test")));
    }

    @Test
    void aRepairThatWouldDropSettingsKeepsTheLoadedConfig() {
        final SubclassConfig loaded = new SubclassConfig();
        loaded.scale = Double.NaN;
        final ExtraSettings settings = new ExtraSettings();
        settings.extra = 5;
        loaded.settings = settings;
        HudRendererLib.register(
                SubclassConfig.class,
                (definition, configClass) -> new MemorySerializer<>(loaded, SubclassConfig::new));
        assertSame(settings, AutoConfig.getConfigHolder(SubclassConfig.class).getConfig().settings);
    }

    @Test
    void aConfigPlainGsonCannotReadLoadsWithoutItsBrokenElements() {
        final Gson gson =
                new GsonBuilder()
                        .registerTypeAdapter(
                                Pattern.class,
                                (JsonDeserializer<Pattern>)
                                        (json, type, context) ->
                                                Pattern.compile(json.getAsString()))
                        .create();
        final List<String> warnings = new ArrayList<>();
        final AbstractAppender appender = collectLog(warnings);
        final AtomicReference<PatternConfig> onDisk =
                new AtomicReference<>(gson.fromJson("{}", PatternConfig.class));
        final ICoreHudElement<Element> element =
                new ICoreHudElement<>() {
                    @Override
                    public Element getElementConfig() {
                        return AutoConfig.getConfigHolder(PatternConfig.class).getConfig().keys;
                    }

                    @Override
                    public void render(
                            final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
                        throw new AssertionError("Rendered");
                    }
                };
        try {
            HudRendererLib.register(
                    PatternConfig.class, (definition, configClass) -> new CustomSerializer(onDisk));
            HudRenderer.REGISTERED_ELEMENTS.add(element);
            for (String keys :
                    List.of(
                            "null",
                            "{ \"coreSettings\": null }",
                            "{ \"coreSettings\": { \"elementName\": \"Pattern\", \"enabled\":"
                                    + " true } }",
                            "{ \"coreSettings\": { \"enabled\": true, \"elementAnchor\":"
                                    + " \"TOP_LEFT\" } }",
                            withOverrides("null"),
                            withOverrides("{ \"padding\": null }"),
                            withOverrides("{ \"maxWidth\": null }"),
                            withOverrides("{ \"textColour\": null }"),
                            withOverrides("{ \"backdropOpacity\": null }"))) {
                final String json = "{ \"hidden\": \"zombie\", \"keys\": " + keys + " }";
                onDisk.set(gson.fromJson(json, PatternConfig.class));
                ConfigUtils.loadConfigClasses();
                assertEquals(
                        "zombie",
                        AutoConfig.getConfigHolder(PatternConfig.class)
                                .getConfig()
                                .hidden
                                .pattern());
                HudRenderer.render(null, null, element);
                assertFalse(
                        HudElementEditor.CORE_SETTINGS_ELEMENTS.values().stream()
                                .anyMatch(
                                        each ->
                                                each.coreSettings.elementName == null
                                                        || "Pattern"
                                                                .equals(
                                                                        each.coreSettings
                                                                                .elementName)));
            }
            onDisk.set(new PatternConfig());
            onDisk.get().hidden = Pattern.compile("zombie");
            ConfigUtils.loadConfigClasses();
            assertThrows(AssertionError.class, () -> HudRenderer.render(null, null, element));
        } finally {
            HudRenderer.REGISTERED_ELEMENTS.remove(element);
            HudElementEditor.populateCoreSettingsElements();
            LOGGER.removeAppender(appender);
        }
        final List<String> skipped =
                warnings.stream().filter(warning -> warning.startsWith("HUD element")).toList();
        assertEquals(1, skipped.size());
        assertTrue(skipped.getFirst().contains(element.getClass().getName()));
        assertTrue(skipped.getFirst().contains("hudrendererlib-pattern-test"));
        assertTrue(skipped.getFirst().contains(PatternConfig.class.getName()));
        assertTrue(
                warnings.stream()
                        .anyMatch(
                                warning ->
                                        warning.contains("hudrendererlib-pattern-test")
                                                && warning.contains(
                                                        PatternConfig.class.getName())));
    }

    @Test
    void settingsPlainGsonCanWriteButNotReadAreKept() {
        final OneWayConfig onDisk = new OneWayConfig();
        onDisk.shape = new Square(4);
        onDisk.name = null;
        onDisk.kept = 9;
        HudRendererLib.register(
                OneWayConfig.class, (definition, configClass) -> new FixedSerializer(onDisk));
        assertSame(onDisk, AutoConfig.getConfigHolder(OneWayConfig.class).getConfig());
        assertEquals(9, onDisk.kept);
    }

    @Test
    void aSettingsSubclassGsonCannotConstructIsNamedInTheError() {
        final CoreSettings settings = new Gson().fromJson("{}", UnconstructableSettings.class);
        final ICoreSettingsContainer container = new Element();
        container.setCoreSettings(settings);
        final ICoreHudElement<ICoreSettingsContainer> element = () -> container;
        HudElementEditor.populateCoreSettingsElements();
        HudRenderer.REGISTERED_ELEMENTS.add(element);
        try {
            final IllegalStateException error =
                    assertThrows(
                            IllegalStateException.class,
                            HudElementEditor::populateCoreSettingsElements);
            assertTrue(error.getMessage().contains(UnconstructableSettings.class.getName()));
        } finally {
            HudRenderer.REGISTERED_ELEMENTS.remove(element);
            HudElementEditor.populateCoreSettingsElements();
        }
    }

    @Test
    void aFileFromBeforeNumberSpacingLoadsTheElementsOwnDefault() {
        final HudConfig config =
                load(
                        """
                        { "keys": { "coreSettings": {
                          "elementName": "Keys", "enabled": false, "x": -12, "y": 30,
                          "elementAnchor": "LEFT",
                          "elementOverrides": { "maxWidth": { "enabled": true, "value": 90 } }
                        } } }
                        """);

        final CoreSettings settings = config.keys.coreSettings;
        assertEquals(EnumNumberSpacingOverride.SPACES, settings.elementOverrides.numberSpacing);
        assertEquals(EnumTextAlignmentOverride.GLOBAL, settings.elementOverrides.textAlignment);
        assertEquals(EnumTextStyleOverride.GLOBAL, settings.elementOverrides.textStyle);
        assertEquals(-12, settings.x);
        assertEquals(90, settings.elementOverrides.maxWidth.value);
    }

    @Test
    void aGlobalFileFromBeforeTextStyleLoadsTheBackdrop() {
        for (int opacity : new int[] {0, 180}) {
            final HudRendererLibConfig old =
                    globalConfig(
                            "{ \"textShadows\": false, \"backdropOpacity\": %d }"
                                    .formatted(opacity));
            assertEquals(EnumTextStyle.BACKDROP, old.textStyle);
            assertEquals(HudRendererLib.DEFAULT_BACKDROP_OPACITY, old.textBackdropOpacity);
        }
    }

    @Test
    void aBackdropOpacityOfZeroIsKept() {
        final HudRendererLibConfig config = new HudRendererLibConfig();
        config.textBackdropOpacity = 0;
        assertEquals(0, globalConfig(new Gson().toJson(config)).textBackdropOpacity);
    }

    private static HudRendererLibConfig globalConfig(final String json) {
        return new Gson().fromJson(json, HudRendererLibConfig.class);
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
    void registeredElementsHaveTheirOwnIdsAndSavingKeepsThem() {
        HudRendererLib.register(
                ChildConfig.class,
                (definition, configClass) -> new FileSerializer<>(configClass, ChildConfig::new));
        final var holder = AutoConfig.getConfigHolder(ChildConfig.class);
        final List<ICoreHudElement<NamedElement>> elements =
                List.of(() -> holder.getConfig().inherited, () -> holder.getConfig().child);
        HudRenderer.REGISTERED_ELEMENTS.addAll(elements);
        ParentConfig.SHARED.coreSettings.elementId = CoreSettingsIdAssigner.INVALID_ID;
        file = "{ \"inherited\": { \"coreSettings\": {} }, \"child\": { \"coreSettings\": {} } }";
        try {
            ConfigUtils.loadConfigClasses();
            final List<Integer> first = ids(elements);
            ConfigUtils.saveConfigClasses();
            assertEquals(first, ids(elements));

            ConfigUtils.loadConfigClasses();
            final Set<Integer> all = new HashSet<>(first);
            all.addAll(ids(elements));
            assertEquals(2 * elements.size(), all.size());
            assertFalse(all.contains(CoreSettingsIdAssigner.INVALID_ID));
            assertEquals(
                    CoreSettingsIdAssigner.INVALID_ID, ParentConfig.SHARED.coreSettings.elementId);
        } finally {
            HudRenderer.REGISTERED_ELEMENTS.removeAll(elements);
        }
    }

    private static AbstractAppender collectLog(final List<String> messages) {
        final AbstractAppender appender =
                new AbstractAppender("collected", null, null, true, Property.EMPTY_ARRAY) {
                    @Override
                    public void append(final LogEvent event) {
                        messages.add(event.getMessage().getFormattedMessage());
                    }
                };
        appender.start();
        LOGGER.addAppender(appender);
        return appender;
    }

    private static String withOverrides(final String overrides) {
        return "{ \"coreSettings\": { \"elementName\": \"Pattern\", \"enabled\": true,"
                + " \"elementAnchor\": \"TOP_LEFT\", \"elementOverrides\": "
                + overrides
                + " } }";
    }

    private static List<Integer> ids(final List<ICoreHudElement<NamedElement>> elements) {
        return elements.stream()
                .map(element -> element.getElementConfig().getCoreSettings().elementId)
                .toList();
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
            saved = new Gson().toJson(config);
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

    private record Entry(String name, double size) {}

    /** A mod's own serializer, which reads a type that plain Gson cannot. */
    private record CustomSerializer(AtomicReference<PatternConfig> onDisk)
            implements ConfigSerializer<PatternConfig> {
        @Override
        public void serialize(final PatternConfig config) {}

        @Override
        public PatternConfig deserialize() {
            return this.onDisk.get();
        }

        @Override
        public PatternConfig createDefault() {
            return new PatternConfig();
        }
    }

    /** Empties the file before writing it, as Cloth Config's GsonConfigSerializer does. */
    private record EmptyingSerializer(AtomicReference<String> onDisk, Gson gson)
            implements ConfigSerializer<NumberConfig> {
        @Override
        public void serialize(final NumberConfig config) {
            this.onDisk.set("");
            this.onDisk.set(this.gson.toJson(config));
        }

        @Override
        public NumberConfig deserialize() {
            return this.gson.fromJson(this.onDisk.get(), NumberConfig.class);
        }

        @Override
        public NumberConfig createDefault() {
            return new NumberConfig();
        }
    }

    private record MemorySerializer<T extends ConfigData>(
            Supplier<T> loaded, Supplier<T> defaults, AtomicReference<T> written)
            implements ConfigSerializer<T> {
        MemorySerializer(final T loaded, final Supplier<T> defaults) {
            this(() -> loaded, defaults, new AtomicReference<>());
        }

        @Override
        public void serialize(final T config) {
            this.written.set(config);
        }

        @Override
        public T deserialize() {
            return this.loaded.get();
        }

        @Override
        public T createDefault() {
            return this.defaults.get();
        }
    }

    private static final class RefusingSerializer implements ConfigSerializer<RefusedConfig> {
        @Override
        public void serialize(final RefusedConfig config) throws SerializationException {
            throw new SerializationException(new IOException("Disk full"));
        }

        @Override
        public RefusedConfig deserialize() {
            return new RefusedConfig();
        }

        @Override
        public RefusedConfig createDefault() {
            return new RefusedConfig();
        }
    }

    private record FixedSerializer(OneWayConfig config) implements ConfigSerializer<OneWayConfig> {
        @Override
        public void serialize(final OneWayConfig config) {}

        @Override
        public OneWayConfig deserialize() {
            return this.config;
        }

        @Override
        public OneWayConfig createDefault() {
            return new OneWayConfig();
        }
    }

    private interface IShape {
        int sides();
    }

    private record Square(int sides) implements IShape {}

    private enum EnumFormat {
        NONE,
        BOTH
    }

    @Config(name = "hudrendererlib-register-test")
    static final class HudConfig implements ConfigData {
        private int limit;
        private double scale = DEFAULT_SCALE;
        private double[] scales = {1, 2};
        private Map<String, Double> named = new HashMap<>();
        private double[][] nested = {{5, 6}};
        private List<Entry> entries = List.of(new Entry("default", 1));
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
                new CoreSettings(
                        "Keys",
                        true,
                        5,
                        5,
                        EnumElementAnchor.TOP_RIGHT,
                        EnumNumberSpacingOverride.SPACES);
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

    @Config(name = "hudrendererlib-no-defaults-test")
    static final class NoDefaultsConfig implements ConfigData {
        private final int[] limits;

        NoDefaultsConfig(final int limit) {
            this.limits = new int[limit];
        }
    }

    @Config(name = "hudrendererlib-nullable-test")
    static final class NullableConfig implements ConfigData {
        private final int[] limits;
        private String name;

        NullableConfig(final int limit) {
            this.limits = new int[limit];
        }
    }

    @Config(name = "hudrendererlib-one-way-test")
    static final class OneWayConfig implements ConfigData {
        private IShape shape;
        private String name = "default";
        private int kept;
    }

    static final class ExtraSettings extends CoreSettings {
        private int extra;

        ExtraSettings() {
            super("Extra", true, 0, 0, EnumElementAnchor.TOP_LEFT);
        }
    }

    @Config(name = "hudrendererlib-half-empty-test")
    static final class HalfEmptyConfig extends PartitioningSerializer.GlobalData {
        private final HiddenModule hidden = new HiddenModule();
        private final Module module = new Module();
    }

    @Config(name = "hidden")
    static final class HiddenModule implements ConfigData {
        private final Pattern hidden = Pattern.compile("");
    }

    @Config(name = "hudrendererlib-validated-test")
    static final class ValidatedConfig implements ConfigData {
        private final Pattern hidden = Pattern.compile("");
        private Module module = new Module();

        @Override
        public void validatePostLoad() {
            this.module.validatePostLoad();
        }
    }

    @Config(name = "hudrendererlib-counting-test")
    static final class CountingConfig implements ConfigData {
        private final Pattern hidden = Pattern.compile("");
        private static int allValidations;
        private int validations;

        @Override
        public void validatePostLoad() {
            this.validations++;
            allValidations++;
        }
    }

    @Config(name = "hudrendererlib-big-test")
    static final class BigConfig implements ConfigData {
        private BigDecimal large = BigDecimal.ONE;
        private double scale = 1;
    }

    @Config(name = "hudrendererlib-cyclic-test")
    static final class CyclicConfig implements ConfigData {
        private final Child child = new Child();
    }

    static final class Child {
        private CyclicConfig parent;
    }

    @Config(name = "hudrendererlib-refused-test")
    static final class RefusedConfig implements ConfigData {}

    @Config(name = "hudrendererlib-subclass-test")
    static final class SubclassConfig implements ConfigData {
        private double scale = 1;
        private CoreSettings settings = new ExtraSettings();
    }

    @Config(name = "hudrendererlib-number-test")
    static final class NumberConfig implements ConfigData {
        private Class<?> kind = Pattern.class;
        private Pattern hidden = Pattern.compile("");
        private int limit;
        private double scale = 1;
    }

    @Config(name = "hudrendererlib-pattern-test")
    static final class PatternConfig implements ConfigData {
        private Pattern hidden;
        private Element keys = new Element();
    }

    static final class UnconstructableSettings extends CoreSettings {
        UnconstructableSettings(final String name) {
            super(name, true, 0, 0, EnumElementAnchor.TOP_LEFT);
        }
    }

    static final class NamedSettings extends CoreSettings {
        private NamedSettings() {
            this("Named");
        }

        NamedSettings(final String name) {
            super(name, true, 0, 0, EnumElementAnchor.TOP_LEFT);
        }
    }
}
