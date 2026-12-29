package com.rakku.zombieapocalypseutilities.building;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PlacedBlocksTest {
    private static long p(int x, int y, int z) {
        return PlacedBlocks.pack(x, y, z);
    }

    @AfterEach
    void clean() {
        PlacedBlocks.clearAll();
    }

    @Test
    void packAndUnpackAgreeIncludingNegativeCoordinates() {
        long pos = PlacedBlocks.pack(-30_000_000, -60, 29_999_999);
        assertEquals(-30_000_000, PlacedBlocks.x(pos));
        assertEquals(-60, PlacedBlocks.y(pos));
        assertEquals(29_999_999, PlacedBlocks.z(pos));
        assertEquals(319, PlacedBlocks.y(PlacedBlocks.pack(0, 319, 0)));
    }

    @Test
    void aBlockIsStillPlacedOnlyWhileTheWorldHoldsTheRecordedState() {
        PlacedBlocks.add("a", p(1, 2, 3), "dirt", 0);
        assertTrue(PlacedBlocks.isStillPlaced("a", p(1, 2, 3), "dirt", Object::equals));
        assertFalse(PlacedBlocks.isStillPlaced("a", p(1, 2, 3), "stone", Object::equals));   // replaced by another block
        assertFalse(PlacedBlocks.isStillPlaced("a", p(1, 2, 4), "dirt", Object::equals));    // another position
        assertFalse(PlacedBlocks.isStillPlaced("b", p(1, 2, 3), "dirt", Object::equals));    // another level
        PlacedBlocks.remove("a", p(1, 2, 3));
        assertFalse(PlacedBlocks.isStillPlaced("a", p(1, 2, 3), "dirt", Object::equals));    // forgotten
    }

    @Test
    void countsOnlyBlocksInTheRadiusAndTheLevel() {
        PlacedBlocks.add("a", p(0, 0, 0), "dirt", 0);
        PlacedBlocks.add("a", p(8, 8, -8), "dirt", 0);   // on the edge: counts
        PlacedBlocks.add("a", p(9, 0, 0), "dirt", 0);    // outside
        PlacedBlocks.add("b", p(1, 0, 0), "dirt", 0);    // another level
        assertEquals(2, PlacedBlocks.countNear("a", p(0, 0, 0), 8, pos -> true));
        assertEquals(1, PlacedBlocks.countNear("b", p(0, 0, 0), 8, pos -> true));
    }

    @Test
    void blocksThatAreGoneAreDroppedWhileCounting() {
        PlacedBlocks.add("a", p(1, 0, 0), "dirt", 0);
        PlacedBlocks.add("a", p(2, 0, 0), "dirt", 0);
        assertEquals(1, PlacedBlocks.countNear("a", p(0, 0, 0), 8, pos -> pos == p(2, 0, 0)));
        assertEquals(1, PlacedBlocks.size());
        assertNull(PlacedBlocks.stateAt("a", p(1, 0, 0)));
    }

    @Test
    void expiredFindsBlocksOlderThanTheLifetime() {
        PlacedBlocks.add("a", p(1, 0, 0), "dirt", 100);
        PlacedBlocks.add("a", p(2, 0, 0), "dirt", 400);
        assertEquals(List.of(p(1, 0, 0)), PlacedBlocks.expired("a", 600, 500));
        assertEquals(List.of(), PlacedBlocks.expired("a", 599, 500));
        assertEquals(List.of(p(1, 0, 0), p(2, 0, 0)), PlacedBlocks.expired("a", 900, 500));
        assertEquals(List.of(), PlacedBlocks.expired("b", 900, 500));
    }

    @Test
    void aClockThatWentBackExpiresEverything() {
        PlacedBlocks.add("a", p(1, 0, 0), "dirt", 1000);
        assertEquals(List.of(p(1, 0, 0)), PlacedBlocks.expired("a", 10, 500));
    }

    @Test
    void theStoreIsBoundedAndForgetsTheOldestFirst() {
        for (int i = 0; i < PlacedBlocks.CAPACITY + 10; i++) {
            PlacedBlocks.add("a", p(i, 0, 0), "dirt", i);
        }
        assertEquals(PlacedBlocks.CAPACITY, PlacedBlocks.size());
        assertNull(PlacedBlocks.stateAt("a", p(0, 0, 0)));
        assertNull(PlacedBlocks.stateAt("a", p(9, 0, 0)));
        assertEquals("dirt", PlacedBlocks.stateAt("a", p(10, 0, 0)));
        assertEquals("dirt", PlacedBlocks.stateAt("a", p(PlacedBlocks.CAPACITY + 9, 0, 0)));
    }

    @Test
    void placingAgainOnTheSameSpotCountsOnceAndIsTheNewest() {
        PlacedBlocks.add("a", p(1, 0, 0), "dirt", 0);
        PlacedBlocks.add("a", p(1, 0, 0), "stone", 300);
        assertEquals(1, PlacedBlocks.size());
        assertEquals("stone", PlacedBlocks.stateAt("a", p(1, 0, 0)));
        assertEquals(List.of(), PlacedBlocks.expired("a", 400, 500));
    }

    @Test
    void removeAndEmpty() {
        assertTrue(PlacedBlocks.isEmpty());
        PlacedBlocks.add("a", p(1, 0, 0), "dirt", 0);
        assertFalse(PlacedBlocks.isEmpty());
        PlacedBlocks.remove("a", p(1, 0, 0));
        assertTrue(PlacedBlocks.isEmpty());
    }
}
