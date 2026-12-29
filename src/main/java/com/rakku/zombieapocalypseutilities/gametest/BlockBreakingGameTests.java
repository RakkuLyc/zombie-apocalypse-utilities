package com.rakku.zombieapocalypseutilities.gametest;

import com.mojang.authlib.GameProfile;
import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.breaking.AimMemory;
import com.rakku.zombieapocalypseutilities.breaking.BlockBreaking;
import com.rakku.zombieapocalypseutilities.breaking.BreakBlockGoal;
import com.rakku.zombieapocalypseutilities.building.PlacedBlocks;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Module D1 GameTests. The arena is 9 x 9 with a stone floor; a wall of three blocks stands across it at {@code x = 5},
 * a zombie stands at {@code x = 1} and a target (an iron golem without AI, which cannot fight or move) at {@code x = 8}.
 *
 * <p>The "wall broken" check looks at the two blocks a zombie must clear (y = 1 and 2).
 *
 * <p>Every "the wall stays" test has a control in the same test: after the waiting time the blocker is replaced by dirt
 * and the zombie must then break through, which shows that the zombie was able to dig all along and was held back by
 * the rule under test, not by a broken setup. Tests of a batch share the static settings, so a test that needs other
 * settings has its own batch, and every batch ends by rebuilding the real settings from the config.
 */
