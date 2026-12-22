package io.github.brainage04.hudrendererlib.config.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.Gson;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CoreSettingsIdAssignerTest {
    @Test
    void createdAndLoadedSettingsHaveTheirOwnValidIds() {
        final CoreSettings created =
                new CoreSettings("created", true, 0, 0, EnumElementAnchor.TOP_LEFT);
        final CoreSettings loaded = new Gson().fromJson("{}", CoreSettings.class);
        final CoreSettings reloaded =
                new Gson().fromJson(new Gson().toJson(created), CoreSettings.class);
        final Set<Integer> ids = Set.of(created.elementId, loaded.elementId, reloaded.elementId);

        assertEquals(3, ids.size());
        assertFalse(ids.contains(CoreSettingsIdAssigner.INVALID_ID));
    }
}
