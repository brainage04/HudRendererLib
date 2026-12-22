package io.github.brainage04.hudrendererlib;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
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

    /** Throws IllegalArgumentException for a NaN or an infinite number. */
    private static final Gson FINITE =
            new GsonBuilder().registerTypeAdapterFactory(new UnreadableTypes()).create();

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
            final T repaired = this.repair(config);
            // Fails here on a NaN, because Gson would fail only after the file is emptied.
            FINITE.toJsonTree(repaired);
            this.serializer.serialize(repaired);
        } catch (RuntimeException exception) {
            HudRendererLib.LOGGER.error(
                    "Could not save config file {} of {}",
                    this.configName,
                    this.configClass.getName(),
                    exception);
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
        try {
            final JsonElement settings = TREES.toJsonTree(config);
            if (!isBroken(settings)) {
                return config;
            }
            final JsonElement repaired = repair(settings, this.defaults(), this.configName, false);
            if (repaired.equals(settings)) {
                return config;
            }
            final T rebuilt = TREES.fromJson(repaired, this.configClass);
            if (!TREES.toJsonTree(rebuilt).equals(repaired)) {
                throw new IllegalStateException("Plain Gson drops some of the settings");
            }
            return rebuilt;
        } catch (RuntimeException exception) {
            // The mod's own serializer can handle a type that plain Gson cannot.
            HudRendererLib.LOGGER.warn(
                    "Config file {} of {} has a type that plain Gson cannot read, so broken values in it are not repaired. HUD elements without complete settings are not drawn",
                    this.configName,
                    this.configClass.getName(),
                    exception);
            return config;
        }
    }

    private JsonElement defaults() {
        try {
            return TREES.toJsonTree(this.serializer.createDefault());
        } catch (RuntimeException exception) {
            // A null can be valid, so a config class without a constructor without parameters must
            // not lose its file here.
            HudRendererLib.LOGGER.warn(
                    "Config {} has no defaults to repair it with", this.configName, exception);
            return JsonNull.INSTANCE;
        }
    }

    private static boolean isBroken(final JsonElement value) {
        return switch (value) {
            case JsonObject object ->
                    object.asMap().values().stream().anyMatch(RepairingSerializer::isBroken);
            case JsonArray array -> array.asList().stream().anyMatch(RepairingSerializer::isBroken);
            default -> value.isJsonNull() || isNotFinite(value);
        };
    }

    private static boolean isNotFinite(final JsonElement value) {
        return value instanceof JsonPrimitive primitive
                && primitive.isNumber()
                && !Double.isFinite(primitive.getAsDouble());
    }

    /** Entries of a list move, so a null in one is kept instead of taking another entry's value. */
    private static JsonElement repair(
            final JsonElement value,
            final JsonElement defaultValue,
            final String name,
            final boolean inList) {
        if (value instanceof JsonObject object) {
            final JsonObject repaired = new JsonObject();
            for (var entry : object.entrySet()) {
                final JsonElement memberDefault =
                        defaultValue instanceof JsonObject defaults && defaults.has(entry.getKey())
                                ? defaults.get(entry.getKey())
                                : JsonNull.INSTANCE;
                repaired.add(
                        entry.getKey(),
                        repair(
                                entry.getValue(),
                                memberDefault,
                                name + "." + entry.getKey(),
                                inList));
            }
            return repaired;
        }
        if (value instanceof JsonArray array) {
            final JsonArray repaired = new JsonArray();
            for (int i = 0; i < array.size(); i++) {
                final JsonElement itemDefault =
                        defaultValue instanceof JsonArray defaults && i < defaults.size()
                                ? defaults.get(i)
                                : JsonNull.INSTANCE;
                repaired.add(repair(array.get(i), itemDefault, name + "[" + i + "]", true));
            }
            return repaired;
        }
        if (isNotFinite(value)) {
            HudRendererLib.LOGGER.warn("Config value {} is not a finite number", name);
            return defaultValue.isJsonPrimitive() && !isNotFinite(defaultValue)
                    ? defaultValue
                    : new JsonPrimitive(0);
        }
        if (value.isJsonNull() && !defaultValue.isJsonNull() && !inList) {
            HudRendererLib.LOGGER.warn(
                    "Config value {} is missing or unknown, using the default", name);
            return defaultValue;
        }
        return value;
    }

    /** Writes null for the types that only the mod's own serializer can handle. */
    private static final class UnreadableTypes implements TypeAdapterFactory {
        @Override
        public <V> TypeAdapter<V> create(final Gson gson, final TypeToken<V> type) {
            // Gson has an adapter for Class, which throws only when it writes.
            if (type.getRawType() != Class.class) {
                try {
                    return gson.getDelegateAdapter(this, type);
                } catch (RuntimeException exception) {
                    HudRendererLib.LOGGER.debug("Plain Gson cannot write {}", type, exception);
                }
            }
            return new TypeAdapter<>() {
                @Override
                public void write(final JsonWriter out, final V value) throws IOException {
                    out.nullValue();
                }

                @Override
                public V read(final JsonReader in) {
                    throw new UnsupportedOperationException();
                }
            };
        }
    }
}
