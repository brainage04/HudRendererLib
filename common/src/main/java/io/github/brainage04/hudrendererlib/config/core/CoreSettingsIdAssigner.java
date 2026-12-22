package io.github.brainage04.hudrendererlib.config.core;

import java.util.concurrent.atomic.AtomicInteger;

public final class CoreSettingsIdAssigner {
    public static final int INVALID_ID = 0;

    private static final AtomicInteger LAST_ID = new AtomicInteger(INVALID_ID);

    private CoreSettingsIdAssigner() {}

    static int nextId() {
        return LAST_ID.incrementAndGet();
    }

    /** Gson skips the constructors of a subclass that has no no-argument one. */
    public static void assignIdIfUnset(final CoreSettings settings) {
        if (settings.elementId == INVALID_ID) {
            settings.elementId = nextId();
        }
    }
}
