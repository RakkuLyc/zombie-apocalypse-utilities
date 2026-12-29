package com.rakku.zombieapocalypseutilities.gametest;

import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.spawn.DaytimeZombies;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Module A GameTests. They call the two vanilla spawn checks directly ({@code SpawnPlacements.checkSpawnRules} and
 * {@code EventHooks.checkSpawnPosition}), because natural spawning only runs near a player and the GameTest server has
 * none. The "off" batches are the positive control: the same sunlit spot must be refused when the module is off,
 * otherwise an "accepted" answer would not prove the module did it.
 *
 * <p>Tests of one batch share the static {@link DaytimeZombies} state, so each published state has its own batch.
 */
@GameTestHolder(ZombieApocalypseUtilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DaytimeZombiesGameTests {
    private static final String EMPTY = "empty";
    private static final String ON = "daytimeZombiesOn";
    /** allowInLitAreas = false, with a glowstone beside the spot. Alone in its batch: its light would reach the other tests. */
    private static final String STRICT_LIT = "daytimeZombiesStrictLit";
    /** allowInLitAreas = false, in a stone shaft that keeps block light out. */
    private static final String STRICT_SHAFT = "daytimeZombiesStrictShaft";
    private static final String MODULE_OFF = "daytimeZombiesOff";
    private static final String CHANCE_ZERO = "daytimeZombiesChanceZero";
    private static final String CHANCE_THIRTY = "daytimeZombiesChanceThirty";
    /** Ticks to wait so light has propagated and the sky brightness has been updated after setting the time. */
    private static final int SETTLE = 20;
    /** Ticks the shaft tests may wait for the light engine. */
    private static final int LIGHT_PATIENCE = 200;

    @BeforeBatch(batch = ON)
    public static void beforeOn(ServerLevel level) {
        DaytimeZombies.publish(true, 100, true, false);
        noon(level);
    }

    @BeforeBatch(batch = STRICT_LIT)
    public static void beforeStrictLit(ServerLevel level) {
        DaytimeZombies.publish(true, 100, false, false);
        noon(level);
    }

    @AfterBatch(batch = STRICT_LIT)
    public static void afterStrictLit(ServerLevel level) {
        DaytimeZombies.rebuild();
    }

    @BeforeBatch(batch = STRICT_SHAFT)
    public static void beforeStrictShaft(ServerLevel level) {
        DaytimeZombies.publish(true, 100, false, false);
        noon(level);
    }

    @AfterBatch(batch = STRICT_SHAFT)
    public static void afterStrictShaft(ServerLevel level) {
        DaytimeZombies.rebuild();
    }

    @BeforeBatch(batch = MODULE_OFF)
    public static void beforeOff(ServerLevel level) {
        DaytimeZombies.publish(false, 100, true, false);
        noon(level);
    }

    @BeforeBatch(batch = CHANCE_THIRTY)
    public static void beforeChanceThirty(ServerLevel level) {
        DaytimeZombies.publish(true, 30, true, false);
        noon(level);
    }

    @AfterBatch(batch = CHANCE_THIRTY)
    public static void afterChanceThirty(ServerLevel level) {
        DaytimeZombies.rebuild();
    }

    @BeforeBatch(batch = CHANCE_ZERO)
    public static void beforeChanceZero(ServerLevel level) {
        DaytimeZombies.publish(true, 0, true, false);
        noon(level);
    }

    @AfterBatch(batch = ON)
    public static void afterOn(ServerLevel level) {
        DaytimeZombies.rebuild();
    }

    @AfterBatch(batch = MODULE_OFF)
    public static void afterOff(ServerLevel level) {
        DaytimeZombies.rebuild();
    }

    @AfterBatch(batch = CHANCE_ZERO)
    public static void afterChanceZero(ServerLevel level) {
        DaytimeZombies.rebuild();
    }

    private static void noon(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(6000);
        level.setWeatherParameters(24000, 0, false, false);
    }

    /** A stone floor with two blocks of open air above the middle, under the open sky. */
    private static BlockPos spot(GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        return helper.absolutePos(new BlockPos(1, 1, 1));
    }

    /** The same floor as {@link #spot}, plus stone walls on the four sides of the spot, 3 blocks high, open on top. */
    private static BlockPos shaft(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(0, y, 1, Blocks.STONE);
            helper.setBlock(2, y, 1, Blocks.STONE);
            helper.setBlock(1, y, 0, Blocks.STONE);
            helper.setBlock(1, y, 2, Blocks.STONE);
        }
        return pos;
    }

    private static int blockLight(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos);
    }

    private static boolean gate1(GameTestHelper helper, EntityType<? extends net.minecraft.world.entity.Mob> type, MobSpawnType spawnType, BlockPos pos) {
        @SuppressWarnings({"unchecked", "rawtypes"})
        boolean r = SpawnPlacements.checkSpawnRules((EntityType) type, helper.getLevel(), spawnType, pos, helper.getLevel().getRandom());
        return r;
    }

    private static boolean gate2(GameTestHelper helper, BlockPos pos) {
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        zombie.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return EventHooks.checkSpawnPosition(zombie, helper.getLevel(), MobSpawnType.NATURAL);
    }

    // ---- module on, chance 100 ----

    /** Another mod's FAIL on the placement check stays a FAIL (the listener only looks at this test's spot). */
    @GameTest(template = EMPTY, batch = ON, timeoutTicks = SETTLE + 20)
    public static void anotherModsRefusalOfThePlaceIsKept(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Consumer<MobSpawnEvent.SpawnPlacementCheck> refuse = e -> {
            if (e.getPos().equals(pos)) {
                e.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
            }
        };
        helper.runAtTickTime(SETTLE, () -> {
            boolean refused;
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, MobSpawnEvent.SpawnPlacementCheck.class, refuse);
            try {
                refused = !gate1(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, pos);
            } finally {
                NeoForge.EVENT_BUS.unregister(refuse);
            }
            helper.assertTrue(refused, "another mod's FAIL was turned into SUCCEED by check 1");
            helper.assertTrue(gate1(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, pos), "control: check 1 refused without the other mod");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = ON, timeoutTicks = SETTLE + 20)
    public static void anotherModsRefusalOfTheZombieIsKept(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Consumer<MobSpawnEvent.PositionCheck> refuse = e -> {
            if (e.getEntity().blockPosition().equals(pos)) {
                e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            }
        };
        helper.runAtTickTime(SETTLE, () -> {
            boolean refused;
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, MobSpawnEvent.PositionCheck.class, refuse);
            try {
                refused = !gate2(helper, pos);
            } finally {
                NeoForge.EVENT_BUS.unregister(refuse);
            }
            helper.assertTrue(refused, "another mod's FAIL was turned into SUCCEED by check 2");
            helper.assertTrue(gate2(helper, pos), "control: check 2 refused without the other mod");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = ON, timeoutTicks = SETTLE + 20)
    public static void onAcceptsANaturalZombieAtNoonThroughBothChecks(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        helper.runAtTickTime(SETTLE, () -> {
            helper.assertTrue(gate1(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, pos), "check 1 (placement) refused a zombie at noon with chance 100");
            helper.assertTrue(gate2(helper, pos), "check 2 (position) refused a zombie at noon with chance 100");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = ON, timeoutTicks = SETTLE + 20)
    public static void onDoesNotTouchOtherTypesOrOtherSpawnTypes(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        helper.runAtTickTime(SETTLE, () -> {
            helper.assertFalse(gate1(helper, EntityType.SKELETON, MobSpawnType.NATURAL, pos), "a skeleton was allowed at noon");
            helper.assertFalse(gate1(helper, EntityType.ZOMBIE, MobSpawnType.CHUNK_GENERATION, pos), "a non-natural zombie spawn was allowed at noon");
            helper.succeed();
        });
    }

    /**
     * allowInLitAreas = false and a glowstone next to the spot (block light 14, above the limit of 7): both checks must
     * refuse. The ON batch accepts the same kind of spot because it allows lit areas. The glowstone is removed before
     * the test ends, with time for the light engine, because structures are reused by the next batches.
     */
    @GameTest(template = EMPTY, batch = STRICT_LIT, timeoutTicks = 2 * SETTLE + 20)
    public static void strictLightRefusesASpotNextToGlowstone(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        helper.setBlock(2, 1, 1, Blocks.GLOWSTONE);
        helper.runAtTickTime(SETTLE, () -> {
            helper.assertTrue(blockLight(helper, pos) > 7, "the spot is not lit above 7, so this test proves nothing: " + blockLight(helper, pos));
            helper.assertFalse(gate1(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, pos), "check 1 accepted a lit spot with allowInLitAreas = false");
            helper.assertFalse(gate2(helper, pos), "check 2 accepted a lit spot with allowInLitAreas = false");
            helper.setBlock(2, 1, 1, Blocks.AIR);
            helper.runAfterDelay(SETTLE, helper::succeed);
        });
    }

    /**
     * The default path: allowInLitAreas = false and an unlit but sunlit spot. A 1x1 stone shaft open to the sky keeps
     * the sky light at 15 (so vanilla still refuses at noon) while block light from outside must climb over the walls.
     * The guards are asserted first, so a failure says whether the shaft setup or the module is wrong.
     */
    @GameTest(template = EMPTY, batch = STRICT_SHAFT, timeoutTicks = LIGHT_PATIENCE)
    public static void strictLightAcceptsAnUnlitSunlitSpot(GameTestHelper helper) {
        BlockPos pos = shaft(helper);
        // polled until the light engine (it runs on its own thread) has finished: a fixed wait failed 2 runs in about 20 once the
        // building tests were added and the server was busier; the checks themselves are unchanged
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() >= SETTLE, "settling (the original fixed wait is kept as the minimum)");
            helper.assertTrue(blockLight(helper, pos) <= 7, "shaft setup: block light is " + blockLight(helper, pos) + ", expected 7 or less");
            helper.assertTrue(helper.getLevel().getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) == 15, "shaft setup: sky light is not 15");
            helper.assertTrue(gate1(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, pos), "check 1 refused an unlit sunlit spot with allowInLitAreas = false");
            helper.assertTrue(gate2(helper, pos), "check 2 refused an unlit sunlit spot with allowInLitAreas = false");
        });
    }

    // ---- positive controls: the same spot, module off or chance 0 ----

    @GameTest(template = EMPTY, batch = MODULE_OFF, timeoutTicks = SETTLE + 20)
    public static void offRefusesTheSameSpot(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        helper.runAtTickTime(SETTLE, () -> {
            helper.assertFalse(gate1(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, pos), "with the module off check 1 should be the vanilla refusal");
            helper.assertFalse(gate2(helper, pos), "with the module off check 2 should be the vanilla refusal");
            helper.succeed();
        });
    }

    /** Control for the shaft test: the very same unlit, sunlit spot must be refused by vanilla when the module is off. */
    @GameTest(template = EMPTY, batch = MODULE_OFF, timeoutTicks = LIGHT_PATIENCE)
    public static void offRefusesTheShaftSpot(GameTestHelper helper) {
        BlockPos pos = shaft(helper);
        helper.succeedWhen(() -> { // polled for the light engine, see strictLightAcceptsAnUnlitSunlitSpot
            helper.assertTrue(helper.getTick() >= SETTLE, "settling");
            helper.assertTrue(helper.getLevel().getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) == 15, "shaft setup: sky light is not 15");
            helper.assertFalse(gate1(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, pos), "with the module off check 1 should be the vanilla refusal in the shaft");
            helper.assertFalse(gate2(helper, pos), "with the module off check 2 should be the vanilla refusal in the shaft");
        });
    }

    /** With chance 30, about 300 of 1000 checks of the same spot accept (the allowed range is more than 5 standard deviations). */
    @GameTest(template = EMPTY, batch = CHANCE_THIRTY, timeoutTicks = SETTLE + 20)
    public static void chanceThirtyAcceptsAboutThirtyPercent(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        helper.runAtTickTime(SETTLE, () -> {
            int accepted = 0;
            for (int i = 0; i < 1000; i++) {
                if (gate1(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, pos)) {
                    accepted++;
                }
            }
            helper.assertTrue(accepted >= 220 && accepted <= 380, "chance 30 accepted " + accepted + " of 1000 checks");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = CHANCE_ZERO, timeoutTicks = SETTLE + 20)
    public static void chanceZeroRefusesTheSameSpot(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        helper.runAtTickTime(SETTLE, () -> {
            helper.assertFalse(gate1(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, pos), "with chance 0 check 1 should be the vanilla refusal");
            helper.assertFalse(gate2(helper, pos), "with chance 0 check 2 should be the vanilla refusal");
            helper.succeed();
        });
    }

    private DaytimeZombiesGameTests() {}
}
