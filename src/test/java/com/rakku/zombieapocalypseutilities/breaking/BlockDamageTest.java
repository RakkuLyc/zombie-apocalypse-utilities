package com.rakku.zombieapocalypseutilities.breaking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BlockDamageTest {
    private static final long EXPIRY = 100;

    @BeforeEach
    void forgetEverything() {
        BlockDamage.clearAll();
    }

    @Test
    void damageAddsUpOnTheSameBlock() {
        assertEquals(2.0, BlockDamage.add("overworld", 7L, "stone", 2.0, 10, EXPIRY));
        assertEquals(4.0, BlockDamage.add("overworld", 7L, "stone", 2.0, 30, EXPIRY), "a second mob adds to the first one's damage");
        assertEquals(1, BlockDamage.size());
    }

    @Test
    void blocksAndDimensionsAreSeparate() {
        BlockDamage.add("overworld", 7L, "stone", 2.0, 10, EXPIRY);
        assertEquals(2.0, BlockDamage.add("overworld", 8L, "stone", 2.0, 10, EXPIRY));
        assertEquals(2.0, BlockDamage.add("nether", 7L, "stone", 2.0, 10, EXPIRY));
        assertEquals(3, BlockDamage.size());
    }

    @Test
    void damageIsForgottenAfterTheExpiryButNotBefore() {
        BlockDamage.add("overworld", 7L, "stone", 2.0, 10, EXPIRY);
        assertEquals(4.0, BlockDamage.add("overworld", 7L, "stone", 2.0, 10 + EXPIRY, EXPIRY), "exactly at the limit it still counts");
        assertEquals(2.0, BlockDamage.add("overworld", 7L, "stone", 2.0, 10 + EXPIRY + EXPIRY + 1, EXPIRY), "one tick past the limit it starts again");
    }

    @Test
    void everyHitRenewsTheExpiry() {
        BlockDamage.add("overworld", 7L, "stone", 2.0, 0, EXPIRY);
        BlockDamage.add("overworld", 7L, "stone", 2.0, 90, EXPIRY);
        assertEquals(6.0, BlockDamage.add("overworld", 7L, "stone", 2.0, 180, EXPIRY), "90 ticks after the previous hit, not 180 after the first");
    }

    @Test
    void aReplacedBlockStartsFromZero() {
        BlockDamage.add("overworld", 7L, "stone", 2.0, 10, EXPIRY);
        assertEquals(2.0, BlockDamage.add("overworld", 7L, "dirt", 2.0, 20, EXPIRY), "another block at the same place");
    }

    @Test
    void aClockThatWentBackwardsDropsTheOldEntry() {
        BlockDamage.add("overworld", 7L, "stone", 2.0, 50_000, EXPIRY);
        assertEquals(2.0, BlockDamage.add("overworld", 7L, "stone", 2.0, 10, EXPIRY), "a different world with a smaller game time");
    }

    @Test
    void clearForgetsOneBlock() {
        BlockDamage.add("overworld", 7L, "stone", 2.0, 10, EXPIRY);
        BlockDamage.add("overworld", 8L, "stone", 2.0, 10, EXPIRY);
        BlockDamage.clear("overworld", 7L);
        assertEquals(1, BlockDamage.size());
        assertEquals(2.0, BlockDamage.add("overworld", 7L, "stone", 2.0, 11, EXPIRY));
    }

    @Test
    void expiredEntriesAreRemovedFromMemoryByLaterWrites() {
        for (long pos = 0; pos < 50; pos++) {
            BlockDamage.add("overworld", pos, "stone", 1.0, 0, EXPIRY);
        }
        assertEquals(50, BlockDamage.size());
        BlockDamage.add("overworld", 999L, "stone", 1.0, BlockDamage.PURGE_INTERVAL + EXPIRY + 5, EXPIRY);
        assertEquals(1, BlockDamage.size(), "the 50 old entries were purged, only the new one is left");
    }

    @Test
    void memoryIsBoundedAndTheOldestEntryGoesFirst() {
        for (long pos = 0; pos < BlockDamage.CAPACITY; pos++) {
            BlockDamage.add("overworld", pos, "stone", 1.0, pos, 1_000_000);
        }
        assertEquals(BlockDamage.CAPACITY, BlockDamage.size());
        BlockDamage.add("overworld", 99_999L, "stone", 1.0, BlockDamage.CAPACITY, 1_000_000);
        assertEquals(BlockDamage.CAPACITY, BlockDamage.size(), "full: one is dropped for the new one");
        assertEquals(1.0, BlockDamage.add("overworld", 0L, "stone", 1.0, BlockDamage.CAPACITY + 1, 1_000_000),
            "block 0 had the oldest hit, so it was the one dropped");
        assertTrue(BlockDamage.size() <= BlockDamage.CAPACITY);
    }

    @Test
    void clearAllEmptiesTheStore() {
        BlockDamage.add("overworld", 7L, "stone", 2.0, 10, EXPIRY);
        BlockDamage.clearAll();
        assertEquals(0, BlockDamage.size());
    }
}
