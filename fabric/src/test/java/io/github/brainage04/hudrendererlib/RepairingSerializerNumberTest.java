package io.github.brainage04.hudrendererlib;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.ConfigSerializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RepairingSerializerNumberTest {
    private static final AtomicReference<String> FILE = new AtomicReference<>("");

    @BeforeAll
    static void register() {
        HudRendererLib.register(
                NumberConfig.class, (definition, configClass) -> new MemorySerializer(configClass));
    }

    @Test
    void nonFiniteNumberFieldsAreReplacedWithDefaults() {
        for (String value : List.of("NaN", "Infinity", "-Infinity")) {
            FILE.set("{\"value\":" + value + ",\"limit\":5}");
            AutoConfig.getConfigHolder(NumberConfig.class).load();
            final NumberConfig config = AutoConfig.getConfigHolder(NumberConfig.class).getConfig();
            assertEquals(5, config.limit);
            assertEquals("7", config.value.toString(), value);
            assertTrue(Double.isFinite(config.value.doubleValue()), value);
        }
    }

    @Test
    void finiteNumberTooLargeForADoubleIsKept() {
        FILE.set("{\"value\":1e400,\"limit\":5}");
        AutoConfig.getConfigHolder(NumberConfig.class).load();
        final NumberConfig config = AutoConfig.getConfigHolder(NumberConfig.class).getConfig();
        assertEquals("1e400", config.value.toString());
    }

    @Config(name = "hudrendererlib-repair-number-test")
    static final class NumberConfig implements ConfigData {
        private Number value = 7;
        private int limit = 1;
    }

    private record MemorySerializer(Class<NumberConfig> configClass)
            implements ConfigSerializer<NumberConfig> {
        @Override
        public void serialize(final NumberConfig config) {}

        @Override
        public NumberConfig deserialize() {
            return new Gson().fromJson(FILE.get(), this.configClass);
        }

        @Override
        public NumberConfig createDefault() {
            return new NumberConfig();
        }
    }
}
