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
import java.util.function.Predicate;
import me.shedaniel.autoconfig.AutoConfig;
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

    /** Only for looking: a type that plain Gson cannot read becomes a placeholder. */
    private static final Gson VIEWS =
            new GsonBuilder()
                    .serializeSpecialFloatingPointValues()
                    .registerTypeAdapterFactory(new UnreadableTypes())
                    .create();

    private final ConfigSerializer<T> serializer;
    private final Class<T> configClass;
    private final String configName;
    private boolean skipFile;

    private RepairingSerializer(
            final ConfigSerializer<T> serializer,
            final Class<T> configClass,
            final String configName) {
        this.serializer = serializer;
        this.configClass = configClass;
        this.configName = configName;
    }

    /**
     * AutoConfig lets an exception from the mod's validatePostLoad through, which would stop the
     * game. A value that could not be repaired causes one, so the defaults are used instead.
     */
    static <T extends ConfigData> void register(
            final Class<T> configClass, final ConfigSerializer.Factory<T> factory) {
        try {
            AutoConfig.register(configClass, wrap(factory, false));
        } catch (RuntimeException exception) {
            HudRendererLib.LOGGER.error(
                    "Could not load the config of {}, using the defaults",
                    configClass.getName(),
                    exception);
            AutoConfig.register(configClass, wrap(factory, true));
        }
    }

    private static <T extends ConfigData> ConfigSerializer.Factory<T> wrap(
            final ConfigSerializer.Factory<T> factory, final boolean skipFile) {
        return (definition, configClass) -> {
            final RepairingSerializer<T> serializer =
                    new RepairingSerializer<>(
                            factory.create(definition, configClass),
                            configClass,
                            definition.name());
            serializer.skipFile = skipFile;
            return serializer;
        };
    }

    @Override
    public void serialize(final T config) throws SerializationException {
        try {
            this.serializer.serialize(this.repairForSave(config));
        } catch (RuntimeException | SerializationException exception) {
            HudRendererLib.LOGGER.error(
                    "Could not save config file {} of {}",
                    this.configName,
                    this.configClass.getName(),
                    exception);
            throw exception instanceof SerializationException failure
                    ? failure
                    : new SerializationException(exception);
        }
    }

    @Override
    public T deserialize() throws SerializationException {
        if (this.skipFile) {
            this.skipFile = false;
            throw new SerializationException(
                    new IllegalStateException("The mod rejected its config file"));
        }
        try {
            final T config = this.serializer.deserialize();
            if (config != null) {
                return this.repairLoaded(config);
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

    private T repairLoaded(final T config) {
        try {
            return this.repair(config);
        } catch (RuntimeException | StackOverflowError cause) {
            // The mod's own serializer can handle a type or a cycle that plain Gson cannot.
            this.warnUnrepaired(cause);
        }
        return config;
    }

    /** Throws for a NaN, because Gson would fail only after the file is emptied. */
    private T repairForSave(final T config) {
        T repaired = config;
        try {
            repaired = this.repair(config);
        } catch (RuntimeException | StackOverflowError cause) {
            this.warnUnrepaired(cause);
        }
        try {
            if (contains(VIEWS.toJsonTree(repaired), RepairingSerializer::isNotFinite)) {
                throw new IllegalArgumentException("A number is NaN or infinite");
            }
        } catch (StackOverflowError error) {
            HudRendererLib.LOGGER.debug(
                    "Config {} refers to itself, so its numbers are not checked", this.configName);
        }
        return repaired;
    }

    private T repair(final T config) {
        final JsonElement settings = TREES.toJsonTree(config);
        if (!contains(settings, RepairingSerializer::isBroken)) {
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
    }

    private void warnUnrepaired(final Throwable cause) {
        HudRendererLib.LOGGER.warn(
                "Config file {} of {} has settings that plain Gson cannot read back, so broken values in it are not repaired. HUD elements without complete settings are not drawn",
                this.configName,
                this.configClass.getName(),
                cause);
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
        return value.isJsonNull() || isNotFinite(value);
    }

    private static boolean contains(
            final JsonElement value, final Predicate<JsonElement> condition) {
        return switch (value) {
            case JsonObject object ->
                    object.asMap().values().stream().anyMatch(item -> contains(item, condition));
            case JsonArray array ->
                    array.asList().stream().anyMatch(item -> contains(item, condition));
            default -> condition.test(value);
        };
    }

    private static boolean isNotFinite(final JsonElement value) {
        return value instanceof JsonPrimitive primitive
                && primitive.isNumber()
                && (primitive.getAsNumber() instanceof Double
                        || primitive.getAsNumber() instanceof Float)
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

    /** Writes a placeholder for the types that only the mod's own serializer can handle. */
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
                    out.value("unreadable");
                }

                @Override
                public V read(final JsonReader in) {
                    throw new UnsupportedOperationException();
                }
            };
        }
    }
}
