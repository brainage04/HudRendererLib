package io.github.brainage04.hudrendererlib.config.core;

import java.util.concurrent.atomic.AtomicInteger;

/** Outside {@link CoreSettings}, whose every field AutoConfig puts on the config screen. */
public final class CoreSettingsIdAssigner {
    /** Never the {@link CoreSettings#elementId} of any settings. */
    public static final int INVALID_ID = 0;

    private static final AtomicInteger LAST_ID = new AtomicInteger(INVALID_ID);

    private CoreSettingsIdAssigner() {}

    static int nextId() {
        return LAST_ID.incrementAndGet();
    }
}
