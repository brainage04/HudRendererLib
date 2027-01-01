package io.github.brainage04.hudrendererlib.hud.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HeldTopTest {
    @Test
    void aJumpingHeartIsHeldUntilRegenerationEnds() {
        final HeldTop top = new HeldTop();
        assertEquals(201, top.at(201, 100));
        assertEquals(199, top.at(199, 110));
        assertEquals(199, top.at(201, 111));
        assertEquals(199, top.at(199, 126));
        assertEquals(199, top.at(201, 145));
        assertEquals(201, top.at(201, 146));
        // a row of hearts that is gone moves the top by more than a jump
        assertEquals(191, top.at(191, 147));
        assertEquals(201, top.at(201, 148));
        // the player starts at tick 0 again after a death
        assertEquals(199, top.at(199, 149));
        assertEquals(201, top.at(201, 1));
    }
}