@GameTestHolder(ZombieApocalypseUtilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlockBreakingGameTests {
    private static final String ARENA = "arena";
    private static final String ON = "brkOn";
    private static final String GATED = "brkGated";
    private static final String OFF = "brkOff";
    private static final String MAX_HARDNESS = "brkMaxHardness";
    private static final String GRIEF_RESPECTED = "brkGriefRespected";
    private static final String GRIEF_IGNORED = "brkGriefIgnored";
    private static final String MEMORY = "brkMemory";
    private static final String NO_MEMORY = "brkNoMemory";
    private static final String NO_DROPS = "brkNoDrops";
    private static final String SLOW_HITS = "brkSlowHits";
    private static final String REMOVED = "brkRemovedBreaker";
    private static final int WALL_X = 5;
    /** Ticks a held-back zombie is given to show that it does not break the wall (stone would take about 80). */
    private static final int WAIT = 260;
    /** Ticks the control zombie is given to break dirt after the wait (the stuck time is 30). */
    private static final int CONTROL = 150;

    private static BlockBreaking.State base() {
        return BlockBreaking.State.defaults(Set.of(EntityType.ZOMBIE)).withStartDay(0);
    }

    private static void night(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(18000); // day 0, and the zombies do not burn
        level.setWeatherParameters(24000, 0, false, false);
    }

    private static void batch(ServerLevel level, BlockBreaking.State state) {
        night(level);
        BlockBreaking.publish(state);
    }

    @BeforeBatch(batch = ON) public static void beforeOn(ServerLevel l) { batch(l, base()); }
    @BeforeBatch(batch = GATED) public static void beforeGated(ServerLevel l) { batch(l, base().withStartDay(1)); }
    @BeforeBatch(batch = OFF) public static void beforeOff(ServerLevel l) { batch(l, base().withEnabled(false)); }
    @BeforeBatch(batch = MAX_HARDNESS) public static void beforeMaxHardness(ServerLevel l) { batch(l, base().withMaxHardness(1.0)); }
    // stuck after 10 ticks, not 30: the zombie shuffles along the wall while its target is alive, and with 30 the target (forgotten 60 ticks after the sight is cut) was sometimes forgotten before the stuck time was over
    @BeforeBatch(batch = MEMORY) public static void beforeMemory(ServerLevel l) { batch(l, base().withStuckTicks(10)); }
    @BeforeBatch(batch = NO_MEMORY) public static void beforeNoMemory(ServerLevel l) { batch(l, base().withMemoryTicks(0)); }
    @BeforeBatch(batch = NO_DROPS) public static void beforeNoDrops(ServerLevel l) { batch(l, base().withDropItems(false)); }

    @BeforeBatch(batch = SLOW_HITS) public static void beforeSlowHits(ServerLevel l) { batch(l, base().withTiming(60, 20)); }
    @BeforeBatch(batch = REMOVED) public static void beforeRemoved(ServerLevel l) { batch(l, base().withTiming(40, 100)); }
    @AfterBatch(batch = SLOW_HITS) public static void afterSlowHits(ServerLevel l) { BlockBreaking.rebuild(); }
    @AfterBatch(batch = REMOVED) public static void afterRemoved(ServerLevel l) { BlockBreaking.rebuild(); }

    @BeforeBatch(batch = GRIEF_RESPECTED)
    public static void beforeGriefRespected(ServerLevel l) {
        batch(l, base());
        l.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, l.getServer());
    }

    @BeforeBatch(batch = GRIEF_IGNORED)
    public static void beforeGriefIgnored(ServerLevel l) {
        batch(l, base().withRespectMobGriefing(false));
        l.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, l.getServer());
    }

    @AfterBatch(batch = ON) public static void afterOn(ServerLevel l) { BlockBreaking.rebuild(); }
    @AfterBatch(batch = GATED) public static void afterGated(ServerLevel l) { BlockBreaking.rebuild(); }
    @AfterBatch(batch = OFF) public static void afterOff(ServerLevel l) { BlockBreaking.rebuild(); }
    @AfterBatch(batch = MAX_HARDNESS) public static void afterMaxHardness(ServerLevel l) { BlockBreaking.rebuild(); }
    @AfterBatch(batch = MEMORY) public static void afterMemory(ServerLevel l) { BlockBreaking.rebuild(); }
    @AfterBatch(batch = NO_MEMORY) public static void afterNoMemory(ServerLevel l) { BlockBreaking.rebuild(); }
    @AfterBatch(batch = NO_DROPS) public static void afterNoDrops(ServerLevel l) { BlockBreaking.rebuild(); }

    @AfterBatch(batch = GRIEF_RESPECTED)
    public static void afterGriefRespected(ServerLevel l) {
        l.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, l.getServer());
        BlockBreaking.rebuild();
    }

    @AfterBatch(batch = GRIEF_IGNORED)
    public static void afterGriefIgnored(ServerLevel l) {
        l.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, l.getServer());
        BlockBreaking.rebuild();
    }

    // ---- setup helpers ----

    /** Stone floor, and a ring of bedrock around the arena so that a zombie cannot walk around the wall (bedrock is never broken). */
    private static void floor(GameTestHelper helper) {
        for (int x = -1; x <= 9; x++) {
            for (int z = -1; z <= 9; z++) {
                boolean rim = x == -1 || x == 9 || z == -1 || z == 9;
                helper.setBlock(x, 0, z, rim ? Blocks.BEDROCK : Blocks.STONE);
                if (rim) {
                    for (int y = 1; y <= 4; y++) {
                        helper.setBlock(x, y, z, Blocks.BEDROCK);
                    }
                }
            }
        }
    }

    /**
     * The wall is three blocks high although a zombie only needs two cleared: with two, a zombie that hops sees the target over
     * the top, the vanilla target goal starts and forgets the target again after three seconds, which makes the tests vary.
     */
    private static void wall(GameTestHelper helper, Block block) {
        for (int z = 0; z < 9; z++) {
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(WALL_X, y, z, block);
            }
        }
    }

    private static boolean wallBroken(GameTestHelper helper) {
        for (int z = 0; z < 9; z++) {
            for (int y = 1; y <= 2; y++) {
                if (helper.getBlockState(new BlockPos(WALL_X, y, z)).isAir()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int airCount(GameTestHelper helper) {
        int air = 0;
        for (int z = 0; z < 9; z++) {
            for (int y = 1; y <= 3; y++) {
                if (helper.getBlockState(new BlockPos(WALL_X, y, z)).isAir()) {
                    air++;
                }
            }
        }
        return air;
    }

    private static <T extends Mob> T prepare(T mob) {
        mob.setPersistenceRequired();
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // no burning if the sun is up
        return mob;
    }

    private static Zombie zombie(GameTestHelper helper, int x, int y, int z) {
        return prepare(helper.spawn(EntityType.ZOMBIE, x, y, z));
    }

    private static IronGolem golem(GameTestHelper helper, int x, int y, int z) {
        IronGolem golem = helper.spawn(EntityType.IRON_GOLEM, x, y, z);
        golem.setNoAi(true);
        golem.setPersistenceRequired();
        return golem;
    }

    /** Standard scene: floor, a wall of {@code blocker}, a zombie that has the golem as its target. */
    private static Zombie scene(GameTestHelper helper, Block blocker) {
        floor(helper);
        wall(helper, blocker);
        Zombie zombie = zombie(helper, 1, 1, 4);
        zombie.setTarget(golem(helper, 8, 1, 4));
        return zombie;
    }

    /** The wall of {@code blocker} must still stand after {@link #WAIT}; then it becomes dirt and must be broken within {@link #CONTROL}. */
    private static void heldBackThenControl(GameTestHelper helper, Block blocker, String why) {
        scene(helper, blocker);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertFalse(wallBroken(helper), why);
            wall(helper, Blocks.DIRT); // the control
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(wallBroken(helper), "control: the zombie did not break a dirt wall either, so the zombie was never able to dig in this test");
            helper.succeed();
        });
    }

    /**
     * A wall of thin iron doors or trapdoors, two high with bedrock above, between the zombie and its target: it must stand, and
     * then a dirt wall in the same place (the control) must be broken.
     */
    private static void thinIronHeldBackThenControl(GameTestHelper helper, BlockState lower, BlockState upper, String why) {
        scene(helper, Blocks.BEDROCK);
        for (int z = 0; z < 9; z++) {
            BlockPos low = helper.absolutePos(new BlockPos(WALL_X, 1, z));
            // flag 18: no neighbour updates, which would drop a door half that is set before the other one
            helper.getLevel().setBlock(low, lower, 18);
            helper.getLevel().setBlock(low.above(), upper, 18);
        }
        helper.runAtTickTime(WAIT, () -> {
            for (int z = 0; z < 9; z++) {
                helper.assertTrue(helper.getBlockState(new BlockPos(WALL_X, 1, z)).is(lower.getBlock())
                    && helper.getBlockState(new BlockPos(WALL_X, 2, z)).is(upper.getBlock()), why + " (at z " + z + ")");
            }
            wall(helper, Blocks.DIRT); // the control
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(wallBroken(helper), "control: the zombie did not break a dirt wall either, so the zombie was never able to dig in this test");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 440)
    public static void anIronDoorIsNeverBroken(GameTestHelper helper) {
        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        thinIronHeldBackThenControl(helper, door, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), "the zombie broke an iron door");
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 440)
    public static void anIronTrapdoorIsNeverBroken(GameTestHelper helper) {
        BlockState trapdoor = Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST)
            .setValue(TrapDoorBlock.OPEN, true);
        thinIronHeldBackThenControl(helper, trapdoor, trapdoor, "the zombie broke an iron trapdoor");
    }

    /** Records every cell of the wall as a block a mob placed, as {@code recordedAs}, in the store the placing goals use. */
    private static void recordWallAsPlaced(GameTestHelper helper, Block recordedAs) {
        for (int z = 0; z < 9; z++) {
            for (int y = 1; y <= 3; y++) {
                long pos = helper.absolutePos(new BlockPos(WALL_X, y, z)).asLong();
                PlacedBlocks.add(helper.getLevel().dimension(), pos, recordedAs.defaultBlockState(), helper.getLevel().getGameTime());
            }
        }
    }

    private static void forgetWall(GameTestHelper helper) {
        for (int z = 0; z < 9; z++) {
            for (int y = 1; y <= 3; y++) {
                PlacedBlocks.remove(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(WALL_X, y, z)).asLong());
            }
        }
    }

    // ---- tests ----

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 400)
    public static void aZombieBreaksADirtWallAndWalksThroughToItsTarget(GameTestHelper helper) {
        Zombie zombie = scene(helper, Blocks.DIRT);
        helper.succeedWhen(() -> helper.assertTrue(zombie.getX() > helper.absolutePos(new BlockPos(WALL_X + 1, 1, 4)).getX(),
            "the zombie did not get through the dirt wall"));
    }

    /**
     * How long the zombie takes between breaking the first and the second block of the wall (the one at its feet, then the one
     * at its head). It does not depend on when the zombie reached the wall, which varies a lot. The second block starts right
     * after the first, so the gap is the hits needed: stone (life 6, damage 2) three hits, 40 ticks or more (more when the zombie
     * moves in between and has to stand still again, seen up to 110); a single hit would give about 2.
     */
    private static void measureGapBetweenTheFirstTwoBreaks(GameTestHelper helper, Block block, int minGap, int maxGap, String what) {
        scene(helper, block);
        AtomicLong first = new AtomicLong(-1);
        AtomicLong second = new AtomicLong(-1);
        helper.onEachTick(() -> {
            int air = airCount(helper);
            if (first.get() < 0 && air >= 1) {
                first.set(helper.getTick());
            }
            if (second.get() < 0 && air >= 2) {
                second.set(helper.getTick());
            }
        });
        helper.runAtTickTime(300, () -> {
            long gap = second.get() - first.get();
            System.out.println("BRK-TIME " + what + ": first break at tick " + first.get() + ", second at " + second.get() + ", gap " + gap);
            helper.assertTrue(first.get() >= 30 && second.get() >= 0, what + ": the zombie did not break two blocks (first " + first.get() + ", second " + second.get() + ")");
            helper.assertTrue(gap >= minGap && gap <= maxGap, what + ": gap between the first two breaks was " + gap + " ticks, expected " + minGap + " to " + maxGap);
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 340)
    public static void stoneNeedsAtLeastThreeHits(GameTestHelper helper) {
        // only the lower bound is firm: if the zombie moves between the two blocks the gap grows. That dirt takes one hit is in BreakMathTest.
        measureGapBetweenTheFirstTwoBreaks(helper, Blocks.STONE, 35, 250, "stone");
    }

    /** Items on the ground inside this test's arena. */
    private static String items(GameTestHelper helper) {
        StringBuilder out = new StringBuilder();
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2))) {
            out.append(item.getItem().getCount()).append(' ').append(item.getItem().getItem()).append("; ");
        }
        return out.toString();
    }

    private static int count(GameTestHelper helper, net.minecraft.world.item.Item what) {
        int n = 0;
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2))) {
            if (item.getItem().is(what)) {
                n += item.getItem().getCount();
            }
        }
        return n;
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 340)
    public static void aBrokenStoneBlockDropsCobblestoneWithNoTool(GameTestHelper helper) {
        scene(helper, Blocks.STONE);
        helper.runAtTickTime(320, () -> {
            System.out.println("BRK-DROPS stone with an empty hand: " + items(helper));
            helper.assertTrue(wallBroken(helper), "the stone wall was not broken");
            helper.assertTrue(count(helper, Items.COBBLESTONE) >= 1, "a broken stone block dropped no cobblestone, items: " + items(helper));
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = NO_DROPS, timeoutTicks = 340)
    public static void withDropItemsOffABrokenBlockDropsNothing(GameTestHelper helper) {
        scene(helper, Blocks.DIRT);
        helper.runAtTickTime(320, () -> {
            helper.assertTrue(wallBroken(helper), "the dirt wall was not broken, so the test proves nothing about drops");
            helper.assertTrue(items(helper).isEmpty(), "dropItems is false but items were dropped: " + items(helper));
            helper.succeed();
        });
    }

    /**
     * Blocks that a mob placed (a pillar, a bridge, a cover block) are not chewed by zombies. The wall is dirt, which a zombie breaks in
     * one hit, and every cell is recorded as placed: it must stand through {@link #WAIT}. The control forgets the records, and the very
     * same wall must then be broken: the records are the only difference.
     */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = WAIT + CONTROL + 40)
    public static void blocksThatAMobPlacedAreNotBrokenByZombies(GameTestHelper helper) {
        scene(helper, Blocks.DIRT);
        recordWallAsPlaced(helper, Blocks.DIRT);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertFalse(wallBroken(helper), "the zombie broke a block that a mob placed");
            forgetWall(helper); // the control
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(wallBroken(helper), "control: with the records forgotten the zombie did not break the dirt wall either");
            helper.succeed();
        });
    }

    /** A recorded cell that now holds a different block (the placed block was replaced) is an ordinary block again: stone is broken. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void aRecordedCellThatHoldsAnotherBlockIsBrokenAsUsual(GameTestHelper helper) {
        scene(helper, Blocks.STONE);
        recordWallAsPlaced(helper, Blocks.DIRT); // the records say dirt, the world holds stone
        helper.succeedWhen(() -> {
            helper.assertTrue(wallBroken(helper), "the zombie did not break stone in cells recorded as dirt");
            forgetWall(helper);
        });
    }

    /** Grass or mycelium that grew on dirt a mob placed is still that placed block: it stands until the records are forgotten. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = WAIT + CONTROL + 40)
    public static void placedDirtThatGrewGrassIsStillNotBroken(GameTestHelper helper) {
        scene(helper, Blocks.GRASS_BLOCK);
        recordWallAsPlaced(helper, Blocks.DIRT);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertFalse(wallBroken(helper), "the zombie broke placed dirt once grass grew on it");
            forgetWall(helper); // the control
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(wallBroken(helper), "control: with the records forgotten the zombie did not break the grass wall either");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = WAIT + CONTROL + 40)
    public static void blocksInTheProtectedTagAreNeverBroken(GameTestHelper helper) {
        // a beacon has hardness 3 (life 10, about 5 hits): unprotected it would fall well inside the waiting time
        heldBackThenControl(helper, Blocks.BEACON, "the zombie broke a beacon, which is in the zombie_unbreakable tag");
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = WAIT + CONTROL + 40)
    public static void aHuskOutsideTheBreakersListDoesNotBreakAndAZombieDoes(GameTestHelper helper) {
        floor(helper);
        wall(helper, Blocks.DIRT);
        Husk husk = prepare(helper.spawn(EntityType.HUSK, 1, 1, 4));
        IronGolem golem = golem(helper, 8, 1, 4);
        husk.setTarget(golem);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertFalse(wallBroken(helper), "a husk, which is not in the breakers list, broke the wall");
            husk.discard();
            zombie(helper, 1, 1, 4).setTarget(golem);
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(wallBroken(helper), "control: a zombie spawned afterwards did not break the dirt wall either");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 300)
    public static void aZombieDigsUpToReachATargetOnTheCeiling(GameTestHelper helper) {
        floor(helper);
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 3, z, Blocks.DIRT);
            }
        }
        zombie(helper, 4, 1, 4).setTarget(golem(helper, 4, 4, 4));
        helper.succeedWhen(() -> helper.assertTrue(helper.getBlockState(new BlockPos(4, 3, 4)).isAir(),
            "the ceiling block above the zombie, between it and the target, was not broken"));
    }

    /** The zombie is in a pit: the ground beyond x = 3 is {@code height} blocks higher, and the target stands on it. */
    private static Zombie pit(GameTestHelper helper, int height) {
        floor(helper);
        for (int x = 3; x <= 8; x++) {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y <= height; y++) {
                    helper.setBlock(x, y, z, Blocks.DIRT);
                }
            }
        }
        Zombie zombie = zombie(helper, 1, 1, 4);
        zombie.setTarget(golem(helper, 7, height + 1, 4));
        return zombie;
    }

    private static boolean columnIntact(GameTestHelper helper, int x, int y) {
        for (int z = 0; z < 9; z++) {
            if (helper.getBlockState(new BlockPos(x, y, z)).isAir()) {
                return false;
            }
        }
        return true;
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 600)
    public static void aZombieInATwoBlockPitBreaksOnlyTheUpperBlockAndClimbsOut(GameTestHelper helper) {
        Zombie zombie = pit(helper, 2);
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getY() >= helper.absolutePos(new BlockPos(0, 3, 0)).getY() - 0.1 && zombie.getX() > helper.absolutePos(new BlockPos(4, 0, 0)).getX(),
                "the zombie did not climb out of the pit onto the higher ground: y " + zombie.getY());
            helper.assertTrue(columnIntact(helper, 3, 1), "the zombie broke the block at its feet, which is the step it needs");
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 700)
    public static void aZombieInARoofedPitAlsoClearsTheRoomItNeedsToJump(GameTestHelper helper) {
        Zombie zombie = pit(helper, 2);
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 3, z, Blocks.DIRT); // a roof over the pit, one block above the zombie's head
            }
        }
        helper.succeedWhen(() -> helper.assertTrue(zombie.getY() >= helper.absolutePos(new BlockPos(0, 3, 0)).getY() - 0.1
                && zombie.getX() > helper.absolutePos(new BlockPos(4, 0, 0)).getX(),
            "the zombie did not climb out of the roofed pit (it cannot jump without room above its head): y " + zombie.getY()));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 700)
    public static void aZombieInAThreeBlockPitBuildsAStaircase(GameTestHelper helper) {
        Zombie zombie = pit(helper, 3);
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getY() >= helper.absolutePos(new BlockPos(0, 4, 0)).getY() - 0.1 && zombie.getX() > helper.absolutePos(new BlockPos(5, 0, 0)).getX(),
                "the zombie did not climb out of the three-block pit: y " + zombie.getY());
            helper.assertTrue(columnIntact(helper, 3, 1), "the zombie broke the block at its feet, which is the first step");
        });
    }

    @GameTest(template = ARENA, batch = GATED, timeoutTicks = WAIT + CONTROL + 40)
    public static void nothingBreaksBeforeTheStartDay(GameTestHelper helper) {
        scene(helper, Blocks.DIRT);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertFalse(wallBroken(helper), "the wall was broken on day 0 with breakStartDay 1");
            BlockBreaking.publish(base().withStartDay(0)); // the control: the day arrives
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(wallBroken(helper), "control: with the start day reached the zombie still did not break the wall");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = OFF, timeoutTicks = WAIT + CONTROL + 40)
    public static void nothingBreaksWithTheModuleOff(GameTestHelper helper) {
        scene(helper, Blocks.DIRT);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertFalse(wallBroken(helper), "the wall was broken with the module switched off");
            BlockBreaking.publish(base()); // the control: switched on
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(wallBroken(helper), "control: with the module on again the zombie still did not break the wall");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = MAX_HARDNESS, timeoutTicks = WAIT + CONTROL + 40)
    public static void blocksHarderThanMaxHardnessAreNotBroken(GameTestHelper helper) {
        // maxHardness 1.0: stone (1.5) is too hard, dirt (0.5) is not
        heldBackThenControl(helper, Blocks.STONE, "the zombie broke stone (hardness 1.5) with maxHardness 1.0");
    }

    @GameTest(template = ARENA, batch = GRIEF_RESPECTED, timeoutTicks = WAIT + CONTROL + 40)
    public static void mobGriefingOffStopsTheBreaking(GameTestHelper helper) {
        scene(helper, Blocks.DIRT);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertFalse(wallBroken(helper), "the wall was broken with mobGriefing false and respectMobGriefing true");
            helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, helper.getLevel().getServer()); // the control
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(wallBroken(helper), "control: with mobGriefing true the zombie still did not break the wall");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = GRIEF_IGNORED, timeoutTicks = 400)
    public static void respectMobGriefingFalseBreaksEvenWithTheRuleOff(GameTestHelper helper) {
        Zombie zombie = scene(helper, Blocks.DIRT);
        helper.succeedWhen(() -> helper.assertTrue(zombie.getX() > helper.absolutePos(new BlockPos(WALL_X + 1, 1, 4)).getX(),
            "the zombie did not break through although respectMobGriefing is false"));
    }

    /**
     * The target is found the natural way (the zombie's own target goal, which needs line of sight), then a wall cuts the
     * sight. Vanilla forgets the target after about 3 seconds. A slowness effect keeps the zombie from reaching the place
     * of the wall before the target is found.
     */
    private static Zombie naturalTargetThenWall(GameTestHelper helper, Block blocker, AtomicBoolean walled, AtomicBoolean forgot) {
        floor(helper);
        golem(helper, 8, 1, 4);
        Zombie zombie = zombie(helper, 1, 1, 4);
        zombie.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 5));
        helper.onEachTick(() -> {
            if (!walled.get() && zombie.getTarget() != null) {
                wall(helper, blocker);
                zombie.removeAllEffects();
                walled.set(true);
            } else if (walled.get() && zombie.getTarget() == null) {
                forgot.set(true);
            }
        });
        return zombie;
    }

    @GameTest(template = ARENA, batch = MEMORY, timeoutTicks = 1100)
    public static void aZombieKeepsDiggingTowardsATargetItLostSightOf(GameTestHelper helper) {
        AtomicBoolean walled = new AtomicBoolean();
        AtomicBoolean forgot = new AtomicBoolean();
        naturalTargetThenWall(helper, Blocks.DEEPSLATE, walled, forgot); // life 10: about 5 hits, so 100 ticks of digging
        helper.succeedWhen(() -> {
            helper.assertTrue(walled.get(), "the zombie never found its target by itself, so the test never started");
            helper.assertTrue(forgot.get() && wallBroken(helper), "forgot the target: " + forgot.get() + ", wall broken: " + wallBroken(helper));
        });
    }

    @GameTest(template = ARENA, batch = NO_MEMORY, timeoutTicks = 600)
    public static void withoutTargetMemoryTheDiggingStopsWhenVanillaForgetsTheTarget(GameTestHelper helper) {
        AtomicBoolean walled = new AtomicBoolean();
        AtomicBoolean forgot = new AtomicBoolean();
        naturalTargetThenWall(helper, Blocks.DEEPSLATE, walled, forgot);
        helper.runAtTickTime(500, () -> {
            helper.assertTrue(walled.get(), "the zombie never found its target by itself, so the test never started");
            helper.assertTrue(forgot.get(), "control: vanilla never made the zombie forget the target, so the test proves nothing");
            helper.assertFalse(wallBroken(helper), "the deepslate wall was broken although the memory is 0 and the target was forgotten after about 3 seconds");
            helper.succeed();
        });
    }

    // ---- thin barriers, low floors, melee, forgotten targets ----

    /** A barrier one block thick across the arena, {@code height} blocks high. Set twice so that panes and fences connect. */
    private static void barrier(GameTestHelper helper, Block block, int height) {
        for (int pass = 0; pass < 2; pass++) {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y <= height; y++) {
                    BlockPos pos = helper.absolutePos(new BlockPos(WALL_X, y, z));
                    helper.getLevel().setBlock(pos, Block.updateFromNeighbourShapes(block.defaultBlockState(), helper.getLevel(), pos), 3);
                }
            }
        }
    }

    private static int missing(GameTestHelper helper, Block block, int y) {
        int missing = 0;
        for (int z = 0; z < 9; z++) {
            if (!helper.getBlockState(new BlockPos(WALL_X, y, z)).is(block)) {
                missing++;
            }
        }
        return missing;
    }

    /** The target stands right behind the barrier: within melee reach, but the zombie cannot hit through it. */
    private static void breaksTheBarrierBeforeItsTarget(GameTestHelper helper, Block block) {
        floor(helper);
        barrier(helper, block, 3);
        Zombie zombie = zombie(helper, 3, 1, 4);
        zombie.setTarget(golem(helper, 6, 1, 4));
        helper.succeedWhen(() -> helper.assertTrue(missing(helper, block, 1) + missing(helper, block, 2) > 0,
            "the barrier stands, zombie at " + helper.relativeVec(zombie.position())));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 600)
    public static void aZombieBreaksAPaneWithItsTargetRightBehind(GameTestHelper helper) {
        breaksTheBarrierBeforeItsTarget(helper, Blocks.GLASS_PANE);
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 600)
    public static void aZombieBreaksIronBarsWithItsTargetRightBehind(GameTestHelper helper) {
        breaksTheBarrierBeforeItsTarget(helper, Blocks.IRON_BARS);
    }

    /** Pressed against the pane the target is within melee reach, but not in sight: that is not a fight. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 300)
    public static void aZombiePressedAgainstAPaneDoesNotCountItsTargetAsReached(GameTestHelper helper) {
        floor(helper);
        barrier(helper, Blocks.GLASS_PANE, 3);
        Zombie zombie = zombie(helper, 4, 1, 4);
        IronGolem golem = golem(helper, 6, 1, 4);
        zombie.setTarget(golem);
        Vec3 spot = helper.absoluteVec(new Vec3(5.12, 1.0, 4.5));
        helper.onEachTick(() -> zombie.moveTo(spot.x, spot.y, spot.z));
        helper.runAtTickTime(2, () -> helper.assertTrue(zombie.isWithinMeleeAttackRange(golem) && !zombie.getSensing().hasLineOfSight(golem),
            "setup: the golem must be in reach and out of sight"));
        helper.succeedWhen(() -> helper.assertTrue(missing(helper, Blocks.GLASS_PANE, 1) + missing(helper, Blocks.GLASS_PANE, 2) > 0, "the pane stands"));
    }

    /** A baby zombie is so narrow that a pane fits between its hitbox and a box merely moved one step ahead. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 300)
    public static void aBabyZombiePressedAgainstAPaneBreaksIt(GameTestHelper helper) {
        floor(helper);
        barrier(helper, Blocks.GLASS_PANE, 3);
        Zombie zombie = zombie(helper, 4, 1, 4);
        zombie.setBaby(true);
        IronGolem golem = golem(helper, 6, 1, 4);
        zombie.setTarget(golem);
        hold(helper, zombie, 5.25);
        helper.runAtTickTime(2, () -> helper.assertTrue(zombie.isWithinMeleeAttackRange(golem) && !zombie.getSensing().hasLineOfSight(golem),
            "setup: the golem must be in reach and out of sight"));
        helper.succeedWhen(() -> helper.assertTrue(missing(helper, Blocks.GLASS_PANE, 1) + missing(helper, Blocks.GLASS_PANE, 2) > 0, "the pane stands"));
    }

    private static void hold(GameTestHelper helper, Zombie zombie, double x) {
        Vec3 spot = helper.absoluteVec(new Vec3(x, 1.0, 4.5));
        helper.onEachTick(() -> zombie.moveTo(spot.x, spot.y, spot.z));
    }

    /** Pressed against a barrier below a higher target, the zombie already stands in the barrier's own cell. */
    private static void breaksTheBarrierItIsPressedAgainst(GameTestHelper helper, Block block, int height, double x, int brokenRow) {
        floor(helper);
        barrier(helper, block, height);
        for (int z = 0; z < 9; z++) {
            helper.setBlock(8, 1, z, Blocks.BEDROCK);
        }
        Zombie zombie = zombie(helper, 3, 1, 4);
        zombie.setTarget(golem(helper, 8, 2, 4));
        hold(helper, zombie, x);
        helper.succeedWhen(() -> helper.assertTrue(missing(helper, block, brokenRow) > 0, "the barrier stands"));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 400)
    public static void aZombiePressedAgainstAFenceBelowAHigherTargetBreaksIt(GameTestHelper helper) {
        breaksTheBarrierItIsPressedAgainst(helper, Blocks.OAK_FENCE, 1, 5.07, 1);
    }

    /** The lower pane is its step, so the upper one is what falls. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 400)
    public static void aZombiePressedAgainstTwoRowsOfPanesBreaksTheUpperOne(GameTestHelper helper) {
        breaksTheBarrierItIsPressedAgainst(helper, Blocks.GLASS_PANE, 2, 5.12, 2);
    }

    /** Pressed against placed bars the look reaches past them: what is behind, in the same row, stays. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 200)
    public static void aZombiePressedAgainstPlacedBarsDoesNotDigBehindThem(GameTestHelper helper) {
        floor(helper);
        barrier(helper, Blocks.IRON_BARS, 3);
        for (int z = 0; z < 9; z++) {
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(WALL_X + 1, y, z, Blocks.DIRT);
                PlacedBlocks.add(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(WALL_X, y, z)).asLong(),
                    Blocks.IRON_BARS.defaultBlockState(), helper.getLevel().getGameTime());
            }
        }
        Zombie zombie = zombie(helper, 3, 1, 4);
        zombie.setTarget(golem(helper, 8, 1, 4));
        hold(helper, zombie, 5.12);
        helper.runAtTickTime(180, () -> {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.assertBlockPresent(Blocks.DIRT, new BlockPos(WALL_X + 1, y, z));
                }
            }
            forgetWall(helper);
            helper.succeed();
        });
    }

    /** A zombie held a little short of iron bars (it stands in the cell before them, not against them). */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 600)
    public static void aZombieStandingShortOfIronBarsBreaksThem(GameTestHelper helper) {
        floor(helper);
        barrier(helper, Blocks.IRON_BARS, 3);
        Zombie zombie = zombie(helper, 4, 1, 4);
        zombie.setTarget(golem(helper, 8, 1, 4));
        Vec3 spot = helper.absoluteVec(new Vec3(4.3, 1.0, 4.5));
        helper.onEachTick(() -> zombie.moveTo(spot.x, spot.y, spot.z));
        helper.succeedWhen(() -> helper.assertTrue(missing(helper, Blocks.IRON_BARS, 1) + missing(helper, Blocks.IRON_BARS, 2) > 0, "the bars stand"));
    }

    /** A barrier in front of a target one block higher: the staircase rule must not keep it as a step. */
    private static void breaksTheBarrierBelowAHigherTarget(GameTestHelper helper, Block block, int height) {
        floor(helper);
        barrier(helper, block, height);
        for (int z = 0; z < 9; z++) {
            helper.setBlock(8, 1, z, Blocks.BEDROCK);
        }
        Zombie zombie = zombie(helper, 3, 1, 4);
        zombie.setTarget(golem(helper, 8, 2, 4));
        helper.succeedWhen(() -> helper.assertTrue(missing(helper, block, 1) > 0,
            "the bottom of the barrier stands, zombie at " + helper.relativeVec(zombie.position())));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 600)
    public static void aZombieBreaksAFenceBelowAHigherTarget(GameTestHelper helper) {
        breaksTheBarrierBelowAHigherTarget(helper, Blocks.OAK_FENCE, 1);
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 600)
    public static void aZombieBreaksAStoneWallBelowAHigherTarget(GameTestHelper helper) {
        breaksTheBarrierBelowAHigherTarget(helper, Blocks.COBBLESTONE_WALL, 1);
    }

    /** A pane is not higher than a block, so it serves as a step like any block: the upper row falls and the zombie goes over. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 800)
    public static void aZombieGetsOverTwoRowsOfPanesTowardsAHigherTarget(GameTestHelper helper) {
        floor(helper);
        barrier(helper, Blocks.GLASS_PANE, 2);
        for (int z = 0; z < 9; z++) {
            helper.setBlock(8, 1, z, Blocks.BEDROCK);
        }
        Zombie zombie = zombie(helper, 3, 1, 4);
        zombie.setTarget(golem(helper, 8, 2, 4));
        helper.succeedWhen(() -> helper.assertTrue(helper.relativeVec(zombie.position()).x > WALL_X + 1,
            "the zombie is not past the panes: " + helper.relativeVec(zombie.position())));
    }

    /** A protected thin block stops the look: nothing behind it is broken. Control: once forgotten, the bars fall. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = WAIT + 400)
    public static void nothingBehindAPlacedBarrierIsBroken(GameTestHelper helper) {
        floor(helper);
        barrier(helper, Blocks.IRON_BARS, 3);
        for (int z = 0; z < 9; z++) {
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(WALL_X + 1, y, z, Blocks.DIRT);
                PlacedBlocks.add(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(WALL_X, y, z)).asLong(),
                    Blocks.IRON_BARS.defaultBlockState(), helper.getLevel().getGameTime());
            }
        }
        Zombie zombie = zombie(helper, 1, 1, 4);
        zombie.setTarget(golem(helper, 8, 1, 4));
        helper.runAtTickTime(WAIT, () -> {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.assertTrue(!helper.getBlockState(new BlockPos(WALL_X + 1, y, z)).isAir(), "dirt behind placed bars was broken");
                }
            }
            helper.assertTrue(missing(helper, Blocks.IRON_BARS, 1) == 0, "placed bars were broken");
            forgetWall(helper); // the control
        });
        // iron bars take about 140 ticks: more than the usual control time
        helper.runAtTickTime(WAIT + 360, () -> {
            helper.assertTrue(missing(helper, Blocks.IRON_BARS, 1) + missing(helper, Blocks.IRON_BARS, 2) > 0, "control: the bars were never broken");
            helper.succeed();
        });
    }

    /** The farther look is only for when the first one touches nothing: not past a protected block it does touch. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 160)
    public static void theFartherLookDoesNotReachPastAProtectedBlock(GameTestHelper helper) {
        floor(helper);
        barrier(helper, Blocks.IRON_BARS, 3);
        for (int z = 0; z < 9; z++) {
            helper.setBlock(WALL_X + 1, 1, z, Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.EAST)); // a thin sheet on its near side
            PlacedBlocks.add(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(WALL_X, 1, z)).asLong(),
                Blocks.IRON_BARS.defaultBlockState(), helper.getLevel().getGameTime());
            PlacedBlocks.add(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(WALL_X, 2, z)).asLong(),
                Blocks.IRON_BARS.defaultBlockState(), helper.getLevel().getGameTime());
        }
        Zombie zombie = zombie(helper, 4, 1, 4);
        zombie.setTarget(golem(helper, 8, 1, 4));
        Vec3 spot = helper.absoluteVec(new Vec3(4.75, 1.0, 4.5));
        helper.onEachTick(() -> zombie.moveTo(spot.x, spot.y, spot.z));
        helper.runAtTickTime(150, () -> {
            for (int z = 0; z < 9; z++) {
                helper.assertBlockPresent(Blocks.OAK_TRAPDOOR, new BlockPos(WALL_X + 1, 1, z)); // behind the placed bars
            }
            forgetWall(helper);
            helper.succeed();
        });
    }

    /** On a floor lower than a full block the zombie must break the wall, not the floor the wall stands on. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void aZombieOnADirtPathBreaksTheWallNotTheFloorUnderIt(GameTestHelper helper) {
        floor(helper);
        for (int x = 0; x < WALL_X; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT_PATH);
            }
        }
        wall(helper, Blocks.DIRT);
        Zombie zombie = zombie(helper, 1, 1, 4);
        zombie.setTarget(golem(helper, 8, 1, 4));
        helper.succeedWhen(() -> {
            helper.assertTrue(missing(helper, Blocks.STONE, 0) == 0, "the zombie dug the floor under the wall");
            helper.assertTrue(wallBroken(helper), "the wall stands");
        });
    }

    /** The staircase on soul sand: a two-high wall below a higher target costs its upper block, as on stone. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void theStaircaseWorksFromSoulSand(GameTestHelper helper) {
        floor(helper);
        for (int x = 0; x < WALL_X; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.SOUL_SAND);
            }
        }
        for (int z = 0; z < 9; z++) {
            helper.setBlock(WALL_X, 1, z, Blocks.DIRT);
            helper.setBlock(WALL_X, 2, z, Blocks.DIRT);
            helper.setBlock(8, 1, z, Blocks.BEDROCK);
        }
        Zombie zombie = zombie(helper, 3, 1, 4);
        zombie.setTarget(golem(helper, 8, 2, 4));
        helper.succeedWhen(() -> {
            helper.assertTrue(missing(helper, Blocks.DIRT, 1) == 0, "the lower block, the step, was broken");
            helper.assertTrue(missing(helper, Blocks.DIRT, 2) > 0, "nothing broken yet, zombie at " + helper.relativeVec(zombie.position()));
        });
    }

    /** Time spent fighting is not time spent stuck: after the target gets behind a wall the zombie waits the usual time. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void fightingDoesNotCountAsStandingStill(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 4, 1, 4);
        IronGolem golem = golem(helper, 5, 1, 4);
        zombie.setTarget(golem);
        hold(helper, zombie, 4.3); // held: a zombie that had walked round the golem ended up on its side of the new wall
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "setup: the zombie never hit the golem");
            Vec3 far = helper.absoluteVec(new Vec3(7.5, 1.0, 4.5));
            golem.teleportTo(far.x, far.y, far.z);
            wall(helper, Blocks.DIRT);
        });
        helper.runAtTickTime(120, () -> helper.assertFalse(wallBroken(helper), "the wall fell at once: the fight counted as standing still"));
        helper.runAtTickTime(400, () -> {
            helper.assertTrue(wallBroken(helper), "control: the zombie never broke the wall");
            helper.succeed();
        });
    }

    /** A player who switches to creative or spectator is forgotten at once; a survival player is remembered. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void aPlayerWhoCannotBeAttackedIsForgotten(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 1, 1, 1);
        for (boolean spectator : new boolean[] {false, true}) {
            AtomicBoolean gone = new AtomicBoolean();
            Player player = new Player(helper.getLevel(), BlockPos.ZERO, 0.0F, new GameProfile(UUID.randomUUID(), "probe")) {
                @Override public boolean isSpectator() { return spectator && gone.get(); }
                @Override public boolean isCreative() { return false; }
            };
            player.moveTo(helper.absoluteVec(new Vec3(5.5, 1.0, 5.5)));
            AimMemory memory = new AimMemory();
            zombie.setTarget(player);
            helper.assertTrue(memory.aim(zombie, 10, 1000) != null, "setup: the player is no aim point");
            zombie.setTarget(null);
            helper.assertTrue(memory.aim(zombie, 20, 1000) != null, "a survival player was not remembered");
            gone.set(true);
            if (!spectator) {
                player.getAbilities().invulnerable = true; // what creative mode sets
            }
            helper.assertTrue(memory.aim(zombie, 30, 1000) == null, (spectator ? "a spectator" : "a creative player") + " was still remembered");
        }
        helper.succeed();
    }

    /** Hits further apart than the damage lasts still add up. */
    @GameTest(template = ARENA, batch = SLOW_HITS, timeoutTicks = 600)
    public static void slowHitsStillBreakTheBlock(GameTestHelper helper) {
        scene(helper, Blocks.STONE);
        helper.succeedWhen(() -> helper.assertTrue(wallBroken(helper), "stone never broke with hits 60 ticks apart"));
    }

    /** A mob type taken out of the breakers list stops in the middle of a block. */
    @GameTest(template = ARENA, batch = REMOVED, timeoutTicks = 600)
    public static void aMobTakenOffTheListStopsDigging(GameTestHelper helper) {
        Zombie zombie = scene(helper, Blocks.STONE);
        AtomicLong removedAt = new AtomicLong(-1);
        helper.onEachTick(() -> {
            boolean digging = zombie.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof BreakBlockGoal && g.isRunning());
            if (digging && removedAt.get() < 0) {
                removedAt.set(helper.getTick());
                BlockBreaking.publish(BlockBreaking.State.defaults(Set.of()).withStartDay(0));
            }
        });
        helper.runAtTickTime(500, () -> {
            helper.assertTrue(removedAt.get() >= 0, "setup: the zombie never started digging");
            helper.assertFalse(wallBroken(helper), "the zombie went on digging after leaving the list");
            helper.succeed();
        });
    }
}
