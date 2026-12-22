package io.github.brainage04.hudrendererlib.config.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.Gson;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class CoreSettingsIdAssignerTest {
    @Test
    void everySettingsInstanceHasItsOwnValidId() {
        final CoreSettings created =
                new CoreSettings("created", true, 0, 0, EnumElementAnchor.TOP_LEFT);
        final CoreSettings loaded = new Gson().fromJson("{}", CoreSettings.class);
        final CoreSettings reloaded =
                new Gson().fromJson(new Gson().toJson(loaded), CoreSettings.class);

        final Set<Integer> ids =
                Stream.of(created, loaded, reloaded)
                        .map(settings -> settings.elementId)
                        .filter(id -> id != CoreSettingsIdAssigner.INVALID_ID)
                        .collect(Collectors.toSet());

        assertEquals(3, ids.size());
    }
}
