package com.rakku.zombieapocalypseutilities.core;

/**
 * Where a mob has been standing and since when: the "stuck" count of the breaking, climbing and bridging goals, each of
 * which keeps its own. Only the horizontal position is looked at: a mob jumping against a wall changes its height all the
 * time but is stuck all the same. Pure, so it can be tested without a level.
 */
public final class StandingStill {
    /** A mob must stay within this squared horizontal distance (half a block) of its sample spot to count as standing still. */
    private static final double RADIUS_SQR = 0.25;

    private boolean counting;
    private double x;
    private double z;
    private long since;

    /**
     * Looks at where the mob is now. When there is no count yet, or the mob has moved away from the spot, a new count
     * starts here and this returns true.
     */
    public boolean restartIfMoved(double atX, double atZ, long now) {
        double dx = atX - x;
        double dz = atZ - z;
        if (counting && dx * dx + dz * dz < RADIUS_SQR) {
            return false;
        }
        restart(atX, atZ, now);
        return true;
    }

    /** Starts a new count at this spot. */
    public void restart(double atX, double atZ, long now) {
        counting = true;
        x = atX;
        z = atZ;
        since = now;
    }

    /** Forgets the count: the next look starts a new one. */
    public void clear() {
        counting = false;
    }

    /** Ticks since the count started; meaningful only after {@link #restartIfMoved} returned false. */
    public long ticks(long now) {
        return now - since;
    }
}
