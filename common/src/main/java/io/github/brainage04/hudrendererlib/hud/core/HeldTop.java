package io.github.brainage04.hudrendererlib.hud.core;

import net.minecraft.SharedConstants;

/**
 * The top of the hearts for the stack above them. Regeneration lifts one heart after the other by
 * two pixels, at 20 health for 10 of every 25 ticks (26.3 Hud.java:795-797 and 870-872), and this
 * bridges a second.
 */
final class HeldTop {
    private static final int HEART_JUMP = 2;
    private static final int HELD_TICKS = SharedConstants.TICKS_PER_SECOND;

    private int top;
    private int tick;

    int at(final int newTop, final int now) {
        final int age = now - this.tick;
        final boolean isHeld =
                newTop > this.top
                        && newTop - this.top <= HEART_JUMP
                        && age >= 0
                        && age < HELD_TICKS;
        if (!isHeld) {
            this.top = newTop;
            this.tick = now;
        }
        return this.top;
    }
}
