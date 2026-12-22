package io.github.brainage04.hudrendererlib.config.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.google.gson.Gson;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CoreSettingsIdAssignerTest {
    @Test
    void createdAndLoadedSettingsHaveTheirOwnIdsAndKeepThem() {
        final CoreSettings created =
                new CoreSettings("created", true, 0, 0, EnumElementAnchor.TOP_LEFT);
        final CoreSettings reloaded =
                new Gson().fromJson(new Gson().toJson(created), CoreSettings.class);
        final int createdId = created.elementId;
        final int reloadedId = reloaded.elementId;
        assertNotEquals(CoreSettingsIdAssigner.INVALID_ID, createdId);
        assertNotEquals(CoreSettingsIdAssigner.INVALID_ID, reloadedId);
        assertNotEquals(createdId, reloadedId);

        final ChildConfig first = load();
        final ChildConfig second = load();
        final List<CoreSettings> settings =
                List.of(
                        created,
                        reloaded,
                        first.inherited,
                        first.child,
                        second.inherited,
                        second.child);
        final List<Integer> ids = settings.stream().map(CoreSettings::elementId).toList();

        assertEquals(settings.size(), Set.copyOf(ids).size());
        assertFalse(ids.contains(CoreSettingsIdAssigner.INVALID_ID));
        assertEquals(List.of(createdId, reloadedId), ids.subList(0, 2));
        assertEquals(ids, settings.stream().map(loaded -> loaded.elementId).toList());
        assertEquals(ids, settings.stream().map(CoreSettings::elementId).toList());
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
