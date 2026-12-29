package com.rakku.zombieapocalypseutilities.core;

import net.minecraft.world.level.Level;

/**
 * The "current day" used by the modules that start on a given day: the world's day time
 * divided by 24000, the same number as "Day" on the F3 screen. It is not a saved counter, so {@code /time set}
 * moves it and a world with {@code doDaylightCycle} off keeps it frozen. The Nether and the End share the
 * Overworld's day time, so the day is the same in every dimension.
 */
public final class DayClock {
    /** Length of a Minecraft day in ticks. */
    public static final long TICKS_PER_DAY = 24000L;

    /** Day number for a day time (day 0 is the first day). Pure, for tests. */
    public static long dayOf(long dayTime) {
        return Math.floorDiv(dayTime, TICKS_PER_DAY);
    }

    public static long currentDay(Level level) {
        return dayOf(level.getDayTime());
    }

    private DayClock() {}
}
