package com.rakku.zombieapocalypseutilities.breaking;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BreakMathTest {
    private static final double EXP = 0.85;
    private static final double MUL = 4.0;

    @Test
    void lifeOfCommonBlocksWithTheDefaults() {
        assertEquals(2, BreakMath.life(0.5, EXP, MUL), "dirt");
        assertEquals(6, BreakMath.life(1.5, EXP, MUL), "stone");
        assertEquals(10, BreakMath.life(3.0, EXP, MUL), "deepslate");
        assertEquals(16, BreakMath.life(5.0, EXP, MUL), "iron door");
        assertEquals(111, BreakMath.life(50.0, EXP, MUL), "obsidian");
    }

    @Test
    void lifeIsAtLeastOne() {
        assertEquals(1, BreakMath.life(0.0, EXP, MUL));
        assertEquals(1, BreakMath.life(-1.0, EXP, MUL));
        assertEquals(1, BreakMath.life(0.01, EXP, MUL));
    }

    @Test
    void lifeFollowsTheSettings() {
        assertEquals(11, BreakMath.life(1.5, EXP, 8.0), "a doubled multiplier doubles the life (5.65 -> 11.29, rounded)");
        assertEquals(2, BreakMath.life(1.5, 0.0, 2.0), "exponent 0 makes every block the same");
    }

    @Test
    void aZombieSizedMobWithAnEmptyHandDoesTheBaseDamage() {
        assertEquals(1.0, BreakMath.volumeRatio(0.6, 1.95), 1.0E-9);
        assertEquals(2.0, BreakMath.damage(2.0, 1.0, 1.0), 1.0E-9);
    }

    @Test
    void aBabyZombieHitsForAboutAThirdAndAPickaxeAddsSpeed() {
        double baby = BreakMath.volumeRatio(0.3, 0.975);
        assertEquals(0.125, baby, 1.0E-9);
        assertEquals(2.0 * Math.sqrt(0.125), BreakMath.damage(2.0, baby, 1.0), 1.0E-9);
        assertEquals(2.0 * Math.sqrt(6.0), BreakMath.damage(2.0, 1.0, 6.0), 1.0E-9, "iron pickaxe on stone has speed 6");
    }

    @Test
    void aSlowToolNeverMakesAHitWeaker() {
        assertEquals(2.0, BreakMath.damage(2.0, 1.0, 0.2), 1.0E-9);
        assertEquals(2.0, BreakMath.damage(2.0, 1.0, 0.0), 1.0E-9);
    }

    @Test
    void stoneBreaksInThreeHitsAndDirtInOne() {
        assertEquals(1, Math.ceil(2.0 / BreakMath.life(0.5, EXP, MUL)), "dirt");
        assertEquals(3, (int) Math.ceil(BreakMath.life(1.5, EXP, MUL) / 2.0), "stone");
    }

    @Test
    void crackStageGoesFromZeroToNineAndNeverBeyond() {
        assertEquals(0, BreakMath.stage(0.0, 10));
        assertEquals(1, BreakMath.stage(1.0, 10));
        assertEquals(5, BreakMath.stage(5.0, 10));
        assertEquals(9, BreakMath.stage(9.9, 10));
        assertEquals(9, BreakMath.stage(500.0, 10));
        assertEquals(0, BreakMath.stage(-3.0, 10));
        assertEquals(9, BreakMath.stage(1.0, 0), "a zero life does not divide by zero");
    }

    @Test
    void damageAlwaysLastsUntilTheNextHit() {
        assertEquals(100, BreakMath.expiry(100, 20), "the defaults are kept");
        assertEquals(80, BreakMath.expiry(20, 60), "one second more than the hit interval");
        assertEquals(220, BreakMath.expiry(20, 200));
    }
}
