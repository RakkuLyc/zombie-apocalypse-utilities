package com.rakku.zombieapocalypseutilities.breaking;

/**
 * The numbers behind gradual breaking (the formula chosen for this mod). A block has a "life" that grows
 * with its hardness; every hit does some damage; the block breaks when the damage reaches the life. Pure functions,
 * no game classes, so the JUnit tests can run them.
 */
public final class BreakMath {
    /** Volume of a zombie's hitbox (0.6 x 0.6 x 1.95), the size at which the damage is not scaled. */
    public static final double ZOMBIE_VOLUME = 0.6 * 0.6 * 1.95;

    /** Life of a block: {@code max(1, round(hardness ^ exponent * multiplier))}. Dirt (0.5) is 2, stone (1.5) is 6, obsidian (50) is 111. */
    public static int life(double hardness, double exponent, double multiplier) {
        double life = Math.pow(Math.max(hardness, 0.0), exponent) * multiplier;
        return (int) Math.max(1L, Math.round(life));
    }

    /** Hitbox volume of a mob relative to a zombie's (a baby zombie is 0.125). */
    public static double volumeRatio(double width, double height) {
        return width * width * height / ZOMBIE_VOLUME;
    }

    /**
     * Damage of one hit: {@code base * sqrt(volumeRatio) * sqrt(toolSpeed)}. An empty hand has speed 1, which is the
     * floor (a tool never makes a hit weaker); a baby zombie hits for about 35%, an iron pickaxe on stone about 2.4 times.
     */
    public static double damage(double base, double volumeRatio, double toolSpeed) {
        return base * Math.sqrt(Math.max(volumeRatio, 0.0)) * Math.sqrt(Math.max(toolSpeed, 1.0));
    }

    /**
     * How long damage on a block lasts, in ticks: the configured time, but never so short that it is gone before the next
     * hit of the same mob (one second more than the hit interval at least), or no block would ever break.
     */
    public static int expiry(int expiryTicks, int hitIntervalTicks) {
        return Math.max(expiryTicks, hitIntervalTicks + 20);
    }

    /** Crack stage 0-9 shown on the block for the damage done so far. */
    public static int stage(double damage, int life) {
        int stage = (int) (damage * 10.0 / Math.max(life, 1));
        return Math.max(0, Math.min(9, stage));
    }

    private BreakMath() {}
}
