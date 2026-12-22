package io.github.brainage04.hudrendererlib;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.serializer.ConfigSerializer;

/**
 * Puts the defaults back wherever a config file left a null, a NaN or an infinite number, before
 * AutoConfig's ConfigManager.load calls validatePostLoad on the result and saves it (cloth-config
 * 26.3.159). Gson reads an empty file (which an interrupted save leaves) as a null config, and an
 * enum name it does not know as a null value. It also reads NaN but refuses to write it, after the
 * save has already emptied the file.
 */
final class RepairingSerializer<T extends ConfigData> implements ConfigSerializer<T> {
    private static final Gson TREES =
            new GsonBuilder().serializeNulls().serializeSpecialFloatingPointValues().create();

    private final ConfigSerializer<T> serializer;
    private final Class<T> configClass;
    private final String configName;

    private RepairingSerializer(
            final ConfigSerializer<T> serializer,
            final Class<T> configClass,
            final String configName) {
        this.serializer = serializer;
        this.configClass = configClass;
        this.configName = configName;
    }

    static <T extends ConfigData> ConfigSerializer.Factory<T> wrap(
            final ConfigSerializer.Factory<T> factory) {
        return (definition, configClass) ->
                new RepairingSerializer<>(
                        factory.create(definition, configClass), configClass, definition.name());
    }

    @Override
    public void serialize(final T config) throws SerializationException {
        try {
            this.serializer.serialize(config);
        } catch (RuntimeException exception) {
            throw new SerializationException(exception);
        }
    }

    @Override
    public T deserialize() throws SerializationException {
        try {
            final T config = this.serializer.deserialize();
            if (config != null) {
                return this.repair(config);
            }
        } catch (RuntimeException exception) {
            // Gson throws IllegalArgumentException for a null in a primitive array, and AutoConfig
            // falls back to the defaults only on a SerializationException.
            throw new SerializationException(exception);
        }
        HudRendererLib.LOGGER.warn("Config file {} is empty, using the defaults", this.configName);
        return this.serializer.createDefault();
    }

    @Override
    public T createDefault() {
        return this.serializer.createDefault();
    }

    private T repair(final T config) {
        final JsonObject settings;
        try {
            settings = TREES.toJsonTree(config).getAsJsonObject();
        } catch (JsonParseException exception) {
            // The mod's own serializer can read a type that plain Gson cannot.
            HudRendererLib.LOGGER.warn(
                    "Config {} cannot be checked for broken values", this.configName, exception);
            return config;
        }
        if (!isBroken(settings)) {
            return config;
        }
        final JsonObject defaults =
                TREES.toJsonTree(this.serializer.createDefault()).getAsJsonObject();
        return repair(settings, defaults, this.configName)
                ? TREES.fromJson(settings, this.configClass)
                : config;
    }

    private static boolean repair(
            final JsonObject settings, final JsonObject defaults, final String settingsName) {
        boolean repaired = false;
        for (String key : settings.keySet()) {
            final JsonElement value = settings.get(key);
            final JsonElement defaultValue = defaults.get(key);
            if (defaultValue == null || defaultValue.isJsonNull() || !isBroken(value)) {
                continue;
            }

            final String name = settingsName + "." + key;
            if (value.isJsonObject() && defaultValue.isJsonObject()) {
                repaired |= repair(value.getAsJsonObject(), defaultValue.getAsJsonObject(), name);
            } else {
                HudRendererLib.LOGGER.warn(
                        "Config value {} is missing or unknown, using the default", name);
                settings.add(key, defaultValue);
                repaired = true;
            }
        }
        return repaired;
    }

    /** Whether the value is or contains a null, a NaN or an infinite number. */
    private static boolean isBroken(final JsonElement value) {
        if (value instanceof JsonObject object) {
            return object.asMap().values().stream().anyMatch(RepairingSerializer::isBroken);
        }
        if (value instanceof JsonArray array) {
            return array.asList().stream().anyMatch(RepairingSerializer::isNotFinite);
        }
        return value.isJsonNull() || isNotFinite(value);
    }

    private static boolean isNotFinite(final JsonElement value) {
        if (value instanceof JsonArray array) {
            return array.asList().stream().anyMatch(RepairingSerializer::isNotFinite);
        }
        if (value instanceof JsonObject object) {
            return object.asMap().values().stream().anyMatch(RepairingSerializer::isNotFinite);
        }
        return value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isNumber()
                && !Double.isFinite(value.getAsDouble());
    }
}
