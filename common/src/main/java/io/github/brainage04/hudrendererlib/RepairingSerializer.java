package io.github.brainage04.hudrendererlib;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.ElementOverrides;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.serializer.ConfigSerializer;
import me.shedaniel.autoconfig.util.Utils;

/**
 * Puts the defaults back wherever a config file left a null, before AutoConfig's ConfigManager.load
 * calls validatePostLoad on the result (cloth-config 26.3.159). Gson reads an empty file (which an
 * interrupted save leaves) as a null config, and an enum name it does not know as a null value.
 */
final class RepairingSerializer<T extends ConfigData> implements ConfigSerializer<T> {
    private final ConfigSerializer<T> serializer;
    private final String configName;

    private RepairingSerializer(final ConfigSerializer<T> serializer, final String configName) {
        this.serializer = serializer;
        this.configName = configName;
    }

    static <T extends ConfigData> ConfigSerializer.Factory<T> wrap(
            final ConfigSerializer.Factory<T> factory) {
        return (definition, configClass) ->
                new RepairingSerializer<>(
                        factory.create(definition, configClass), definition.name());
    }

    @Override
    public void serialize(final T config) throws SerializationException {
        try {
            this.serializer.serialize(config);
        } catch (RuntimeException exception) {
            // Gson reads NaN but throws IllegalArgumentException when AutoConfig saves it again
            // straight after loading.
            throw new SerializationException(exception);
        }
    }

    @Override
    public T deserialize() throws SerializationException {
        final T defaults = this.serializer.createDefault();
        try {
            final T config = this.serializer.deserialize();
            if (config != null) {
                repair(config, defaults, this.configName);
                return config;
            }
        } catch (RuntimeException exception) {
            // Gson throws IllegalArgumentException for a null in a primitive array, and AutoConfig
            // falls back to the defaults only on a SerializationException.
            throw new SerializationException(exception);
        }
        HudRendererLib.LOGGER.warn("Config file {} is empty, using the defaults", this.configName);
        return defaults;
    }

    @Override
    public T createDefault() {
        return this.serializer.createDefault();
    }

    private static void repair(
            final Object settings, final Object defaults, final String settingsName) {
        if (settings instanceof CoreSettings coreSettings) {
            CoreSettingsIdAssigner.assignIdIfUnset(coreSettings);
        }
        for (Class<?> type = defaults.getClass();
                type != Object.class;
                type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())
                        || Modifier.isTransient(field.getModifiers())) {
                    continue;
                }
                final Object value = Utils.getUnsafely(field, settings);
                if (value instanceof ICoreSettingsContainer container
                        && container.getCoreSettings() != null) {
                    CoreSettingsIdAssigner.assignIdIfUnset(container.getCoreSettings());
                }
                final Object defaultValue = Utils.getUnsafely(field, defaults);
                if (defaultValue == null) {
                    continue;
                }

                final String name = settingsName + "." + field.getName();
                if (value == null) {
                    HudRendererLib.LOGGER.warn(
                            "Config value {} is missing or unknown, using the default", name);
                    Utils.setUnsafely(field, settings, defaultValue);
                } else if (value.getClass() == defaultValue.getClass() && isSettings(value)) {
                    repair(value, defaultValue, name);
                }
            }
        }
    }

    private static boolean isSettings(final Object value) {
        return value instanceof ConfigData
                || value instanceof ICoreSettingsContainer
                || value instanceof CoreSettings
                || value instanceof ElementOverrides;
    }
}
