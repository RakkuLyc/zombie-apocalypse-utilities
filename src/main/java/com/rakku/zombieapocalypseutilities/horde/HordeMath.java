package com.rakku.zombieapocalypseutilities.horde;

import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

/** The pure rules of module F (no Minecraft types), so JUnit can test them. */
public final class HordeMath {
    /** Returned by {@link #columnSpot} when the draw found no place to stand. */
    public static final int NONE = Integer.MIN_VALUE;

    /** How many zombies a round wants: {@code min..max}, both ends included. {@code nextInt(n)} gives 0..n-1. */
    public static int amount(int min, int max, IntUnaryOperator nextInt) {
        return max <= min ? min : min + nextInt.applyAsInt(max - min + 1);
    }

    /**
     * Whether the module acts on this tick: it is on, the game is not frozen ({@code /tick freeze} stops the game time, so a
     * multiple of the round length would otherwise hold on every tick) and the level's game time is such a multiple.
     */
    public static boolean shouldRun(boolean enabled, boolean runsNormally, long gameTime, int roundTicks) {
        return enabled && runsNormally && gameTime % roundTicks == 0;
    }

    /** Whether a squared distance lies between the two distances, both ends included. */
    public static boolean inRing(double distSq, int min, int max) {
        return distSq >= (double) min * min && distSq <= (double) max * max;
    }

    /**
     * Picks the cell where a zombie would stand in one column, the way the horde has always chosen it (behavior of
     * InControl's spawner, studied for behaviour only): a height is drawn evenly from the world bottom up
     * to the surface, then the spot moves down to the first cell {@code valid} accepts. So the open surface cell gets
     * the weight of one drawn height, and every cave or building floor the weight of all the solid cells above it.
     *
     * @param surfaceTop  one above the first free cell over the surface (the heightmap value plus 2, see ZombieHorde)
     * @param bottom      lowest block y of the world
     * @param minHeight   cells below this y are never used
     * @param maxHeight   the drawn height never exceeds this
     * @param valid       whether a zombie can stand with its feet in the cell at this y
     * @return the y of the cell, or {@link #NONE}
     */
    public static int columnSpot(int surfaceTop, int bottom, int minHeight, int maxHeight, IntUnaryOperator nextInt, IntPredicate valid) {
        int height = Math.min(surfaceTop, maxHeight);
        int bound = height + 1 - bottom;
        if (bound <= 0) {
            return NONE;
        }
        int y = nextInt.applyAsInt(bound) + bottom - 1;
        while (y >= minHeight && !valid.test(y)) {
            y--;
        }
        return y < minHeight ? NONE : y;
    }

    private HordeMath() {}
}
