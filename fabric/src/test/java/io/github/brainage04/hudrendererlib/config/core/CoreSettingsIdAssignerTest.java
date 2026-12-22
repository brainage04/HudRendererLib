package io.github.brainage04.hudrendererlib.config.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.Gson;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class CoreSettingsIdAssignerTest {
    @Test
    void loadedSettingsHaveTheirOwnIdsAndKeepThem() {
        final List<CoreSettings> settings =
                Stream.of(load(), load())
                        .flatMap(config -> Stream.of(config.inherited, config.child))
                        .toList();
        final List<Integer> ids = settings.stream().map(CoreSettings::elementId).toList();

        assertEquals(settings.size(), Set.copyOf(ids).size());
        assertFalse(ids.contains(CoreSettingsIdAssigner.INVALID_ID));
        assertEquals(
                ids, settings.stream().map(CoreSettings::elementId).collect(Collectors.toList()));
    }

    private static ChildConfig load() {
        return new Gson().fromJson("{ \"inherited\": {}, \"child\": {} }", ChildConfig.class);
    }

    private static class ParentConfig {
        NamedSettings inherited;
    }

    private static final class ChildConfig extends ParentConfig {
        NamedSettings child;
    }

    private static final class NamedSettings extends CoreSettings {
        private NamedSettings(final String name) {
            super(name, true, 0, 0, EnumElementAnchor.TOP_LEFT);
        }
    }
}
