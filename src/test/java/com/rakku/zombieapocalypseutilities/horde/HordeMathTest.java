package com.rakku.zombieapocalypseutilities.horde;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class HordeMathTest {
    /** Every value the draw can give, once each: no randomness, so the counts are exact. */
    private static Map<Integer, Integer> amounts(int min, int max) {
        Map<Integer, Integer> counts = new TreeMap<>();
        for (int r = 0; r < Math.max(1, max - min + 1); r++) {
            final int draw = r;
            counts.merge(HordeMath.amount(min, max, bound -> Math.min(draw, bound - 1)), 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void theAmountIncludesTheMaximum() {
        // InControl's "2 to 8" gave 2 to 7; here 8 is reachable (a correction).
        assertEquals(Map.of(2, 1, 3, 1, 4, 1, 5, 1, 6, 1, 7, 1, 8, 1), amounts(2, 8));
    }

    @Test
    void theAmountAskedForOnlyOneValueIsThatValue() {
        assertEquals(5, HordeMath.amount(5, 5, bound -> { throw new AssertionError("no draw is needed"); }));
        assertEquals(5, HordeMath.amount(5, 3, bound -> { throw new AssertionError("no draw is needed"); }));
    }

    @Test
    void theHordeActsOnlyWhenOnAndOncePerRound() {
        assertTrue(HordeMath.shouldRun(true, true, 0, 20));
        assertTrue(HordeMath.shouldRun(true, true, 40, 20));
        assertFalse(HordeMath.shouldRun(true, true, 41, 20));
        assertFalse(HordeMath.shouldRun(false, true, 40, 20));
        assertFalse(HordeMath.shouldRun(true, false, 40, 20), "during /tick freeze the game time stands still");
    }

    @Test
    void theRingIncludesBothEnds() {
        assertFalse(HordeMath.inRing(25.9 * 25.9, 26, 80));
        assertTrue(HordeMath.inRing(26 * 26, 26, 80));
        assertTrue(HordeMath.inRing(80 * 80, 26, 80));
        assertFalse(HordeMath.inRing(80.1 * 80.1, 26, 80));
    }

    /**
     * The column draw, counted exactly over every possible draw. The world bottom is -64 and the surface block is at
     * y = 69, so the heightmap value plus 2 handed to the function is 71.
     */
    private static Map<Integer, Integer> spots(int surfaceTop, int bottom, int minHeight, int maxHeight, java.util.function.IntPredicate valid) {
        Map<Integer, Integer> counts = new TreeMap<>();
        int bound = Math.min(surfaceTop, maxHeight) + 1 - bottom;
        for (int r = 0; r < bound; r++) {
            final int draw = r;
            counts.merge(HordeMath.columnSpot(surfaceTop, bottom, minHeight, maxHeight, b -> draw, valid), 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void withNoCavesOnlyOneDrawInAHundredAndThirtySixReachesTheSurface() {
        // Solid up to y = 69, open air from y = 70: the only standing cell is 70.
        Map<Integer, Integer> counts = spots(71, -64, 1, 256, y -> y == 70);
        assertEquals(Map.of(70, 1, HordeMath.NONE, 135), counts);
    }

    @Test
    void aCaveFloorGetsTheWeightOfEverySolidCellAboveItSoCavesBeatTheSurface() {
        // As above, plus a cave: air from y = 30 to 39 (solid below and above). Standing cells: 30 (floor) and 70.
        Map<Integer, Integer> counts = spots(71, -64, 1, 256, y -> y == 70 || y == 30);
        assertEquals(1, counts.get(70));
        assertEquals(40, counts.get(30)); // the drawn start cells 30..69 all walk down to the floor
        assertEquals(135 - 40, counts.get(HordeMath.NONE));
    }

    @Test
    void aFloorUnderARoofIsFavouredOverTheTopOfTheRoof() {
        // A building: solid up to y = 70, air 71 to 73, a roof at 74 (the top block, heightmap 74 + 2 = 76). Standing cells: 71 (the floor) and 75 (on the roof).
        Map<Integer, Integer> counts = spots(76, -64, 1, 256, y -> y == 71 || y == 75);
        assertEquals(1, counts.get(75));
        assertEquals(4, counts.get(71)); // the drawn start cells 71 to 74 all walk down to the floor
    }

    @Test
    void nothingBelowTheMinimumHeightIsUsed() {
        // Same cave, but the floor is 1 and the cave floor at 30 is below a minimum of 50: only the surface is left.
        Map<Integer, Integer> counts = spots(71, -64, 50, 256, y -> y == 70 || y == 30);
        assertEquals(Map.of(70, 1, HordeMath.NONE, 135), counts);
    }

    @Test
    void theDrawnHeightNeverExceedsTheMaximumHeight() {
        // A surface at y = 300 with a ceiling of 256: the open cell 300 can never be chosen.
        Map<Integer, Integer> counts = spots(301, -64, 1, 256, y -> y >= 256);
        assertFalse(counts.containsKey(300));
    }
}
