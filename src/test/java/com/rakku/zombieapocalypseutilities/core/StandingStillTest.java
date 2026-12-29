package com.rakku.zombieapocalypseutilities.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StandingStillTest {
    @Test
    void theFirstLookStartsTheCount() {
        StandingStill still = new StandingStill();
        // also at the origin, where an empty sample could be mistaken for a sample of this spot
        assertTrue(still.restartIfMoved(0, 0, 100));
        assertFalse(still.restartIfMoved(0, 0, 130));
        assertEquals(30, still.ticks(130));
    }

    @Test
    void lessThanHalfABlockFromTheSpotKeepsCounting() {
        StandingStill still = new StandingStill();
        still.restartIfMoved(10, 10, 0);
        assertFalse(still.restartIfMoved(10.49, 10, 2));
        assertFalse(still.restartIfMoved(10.3, 10.3, 4));
        assertEquals(4, still.ticks(4));
    }

    @Test
    void halfABlockOrMoreStartsAgain() {
        StandingStill still = new StandingStill();
        still.restartIfMoved(10, 10, 0);
        assertTrue(still.restartIfMoved(10.5, 10, 20));
        assertEquals(5, still.ticks(25));
        // measured from the new spot, not from the first one
        assertFalse(still.restartIfMoved(10.9, 10, 25));
    }

    @Test
    void aClearedCountStartsAgainOnTheNextLook() {
        StandingStill still = new StandingStill();
        still.restartIfMoved(1, 1, 0);
        still.clear();
        assertTrue(still.restartIfMoved(1, 1, 50));
        assertEquals(0, still.ticks(50));
    }

    @Test
    void restartMovesTheSpotAndTheTime() {
        StandingStill still = new StandingStill();
        still.restartIfMoved(1, 1, 0);
        still.restart(5, 5, 40);
        assertEquals(2, still.ticks(42));
        assertFalse(still.restartIfMoved(5, 5, 42));
    }
}
