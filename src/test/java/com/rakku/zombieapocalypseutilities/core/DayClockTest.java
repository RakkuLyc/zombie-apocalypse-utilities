package com.rakku.zombieapocalypseutilities.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DayClockTest {
    @Test
    void theFirstDayIsDayZero() {
        assertEquals(0, DayClock.dayOf(0));
        assertEquals(0, DayClock.dayOf(23_999));
    }

    @Test
    void theDayChangesEvery24000Ticks() {
        assertEquals(1, DayClock.dayOf(24_000));
        assertEquals(6, DayClock.dayOf(7 * 24_000L - 1));
        assertEquals(7, DayClock.dayOf(7 * 24_000L));
        assertEquals(14, DayClock.dayOf(14 * 24_000L + 5_000));
    }

    @Test
    void aNegativeDayTimeIsBeforeDayZero() {
        assertEquals(-1, DayClock.dayOf(-1));
    }
}
