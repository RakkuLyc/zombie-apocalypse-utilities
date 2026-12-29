package com.rakku.zombieapocalypseutilities.gametest;

import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.breaking.BlockBreaking;
import com.rakku.zombieapocalypseutilities.building.BlockBuilding;
import com.rakku.zombieapocalypseutilities.building.BridgeGoal;
import com.rakku.zombieapocalypseutilities.building.ClimbGoal;
import com.rakku.zombieapocalypseutilities.building.CoverGoal;
import com.rakku.zombieapocalypseutilities.building.PlacedBlocks;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Module D2 GameTests (6a: climbing). The arena is the 9 x 9 one of the breaking tests (stone floor, bedrock ring). A tower of
 * stone 4 blocks high fills {@code x = 7} and {@code 8}; a villager without AI (the target: it cannot move or fight, and it is as
 * narrow as a player, unlike an iron golem, which pushes the zombie off its pillar) stands on top of it and a zombie stands at
 * {@code x = 6}, next to the tower, below the target: it cannot reach it, so it must build up (3 blocks, then it steps onto the tower).
 *
 * <p>Breaking is switched off in the climbing tests (the zombies would otherwise also chew the tower, which the pit tests below
 * cover). Every "nothing is placed" test has a control: after the waiting time the one setting under test is changed and the zombie
 * must then climb, which shows that it was able to all along and was held back by the rule under test. Tests of a batch share the
 * static settings, so a test that needs other settings has its own batch, and every batch ends by rebuilding the real settings.
 */
@GameTestHolder(ZombieApocalypseUtilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlockBuildingGameTests {
    private static final String ARENA = "arena";
    private static final String ON = "bldOn";
    private static final String GATED = "bldGated";
    private static final String OFF = "bldOff";
    private static final String NO_CLIMB = "bldNoClimb";
    private static final String GRIEF = "bldGrief";
    private static final String VETO = "bldVeto";
    private static final String MAX_MOB = "bldMaxMob";
    private static final String AREA = "bldArea";
    private static final String LIFETIME = "bldLifetime";
    private static final String COBBLE = "bldCobble";
    private static final String PITS = "bldPits";
    private static final String AREA_UNIT = "bldAreaUnit";
    private static final String NO_BRIDGE = "bldNoBridge";
    private static final String NO_COVER = "bldNoCover";
    // the held-back bridge tests have their own batches: a control changes a setting that all tests of a batch share (the game rule, the day,
    // the veto flag), and it would release the climbing test running beside it
    private static final String BR_GATED = "bldBrGated";
    private static final String BR_OFF = "bldBrOff";
    private static final String BR_GRIEF = "bldBrGrief";
    private static final String BR_VETO = "bldBrVeto";
    private static final String BRIDGE_MAX2 = "bldBridgeMax2";
    private static final String BRIDGE_REPLACED = "bldBridgeReplaced";
    private static final String SHARED_BUDGET = "bldSharedBudget";
    /** Ticks a held-back zombie is given to show that it does not climb (a block every 15 ticks or so when it does). */
    private static final int WAIT = 200;
    private static final int CONTROL = 300;
    private static final int PILLAR_X = 6;

    private static final AtomicBoolean VETO_ON = new AtomicBoolean();
    private static boolean vetoRegistered;

    private static BlockBreaking.State breaking() {
        return BlockBreaking.State.defaults(Set.of(EntityType.ZOMBIE)).withStartDay(0).withEnabled(false).withDebugLog(true);
    }

    private static BlockBuilding.State building() {
        return BlockBuilding.State.defaults().withStartDay(0);
    }

    private static void batch(ServerLevel level, BlockBreaking.State b, BlockBuilding.State s) {
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(18000); // day 0, and the zombies do not burn
        level.setWeatherParameters(24000, 0, false, false);
        BlockBreaking.publish(b);
        BlockBuilding.publish(s);
        PlacedBlocks.clearAll();
    }

    private static void restore() {
        PlacedBlocks.clearAll();
        BlockBreaking.rebuild();
        BlockBuilding.rebuild();
    }

    @BeforeBatch(batch = ON) public static void beforeOn(ServerLevel l) { batch(l, breaking(), building()); }
    @BeforeBatch(batch = GATED) public static void beforeGated(ServerLevel l) { batch(l, breaking(), building().withStartDay(1)); }
    @BeforeBatch(batch = OFF) public static void beforeOff(ServerLevel l) { batch(l, breaking(), building().withEnabled(false)); }
    @BeforeBatch(batch = NO_CLIMB) public static void beforeNoClimb(ServerLevel l) { batch(l, breaking(), building().withClimb(false)); }
    @BeforeBatch(batch = MAX_MOB) public static void beforeMaxMob(ServerLevel l) { batch(l, breaking(), building().withMaxPerMob(1)); }
    @BeforeBatch(batch = AREA) public static void beforeArea(ServerLevel l) { batch(l, breaking(), building().withMaxPerArea(2, 8)); }
    @BeforeBatch(batch = AREA_UNIT) public static void beforeAreaUnit(ServerLevel l) { batch(l, breaking(), building().withMaxPerArea(2, 8)); }
    @BeforeBatch(batch = NO_BRIDGE) public static void beforeNoBridge(ServerLevel l) { batch(l, breaking(), building().withBridge(false)); }
    @BeforeBatch(batch = NO_COVER) public static void beforeNoCover(ServerLevel l) { batch(l, breaking(), building().withCover(false)); }
    @BeforeBatch(batch = BRIDGE_MAX2) public static void beforeBridgeMax2(ServerLevel l) { batch(l, breaking(), building().withMaxBridgeLength(2)); }
    @BeforeBatch(batch = BRIDGE_REPLACED) public static void beforeBridgeReplaced(ServerLevel l) { beforeBridgeMax2(l); }
    @BeforeBatch(batch = BR_GATED) public static void beforeBrGated(ServerLevel l) { beforeGated(l); }
    @BeforeBatch(batch = BR_OFF) public static void beforeBrOff(ServerLevel l) { beforeOff(l); }
    @BeforeBatch(batch = BR_GRIEF) public static void beforeBrGrief(ServerLevel l) { beforeGrief(l); }
    @BeforeBatch(batch = BR_VETO) public static void beforeBrVeto(ServerLevel l) { beforeVeto(l); }
    @BeforeBatch(batch = SHARED_BUDGET) public static void beforeSharedBudget(ServerLevel l) { batch(l, breaking(), building().withMaxPerMob(4)); }
    @BeforeBatch(batch = LIFETIME) public static void beforeLifetime(ServerLevel l) { batch(l, breaking(), building().withLifetimeTicks(100)); }
    @BeforeBatch(batch = COBBLE)
    public static void beforeCobble(ServerLevel l) {
        batch(l, breaking(), building().withBlocks(Map.of("minecraft:overworld", Blocks.COBBLESTONE, "*", Blocks.DIRT)));
    }
    @BeforeBatch(batch = PITS) public static void beforePits(ServerLevel l) { batch(l, breaking().withEnabled(true), building()); }

    @BeforeBatch(batch = GRIEF)
    public static void beforeGrief(ServerLevel l) {
        batch(l, breaking(), building());
        l.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, l.getServer());
    }

    @BeforeBatch(batch = VETO)
    public static void beforeVeto(ServerLevel l) {
        batch(l, breaking(), building());
        registerVeto();
        VETO_ON.set(true);
    }

    @AfterBatch(batch = ON) public static void afterOn(ServerLevel l) { restore(); }
    @AfterBatch(batch = GATED) public static void afterGated(ServerLevel l) { restore(); }
    @AfterBatch(batch = OFF) public static void afterOff(ServerLevel l) { restore(); }
    @AfterBatch(batch = NO_CLIMB) public static void afterNoClimb(ServerLevel l) { restore(); }
    @AfterBatch(batch = MAX_MOB) public static void afterMaxMob(ServerLevel l) { restore(); }
    @AfterBatch(batch = AREA) public static void afterArea(ServerLevel l) { restore(); }
    @AfterBatch(batch = AREA_UNIT) public static void afterAreaUnit(ServerLevel l) { restore(); }
    @AfterBatch(batch = NO_BRIDGE) public static void afterNoBridge(ServerLevel l) { restore(); }
    @AfterBatch(batch = NO_COVER) public static void afterNoCover(ServerLevel l) { restore(); }
    @AfterBatch(batch = BRIDGE_MAX2) public static void afterBridgeMax2(ServerLevel l) { restore(); }
    @AfterBatch(batch = BRIDGE_REPLACED) public static void afterBridgeReplaced(ServerLevel l) { restore(); }
    @AfterBatch(batch = SHARED_BUDGET) public static void afterSharedBudget(ServerLevel l) { restore(); }
    @AfterBatch(batch = BR_GATED) public static void afterBrGated(ServerLevel l) { restore(); }
    @AfterBatch(batch = BR_OFF) public static void afterBrOff(ServerLevel l) { restore(); }
    @AfterBatch(batch = BR_GRIEF) public static void afterBrGrief(ServerLevel l) { afterGrief(l); }
    @AfterBatch(batch = BR_VETO) public static void afterBrVeto(ServerLevel l) { afterVeto(l); }
    @AfterBatch(batch = LIFETIME) public static void afterLifetime(ServerLevel l) { restore(); }
    @AfterBatch(batch = COBBLE) public static void afterCobble(ServerLevel l) { restore(); }
    @AfterBatch(batch = PITS) public static void afterPits(ServerLevel l) { restore(); }

    @AfterBatch(batch = GRIEF)
    public static void afterGrief(ServerLevel l) {
        l.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, l.getServer());
        restore();
    }

    @AfterBatch(batch = VETO)
    public static void afterVeto(ServerLevel l) {
        VETO_ON.set(false);
        restore();
    }

    /** The listener of a protection mod: cancels the placement by a zombie while {@link #VETO_ON} is set. Registered once. */
    private static void registerVeto() {
        if (!vetoRegistered) {
            vetoRegistered = true;
            NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent e) -> {
                if (VETO_ON.get() && e.getEntity() instanceof Zombie) {
                    e.setCanceled(true); // what a protection mod does
                }
            });
        }
    }

    // ---- setup helpers ----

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

    private static <T extends Mob> T prepare(T mob) {
        mob.setPersistenceRequired();
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // no burning if the sun is up
        return mob;
    }

    private static Zombie zombie(GameTestHelper helper, int x, int y, int z) {
        return prepare(helper.spawn(EntityType.ZOMBIE, x, y, z));
    }

    private static Villager target(GameTestHelper helper, int x, int y, int z) {
        Villager villager = helper.spawn(EntityType.VILLAGER, x, y, z);
        villager.setNoAi(true);
        villager.setPersistenceRequired();
        return villager;
    }

    /** Floor, the tower of stone at x = 7 and 8, the villager on top of it (at {@code targetZ}) and a zombie beside it with the villager as target. */
    private static Zombie towerScene(GameTestHelper helper, int zombieZ, int targetZ) {
        floor(helper);
        for (int x = 7; x <= 8; x++) {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(x, y, z, Blocks.STONE);
                }
            }
        }
        Zombie zombie = zombie(helper, PILLAR_X, 1, zombieZ);
        zombie.setTarget(target(helper, 7, 5, targetZ));
        return zombie;
    }

    private static Zombie towerScene(GameTestHelper helper) {
        return towerScene(helper, 4, 4);
    }

    /**
     * How many blocks the zombie placed: the blocks that are not air in the free part of the arena (x = 0..6, y = 1..4, any z). A zombie
     * that is held back drifts a cell or two sideways, so the pillar is not always in the same column.
     */
    private static int pillarBlocks(GameTestHelper helper) {
        int count = 0;
        for (int x = 0; x <= PILLAR_X; x++) {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y <= 4; y++) {
                    if (!helper.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static int dirtInPillarColumn(GameTestHelper helper) {
        int count = 0;
        for (int x = 0; x <= PILLAR_X; x++) {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y <= 4; y++) {
                    if (helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.DIRT)) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static boolean climbed(GameTestHelper helper, Zombie zombie) {
        return zombie.getY() >= helper.absolutePos(new BlockPos(0, 5, 0)).getY() - 0.1;
    }

    /** After {@link #WAIT} nothing may be placed; then {@code control} changes the setting and the zombie must climb within {@link #CONTROL}. */
    private static void heldBackThenControl(GameTestHelper helper, Zombie zombie, String why, Runnable control) {
        helper.runAtTickTime(WAIT, () -> {
            helper.assertTrue(pillarBlocks(helper) == 0, why + " (" + pillarBlocks(helper) + " blocks were placed)");
            control.run();
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(pillarBlocks(helper) >= 1, "control: the zombie placed nothing even after the setting was changed, so it was never able to build in this test");
            helper.succeed();
        });
    }

    // ---- climbing ----

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void aZombieBelowATargetPillarsUpToIt(GameTestHelper helper) {
        Zombie zombie = towerScene(helper);
        helper.succeedWhen(() -> {
            helper.assertTrue(climbed(helper, zombie), "the zombie did not climb up to the target: y " + zombie.getY() + ", placed " + ClimbGoal.of(zombie).placedCount()
                + ", pillar blocks " + pillarBlocks(helper) + ", target " + zombie.getTarget() + ", alive " + zombie.isAlive() + ", pos " + zombie.position());
            helper.assertTrue(pillarBlocks(helper) >= 2, "the zombie climbed but placed only " + pillarBlocks(helper) + " blocks");
            helper.assertTrue(dirtInPillarColumn(helper) == pillarBlocks(helper), "a block of the pillar is not dirt");
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void aZombieClimbsWhenTheTargetIsOffToTheSide(GameTestHelper helper) {
        // the target is a block away in z as well: the attack goal drags the zombie sideways during a jump, so the block
        // must go under where the zombie is, not under where it started
        Zombie zombie = towerScene(helper, 4, 5);
        helper.succeedWhen(() -> helper.assertTrue(climbed(helper, zombie), "the zombie did not climb up to a target off to the side: y " + zombie.getY()));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 600)
    public static void aZombieWithARoofOverItsHeadDoesNotBuildAndClimbsOnceTheRoofIsGone(GameTestHelper helper) {
        Zombie zombie = towerScene(helper);
        for (int x = 0; x <= PILLAR_X; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 3, z, Blocks.DIRT); // a roof two cells above the zombie's feet, wherever it drifts
            }
        }
        int roof = pillarBlocks(helper);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertTrue(pillarBlocks(helper) == roof, "the zombie placed a block although it had no room to jump");
            for (int x = 0; x <= PILLAR_X; x++) {
                for (int z = 0; z < 9; z++) {
                    helper.setBlock(x, 3, z, Blocks.AIR); // the control
                }
            }
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(pillarBlocks(helper) >= 1, "control: the zombie did not build once the roof was gone");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = GATED, timeoutTicks = 600)
    public static void zombiesDoNotBuildBeforeBuildStartDay(GameTestHelper helper) {
        Zombie zombie = towerScene(helper);
        heldBackThenControl(helper, zombie, "the zombie built on day 0 although buildStartDay is 1",
            () -> helper.getLevel().setDayTime(24000 + 18000));
    }

    @GameTest(template = ARENA, batch = OFF, timeoutTicks = 600)
    public static void aDisabledModuleBuildsNothing(GameTestHelper helper) {
        Zombie zombie = towerScene(helper);
        heldBackThenControl(helper, zombie, "the zombie built although the module is off",
            () -> BlockBuilding.publish(BlockBuilding.state().withEnabled(true)));
    }

    @GameTest(template = ARENA, batch = NO_CLIMB, timeoutTicks = 600)
    public static void climbOffMeansNoPillars(GameTestHelper helper) {
        Zombie zombie = towerScene(helper);
        heldBackThenControl(helper, zombie, "the zombie built although climb is off",
            () -> BlockBuilding.publish(BlockBuilding.state().withClimb(true)));
    }

    @GameTest(template = ARENA, batch = GRIEF, timeoutTicks = 600)
    public static void mobGriefingOffStopsTheBuilding(GameTestHelper helper) {
        Zombie zombie = towerScene(helper);
        heldBackThenControl(helper, zombie, "the zombie built although mobGriefing is off",
            () -> helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, helper.getLevel().getServer()));
    }

    @GameTest(template = ARENA, batch = VETO, timeoutTicks = 600)
    public static void anEventHandlerCanVetoThePlacement(GameTestHelper helper) {
        Zombie zombie = towerScene(helper);
        heldBackThenControl(helper, zombie, "the zombie built although a handler vetoed EntityPlaceEvent", () -> VETO_ON.set(false));
    }

    @GameTest(template = ARENA, batch = MAX_MOB, timeoutTicks = 600)
    public static void aMobStopsAfterItsBlockLimit(GameTestHelper helper) {
        Zombie zombie = towerScene(helper);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertTrue(pillarBlocks(helper) == 1, "expected exactly 1 placed block with maxBlocksPerMob 1, found " + pillarBlocks(helper));
            helper.assertTrue(!climbed(helper, zombie), "the zombie climbed past its limit");
            BlockBuilding.publish(BlockBuilding.state().withMaxPerMob(24)); // the control
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(pillarBlocks(helper) >= 2, "control: the zombie did not continue once the limit was raised");
            helper.succeed();
        });
    }

    /**
     * No control after the wait here: a zombie that was refused wanders off its pillar, so "it continues once the limit is raised" is
     * not reliable. That the limit is the only thing that held it is shown by the other tests of the module (the same scene builds
     * 3 blocks with the default limit) and by the direct test below, where the very same placement succeeds once a block is gone.
     */
    @GameTest(template = ARENA, batch = AREA, timeoutTicks = 400)
    public static void noBlockIsPlacedWhenTheAreaIsFull(GameTestHelper helper) {
        towerScene(helper);
        helper.runAtTickTime(WAIT, () -> helper.assertTrue(pillarBlocks(helper) == 2, "expected exactly 2 placed blocks with maxBlocksPerArea 2, found " + pillarBlocks(helper)));
        helper.runAtTickTime(WAIT + 100, () -> {
            helper.assertTrue(pillarBlocks(helper) == 2, "the zombie placed a block beyond the area limit: " + pillarBlocks(helper));
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = AREA_UNIT, timeoutTicks = 100)
    public static void aBrokenPlacedBlockNoLongerCountsForTheAreaLimit(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 2, 1, 2);
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(5, 1, 5));
        BlockPos b = helper.absolutePos(new BlockPos(6, 1, 5));
        helper.assertTrue(BlockBuilding.place(zombie, level, a) == null, "first placement refused");
        helper.assertTrue(BlockBuilding.place(zombie, level, b) == null, "second placement refused");
        helper.assertTrue(BlockBuilding.place(zombie, level, helper.absolutePos(new BlockPos(7, 1, 5))) != null, "the third was placed although the area holds 2");
        level.removeBlock(a, false); // a player broke one
        helper.assertTrue(BlockBuilding.place(zombie, level, helper.absolutePos(new BlockPos(7, 1, 5))) == null, "the broken block still counted");
        helper.assertTrue(PlacedBlocks.pack(a.getX(), a.getY(), a.getZ()) == a.asLong() && PlacedBlocks.x(b.asLong()) == b.getX()
            && PlacedBlocks.y(b.asLong()) == b.getY() && PlacedBlocks.z(b.asLong()) == b.getZ(), "PlacedBlocks.pack/unpack disagree with BlockPos");
        helper.succeed();
    }

    // ---- bridging (6b) ----

    /** The floor of a deep scene is {@code DEEP} blocks above the natural ground: the drop is beyond what any difficulty lets a zombie jump (16). */
    private static final int DEEP = 20;
    private static final int GAP_FIRST = 4;
    private static final int GAP_LAST = 6;

    /**
     * Platforms at x = 0..3 and 7..8 (stone, floor level {@code h}), a gap of three cells at x = 4..6 filled with {@code fill} (null = nothing),
     * a ring of bedrock around so that the gap is the only way across, a zombie on the near platform and a villager without AI on the far one.
     */
    private static Zombie bridgeScene(GameTestHelper helper, int h, @Nullable Block fill, int targetZ) {
        for (int x = -1; x <= 9; x++) {
            for (int z = -1; z <= 9; z++) {
                boolean rim = x == -1 || x == 9 || z == -1 || z == 9;
                boolean gap = x >= GAP_FIRST && x <= GAP_LAST && !rim;
                if (rim) {
                    for (int y = h; y <= h + 4; y++) {
                        helper.setBlock(x, y, z, Blocks.BEDROCK);
                    }
                } else if (gap) {
                    helper.setBlock(x, h, z, fill == null ? Blocks.AIR : fill);
                } else {
                    helper.setBlock(x, h, z, Blocks.STONE);
                }
            }
        }
        Zombie zombie = zombie(helper, 1, h + 1, 4);
        zombie.setTarget(target(helper, 8, h + 1, targetZ));
        return zombie;
    }

    private static int gapDirt(GameTestHelper helper, int h) {
        int count = 0;
        for (int x = GAP_FIRST; x <= GAP_LAST; x++) {
            for (int z = 0; z < 9; z++) {
                if (helper.getBlockState(new BlockPos(x, h, z)).is(Blocks.DIRT)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean crossed(GameTestHelper helper, Zombie zombie) {
        return zombie.getX() >= helper.absolutePos(new BlockPos(GAP_LAST + 1, 0, 0)).getX();
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 800)
    public static void aZombieBridgesAChasmToItsTarget(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        helper.succeedWhen(() -> {
            helper.assertTrue(crossed(helper, zombie), "the zombie did not cross the chasm: " + zombie.position() + ", blocks placed in the gap " + gapDirt(helper, DEEP));
            helper.assertTrue(gapDirt(helper, DEEP) == 3, "expected a bridge of exactly 3 blocks, found " + gapDirt(helper, DEEP));
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 800)
    public static void aZombieBridgesAChasmToATargetOffToTheSide(GameTestHelper helper) {
        // the target is two cells to the side: the attack goal pulls the zombie diagonally, and it must still stay on the one-block bridge
        Zombie zombie = bridgeScene(helper, DEEP, null, 6);
        helper.succeedWhen(() -> helper.assertTrue(crossed(helper, zombie), "the zombie did not cross the chasm to a target off to the side: " + zombie.position()));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 800)
    public static void aZombieBridgesOverOneBlockOfLava(GameTestHelper helper) {
        // lava one block deep on natural ground: no depth at all, but the pathfinding never steps into lava
        Zombie zombie = bridgeScene(helper, 0, Blocks.LAVA, 4);
        helper.succeedWhen(() -> {
            helper.assertTrue(crossed(helper, zombie), "the zombie did not cross the lava: " + zombie.position() + ", blocks placed in the gap " + gapDirt(helper, 0));
            helper.assertTrue(gapDirt(helper, 0) == 3, "expected a bridge of exactly 3 blocks over the lava, found " + gapDirt(helper, 0));
            helper.assertTrue(!zombie.isOnFire(), "the zombie caught fire");
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 800)
    public static void aZombieSwimsAcrossWaterAndBuildsNothing(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, 0, Blocks.WATER, 4);
        helper.succeedWhen(() -> {
            helper.assertTrue(crossed(helper, zombie), "the zombie did not get across the water: " + zombie.position());
            helper.assertTrue(gapDirt(helper, 0) == 0, "a block was placed over water");
        });
    }

    /**
     * Measured with the bridge off (Normal): with the target 5 blocks away across a gap of 3, a floor 3 below is dived into and a floor 6, 9 or 12 below leaves the zombie
     * standing at the edge, although the pathfinding accepts those falls (the path ends at the node closest to the target, and the bottom of a deep hole is farther than the edge).
     */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 800)
    public static void aZombieStuckAtTheEdgeOfAHoleItWillNotDiveIntoBridgesIt(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        for (int x = GAP_FIRST; x <= GAP_LAST; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, DEEP + 1 - 9, z, Blocks.STONE); // a floor 9 below the feet: within what the pathfinding accepts on Normal
            }
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(crossed(helper, zombie), "the zombie did not cross: " + zombie.position() + ", blocks placed in the gap " + gapDirt(helper, DEEP));
            helper.assertTrue(gapDirt(helper, DEEP) == 3, "expected a bridge of exactly 3 blocks, found " + gapDirt(helper, DEEP));
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void aZombieDoesNotBridgeAHoleItWouldJumpInto(GameTestHelper helper) {
        // a hole three blocks deep: the pathfinding accepts the fall, so vanilla decides (the climb does not matter here: it places lower than the floor level)
        Zombie zombie = bridgeScene(helper, 0, null, 4);
        for (int x = GAP_FIRST; x <= GAP_LAST; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, -1, z, Blocks.AIR);
                helper.setBlock(x, -2, z, Blocks.AIR);
            }
        }
        // the zombie must really have gone down into the hole, or an idle zombie would pass
        AtomicBoolean jumpedIn = new AtomicBoolean();
        double floorTop = helper.absolutePos(new BlockPos(0, 1, 0)).getY();
        helper.onEachTick(() -> jumpedIn.set(jumpedIn.get() || zombie.getY() < floorTop - 1.5));
        helper.runAtTickTime(300, () -> {
            helper.assertTrue(jumpedIn.get(), "control: the zombie never went into the hole, it is at " + zombie.position());
            helper.assertTrue(gapDirt(helper, 0) == 0, "a bridge was built over a hole that the zombie can jump into");
            helper.succeed();
        });
    }

    /**
     * The decision asked directly, because a zombie that dives or wades never stands still at the edge long enough to ask it by itself.
     * The zombie stands at x = 3 and looks east; the column ahead is x = 4.
     */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void theBridgeDecisionLooksAtTheColumnAhead(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        BlockPos feet = helper.absolutePos(new BlockPos(3, DEEP + 1, 4));
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(4, DEEP, 4));
        Vec3 east = Vec3.atCenterOf(helper.absolutePos(new BlockPos(8, DEEP + 1, 4)));
        zombie.setPos(Vec3.atBottomCenterOf(feet));
        helper.assertTrue(floor.equals(BridgeGoal.decide(level, feet, 1, 0)), "air all the way down: expected the bridge on " + floor);
        helper.assertTrue(floor.equals(BridgeGoal.of(zombie).floorToBridge(level, east)), "the goal's own decision differs for air all the way down");
        // a floor within a safe fall: vanilla jumps, no bridge
        for (int k = 1; k <= 3; k++) {
            helper.setBlock(4, DEEP + 1 - k, 4, Blocks.STONE);
            helper.assertTrue(BridgeGoal.decide(level, feet, 1, 0) == null, "a floor " + k + " cells below: a bridge was chosen over a drop that vanilla jumps");
            helper.assertTrue(BridgeGoal.of(zombie).floorToBridge(level, east) == null, "the goal's own decision bridged a drop of " + k);
            helper.setBlock(4, DEEP + 1 - k, 4, Blocks.AIR);
        }
        // a floor farther down: the zombie standing at the edge is the evidence that it did not go down
        for (int k : new int[] {4, 9, 12, 16}) {
            helper.setBlock(4, DEEP + 1 - k, 4, Blocks.STONE);
            helper.assertTrue(floor.equals(BridgeGoal.decide(level, feet, 1, 0)), "a floor " + k + " cells below: expected a bridge for a zombie that stands at the edge");
            helper.assertTrue(floor.equals(BridgeGoal.of(zombie).floorToBridge(level, east)), "the goal's own decision did not bridge a drop of " + k);
            helper.setBlock(4, DEEP + 1 - k, 4, Blocks.AIR);
        }
        // water anywhere in the column: a pool to land in
        helper.setBlock(4, DEEP - 6, 4, Blocks.WATER);
        helper.assertTrue(BridgeGoal.decide(level, feet, 1, 0) == null, "water in the column: a bridge was chosen");
        helper.setBlock(4, DEEP - 6, 4, Blocks.AIR);
        // lava right under the floor cell, over a solid floor below it
        helper.setBlock(4, DEEP, 4, Blocks.LAVA);
        helper.setBlock(4, DEEP - 1, 4, Blocks.STONE);
        helper.assertTrue(floor.equals(BridgeGoal.decide(level, feet, 1, 0)), "one block of lava over stone: expected a bridge");
        helper.setBlock(4, DEEP, 4, Blocks.AIR);
        helper.setBlock(4, DEEP - 1, 4, Blocks.AIR);
        // a wall ahead is for the breaking goal, and lava at feet level is not walked into
        helper.setBlock(4, DEEP + 1, 4, Blocks.STONE);
        helper.assertTrue(BridgeGoal.decide(level, feet, 1, 0) == null, "a block in the way at the feet: a bridge was chosen");
        helper.setBlock(4, DEEP + 1, 4, Blocks.LAVA);
        helper.assertTrue(BridgeGoal.decide(level, feet, 1, 0) == null, "lava at the feet level ahead: a bridge was chosen");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void aBreakerGetsOneBridgeAndOneCoverGoal(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 2, 1, 2);
        helper.assertTrue(BridgeGoal.of(zombie) != null && ClimbGoal.of(zombie) != null && CoverGoal.of(zombie) != null, "a zombie lacks one of the goals");
        long goals = zombie.goalSelector.getAvailableGoals().stream().filter(g -> g.getGoal() instanceof BridgeGoal || g.getGoal() instanceof CoverGoal).count();
        helper.assertTrue(goals == 2, "the zombie has " + goals + " bridge and cover goals, expected one of each");
        helper.assertTrue(BridgeGoal.of(helper.spawn(EntityType.SPIDER, 4, 1, 4)) == null, "a spider is not a breaker but got the bridge goal");
        helper.assertTrue(CoverGoal.of(helper.spawn(EntityType.SPIDER, 5, 1, 5)) == null, "a spider is not a breaker but got the cover goal");
        helper.succeed();
    }

    /** A limit of 4 blocks: the bridge over the chasm uses 3, so the climb that follows may place only 1. */
    @GameTest(template = ARENA, batch = SHARED_BUDGET, timeoutTicks = 1100)
    public static void bridgeAndClimbShareOneBlockLimit(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        Villager villager = (Villager) zombie.getTarget();
        AtomicLong arrived = new AtomicLong(-1);
        helper.onEachTick(() -> {
            if (arrived.get() < 0 && crossed(helper, zombie)) {
                arrived.set(helper.getTick());
                // the target goes up on a pillar, so the zombie now has to climb
                for (int y = DEEP + 1; y <= DEEP + 3; y++) {
                    helper.setBlock(8, y, 4, Blocks.BEDROCK);
                }
                Vec3 top = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8, DEEP + 4, 4)));
                villager.moveTo(top.x, top.y, top.z);
            }
            if (arrived.get() >= 0 && helper.getTick() == arrived.get() + WAIT) {
                int up = farSideDirt(helper);
                helper.assertTrue(up == 1, "after a bridge of 3 with a limit of 4, expected 1 climbing block, found " + up);
                BlockBuilding.publish(BlockBuilding.state().withMaxPerMob(24)); // the control
            }
            if (arrived.get() >= 0 && helper.getTick() == arrived.get() + WAIT + CONTROL) {
                helper.assertTrue(farSideDirt(helper) >= 2, "control: the zombie did not climb further once the limit was raised");
                helper.succeed();
            }
        });
    }

    /** Dirt above the floor past the chasm: what the zombie placed to climb. */
    private static int farSideDirt(GameTestHelper helper) {
        int count = 0;
        for (int x = GAP_LAST + 1; x < 9; x++) {
            for (int y = DEEP + 1; y <= DEEP + 4; y++) {
                for (int z = 0; z < 9; z++) {
                    if (helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.DIRT)) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    /** After {@link #WAIT} no bridge block may exist; then {@code control} changes the setting and the zombie must cross within {@link #CONTROL}. */
    private static void bridgeHeldBackThenControl(GameTestHelper helper, Zombie zombie, String why, Runnable control) {
        helper.runAtTickTime(WAIT, () -> {
            helper.assertTrue(gapDirt(helper, DEEP) == 0, why + " (" + gapDirt(helper, DEEP) + " blocks were placed)");
            control.run();
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(gapDirt(helper, DEEP) >= 1, "control: the zombie placed nothing even after the setting was changed, so it was never able to bridge in this test");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = BR_GATED, timeoutTicks = 600)
    public static void zombiesDoNotBridgeBeforeBuildStartDay(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        bridgeHeldBackThenControl(helper, zombie, "the zombie bridged on day 0 although buildStartDay is 1", () -> helper.getLevel().setDayTime(24000 + 18000));
    }

    @GameTest(template = ARENA, batch = BR_OFF, timeoutTicks = 600)
    public static void aDisabledModuleBridgesNothing(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        bridgeHeldBackThenControl(helper, zombie, "the zombie bridged although the module is off", () -> BlockBuilding.publish(BlockBuilding.state().withEnabled(true)));
    }

    @GameTest(template = ARENA, batch = NO_BRIDGE, timeoutTicks = 600)
    public static void bridgeOffMeansNoBridges(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        bridgeHeldBackThenControl(helper, zombie, "the zombie bridged although bridge is off", () -> BlockBuilding.publish(BlockBuilding.state().withBridge(true)));
    }

    @GameTest(template = ARENA, batch = BR_GRIEF, timeoutTicks = 600)
    public static void mobGriefingOffStopsTheBridge(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        bridgeHeldBackThenControl(helper, zombie, "the zombie bridged although mobGriefing is off",
            () -> helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, helper.getLevel().getServer()));
    }

    @GameTest(template = ARENA, batch = BR_VETO, timeoutTicks = 600)
    public static void anEventHandlerCanVetoTheBridge(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        bridgeHeldBackThenControl(helper, zombie, "the zombie bridged although a handler vetoed EntityPlaceEvent", () -> VETO_ON.set(false));
    }

    @GameTest(template = ARENA, batch = BRIDGE_MAX2, timeoutTicks = 700)
    public static void aBridgeStopsAtItsMaximumLength(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertTrue(gapDirt(helper, DEEP) == 2, "expected exactly 2 blocks with maxBridgeLength 2, found " + gapDirt(helper, DEEP));
            helper.assertTrue(!crossed(helper, zombie), "the zombie crossed a gap of 3 with a bridge limited to 2");
            BlockBuilding.publish(BlockBuilding.state().withMaxBridgeLength(10)); // the control
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(gapDirt(helper, DEEP) == 3, "control: the bridge was not finished once the limit was raised: " + gapDirt(helper, DEEP));
            helper.succeed();
        });
    }

    // ---- 6c: cover danger ----

    /**
     * A one-block-wide corridor at the height of the deep scenes, along x = 0..8 at z = 4, walled in by bedrock (open on top), a stone floor,
     * a zombie at x = 1 and a villager without AI at x = 8. {@code danger} goes at x = {@code dangerX}, at the feet level or in the floor.
     */
    private static Zombie coverScene(GameTestHelper helper, Block danger, boolean atFeet, int dangerX, boolean ai) {
        int h = DEEP;
        for (int x = -1; x <= 9; x++) {
            for (int z = 3; z <= 5; z++) {
                boolean wall = z != 4 || x == -1 || x == 9;
                for (int y = h; y <= h + 4; y++) {
                    helper.setBlock(x, y, z, wall ? Blocks.BEDROCK : (y == h ? Blocks.STONE : Blocks.AIR));
                }
            }
        }
        helper.setBlock(dangerX, atFeet ? h + 1 : h, 4, danger);
        Zombie zombie = zombie(helper, 1, h + 1, 4);
        zombie.setTarget(target(helper, 8, h + 1, 4));
        if (!ai) {
            followPathWithoutAi(helper, zombie, 8, h + 1, 4);
        }
        return zombie;
    }

    /** Switches the AI off and gives the zombie the path to (x, y, z): nothing moves, so the path can be read at leisure. A mob that has just spawned is not yet on the ground, and no path is computed for it. */
    private static void followPathWithoutAi(GameTestHelper helper, Zombie zombie, int x, int y, int z) {
        zombie.setNoAi(true);
        zombie.setOnGround(true);
        zombie.getNavigation().moveTo(zombie.getNavigation().createPath(helper.absolutePos(new BlockPos(x, y, z)), 0), 1.0);
    }

    private static boolean crossedCorridor(GameTestHelper helper, Zombie zombie, int x) {
        return zombie.getX() >= helper.absolutePos(new BlockPos(x, 0, 0)).getX();
    }

    /** Runs {@code body} with the minimum health of {@code zombie} recorded on every tick. */
    private static float[] watchHealth(GameTestHelper helper, Zombie zombie) {
        float[] min = {zombie.getMaxHealth()};
        helper.onEachTick(() -> min[0] = Math.min(min[0], zombie.getHealth()));
        return min;
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 400)
    public static void aZombieCoversFireOnItsPath(GameTestHelper helper) {
        Zombie zombie = coverScene(helper, Blocks.FIRE, true, 4, true);
        float[] min = watchHealth(helper, zombie);
        helper.succeedWhen(() -> {
            helper.assertTrue(crossedCorridor(helper, zombie, 6), "the zombie did not get past the fire: " + zombie.position());
            helper.assertTrue(helper.getBlockState(new BlockPos(4, DEEP + 1, 4)).is(Blocks.DIRT), "the fire was not covered with dirt: " + helper.getBlockState(new BlockPos(4, DEEP + 1, 4)));
            helper.assertTrue(min[0] >= 20.0f, "the zombie was burnt anyway: lowest health " + min[0]);
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 400)
    public static void aZombieCoversAMagmaFloorOnItsPath(GameTestHelper helper) {
        Zombie zombie = coverScene(helper, Blocks.MAGMA_BLOCK, false, 4, true);
        float[] min = watchHealth(helper, zombie);
        helper.succeedWhen(() -> {
            helper.assertTrue(crossedCorridor(helper, zombie, 6), "the zombie did not get past the magma: " + zombie.position());
            helper.assertTrue(helper.getBlockState(new BlockPos(4, DEEP + 1, 4)).is(Blocks.DIRT), "the magma was not covered with dirt: " + helper.getBlockState(new BlockPos(4, DEEP + 1, 4)));
            helper.assertTrue(helper.getBlockState(new BlockPos(4, DEEP, 4)).is(Blocks.MAGMA_BLOCK), "the magma itself was changed");
            helper.assertTrue(min[0] >= 20.0f, "the zombie touched the magma anyway: lowest health " + min[0]);
        });
    }

    /** A strip of fire three cells long: after the first block the zombie stands one level higher and the next nodes hang above the fire. Must not burn it. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 400)
    public static void aZombieCoversAStripOfFireCellByCell(GameTestHelper helper) {
        Zombie zombie = coverScene(helper, Blocks.FIRE, true, 3, true);
        helper.setBlock(4, DEEP + 1, 4, Blocks.FIRE);
        helper.setBlock(5, DEEP + 1, 4, Blocks.FIRE);
        float[] min = watchHealth(helper, zombie);
        helper.succeedWhen(() -> {
            helper.assertTrue(crossedCorridor(helper, zombie, 7), "the zombie did not get past the fire: " + zombie.position());
            for (int x = 3; x <= 5; x++) {
                helper.assertTrue(helper.getBlockState(new BlockPos(x, DEEP + 1, 4)).is(Blocks.DIRT) || helper.getBlockState(new BlockPos(x, DEEP, 4)).is(Blocks.DIRT),
                    "the fire at x = " + x + " was not covered: " + helper.getBlockState(new BlockPos(x, DEEP + 1, 4)));
            }
            helper.assertTrue(min[0] >= 20.0f, "the zombie was burnt in the strip: lowest health " + min[0]);
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 400)
    public static void aZombieCoversAStripOfMagma(GameTestHelper helper) {
        Zombie zombie = coverScene(helper, Blocks.MAGMA_BLOCK, false, 3, true);
        helper.setBlock(4, DEEP, 4, Blocks.MAGMA_BLOCK);
        helper.setBlock(5, DEEP, 4, Blocks.MAGMA_BLOCK);
        float[] min = watchHealth(helper, zombie);
        helper.succeedWhen(() -> {
            helper.assertTrue(crossedCorridor(helper, zombie, 7), "the zombie did not get past the magma: " + zombie.position());
            helper.assertTrue(min[0] >= 20.0f, "the zombie touched the magma: lowest health " + min[0]);
        });
    }

    /** The control of the two tests above, in a batch with {@code cover} off: the same fire hurts and nothing is placed. */
    @GameTest(template = ARENA, batch = NO_COVER, timeoutTicks = 400)
    public static void coverOffMeansTheFireIsWalkedThrough(GameTestHelper helper) {
        Zombie zombie = coverScene(helper, Blocks.FIRE, true, 4, true);
        float[] min = watchHealth(helper, zombie);
        helper.succeedWhen(() -> {
            helper.assertTrue(crossedCorridor(helper, zombie, 6), "the zombie did not walk through the fire: " + zombie.position());
            helper.assertTrue(PlacedBlocks.isEmpty() || !helper.getBlockState(new BlockPos(4, DEEP + 1, 4)).is(Blocks.DIRT), "something was placed although cover is off");
            helper.assertTrue(min[0] < 20.0f, "control: the fire did not hurt the zombie, so the scene proves nothing");
        });
    }

    /** The decision on a path computed by the real navigation (the zombie has no AI, so nothing moves): the next three nodes, the rules of a cell. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void theCoverDecisionLooksAtTheNextNodes(GameTestHelper helper) {
        int h = DEEP;
        Zombie zombie = coverScene(helper, Blocks.FIRE, true, 3, false);
        ServerLevel level = helper.getLevel();
        BlockPos own = zombie.blockPosition();
        BlockPos fire = helper.absolutePos(new BlockPos(3, h + 1, 4));
        helper.assertTrue(zombie.getNavigation().getPath() != null, "no path was computed");
        helper.assertTrue(fire.equals(CoverGoal.coverCell(level, zombie.getNavigation().getPath(), own)), "a fire two cells ahead was not chosen: " + CoverGoal.coverCell(level, zombie.getNavigation().getPath(), own));
        // too far: the fire is the fifth node
        helper.setBlock(3, h + 1, 4, Blocks.AIR);
        helper.setBlock(6, h + 1, 4, Blocks.FIRE);
        helper.assertTrue(CoverGoal.coverCell(level, zombie.getNavigation().getPath(), own) == null, "a fire farther than three nodes was chosen");
        helper.setBlock(6, h + 1, 4, Blocks.AIR);
        // a fire in the cell the mob stands in is not covered (the block would go on the mob)
        helper.setBlock(1, h + 1, 4, Blocks.FIRE);
        helper.assertTrue(CoverGoal.coverCell(level, zombie.getNavigation().getPath(), own) == null, "the cell the mob stands in was chosen");
        helper.setBlock(1, h + 1, 4, Blocks.AIR);
        // magma in the floor: the cell above it; but not when something solid is in that cell, nor when the cell above is roofed
        helper.setBlock(3, h, 4, Blocks.MAGMA_BLOCK);
        helper.assertTrue(fire.equals(CoverGoal.coverCell(level, zombie.getNavigation().getPath(), own)), "a magma floor was not chosen");
        helper.setBlock(3, h + 3, 4, Blocks.STONE);
        helper.assertTrue(CoverGoal.coverCell(level, zombie.getNavigation().getPath(), own) == null, "a magma floor with a roof two cells above was chosen (the mob could not stand on the block)");
        helper.setBlock(3, h + 3, 4, Blocks.AIR);
        // a campfire is not in the tag, and not replaceable: left alone
        helper.setBlock(3, h, 4, Blocks.STONE);
        helper.setBlock(3, h + 1, 4, Blocks.CAMPFIRE);
        helper.assertTrue(CoverGoal.coverCell(level, zombie.getNavigation().getPath(), own) == null, "a campfire was chosen");
        // a danger that is not replaceable and not a floor (magma standing in the cell itself): nothing can be placed there
        helper.setBlock(3, h + 1, 4, Blocks.MAGMA_BLOCK);
        helper.assertTrue(CoverGoal.coverCell(level, zombie.getNavigation().getPath(), own) == null, "a magma block in the cell itself was chosen");
        // a magma floor with something solid already in the cell: nothing can be placed there
        helper.setBlock(3, h, 4, Blocks.MAGMA_BLOCK);
        helper.setBlock(3, h + 1, 4, Blocks.STONE);
        helper.assertTrue(CoverGoal.target(level, fire) == null, "a magma floor with a stone block in the cell was chosen");
        helper.setBlock(3, h + 1, 4, Blocks.AIR);
        helper.setBlock(3, h, 4, Blocks.STONE);
        // a node that hangs one level above a fire (what the pathfinding gives after the mob has hopped onto a block): the fire itself is covered
        helper.setBlock(3, h + 1, 4, Blocks.FIRE);
        helper.assertTrue(fire.equals(CoverGoal.target(level, fire.above())), "a node above a fire in the floor cell did not give the fire's cell");
        helper.setBlock(3, h + 3, 4, Blocks.STONE);
        helper.assertTrue(CoverGoal.target(level, fire.above()) == null, "a fire under a node with a roof was chosen");
        helper.setBlock(3, h + 3, 4, Blocks.AIR);
        // ordinary floor and a block that is not a danger
        helper.setBlock(3, h + 1, 4, Blocks.AIR);
        helper.setBlock(3, h, 4, Blocks.SOUL_SAND);
        helper.assertTrue(CoverGoal.coverCell(level, zombie.getNavigation().getPath(), own) == null, "soul sand was chosen");
        helper.succeed();
    }

    /** What stops the goal before it places: each switch, the day, the budget, no target; then the control. Synchronous, so changing the shared settings is safe. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void theCoverGoalChecksItsSwitches(GameTestHelper helper) {
        Zombie zombie = coverScene(helper, Blocks.FIRE, true, 3, false);
        CoverGoal goal = CoverGoal.of(zombie);
        BlockBuilding.State normal = BlockBuilding.state();
        try {
            helper.assertTrue(goal.canUse(), "control: a fire ahead and a target, and the goal does not want to act");
            BlockBuilding.publish(normal.withEnabled(false));
            helper.assertTrue(!goal.canUse(), "the goal acts although the module is off");
            BlockBuilding.publish(normal.withCover(false));
            helper.assertTrue(!goal.canUse(), "the goal acts although cover is off");
            BlockBuilding.publish(normal.withStartDay(1));
            helper.assertTrue(!goal.canUse(), "the goal acts before buildStartDay");
            BlockBuilding.publish(normal.withMaxPerMob(0));
            helper.assertTrue(!goal.canUse(), "the goal acts although the mob has used its blocks");
            BlockBuilding.publish(normal);
            zombie.setTarget(null);
            helper.assertTrue(!goal.canUse(), "the goal acts although the mob has no target");
        } finally {
            BlockBuilding.publish(normal);
        }
        helper.succeed();
    }

    /** Placing goes through the same rules as every tactic: mobGriefing and the veto of a protection mod. A first zombie is refused, a second one (the control) places. */
    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void theCoverGoalPlacesThroughTheCommonRules(GameTestHelper helper) {
        registerVeto();
        Zombie refused = coverScene(helper, Blocks.FIRE, true, 3, false);
        CoverGoal goal = CoverGoal.of(refused);
        BlockPos cell = helper.absolutePos(new BlockPos(3, DEEP + 1, 4));
        ServerLevel level = helper.getLevel();
        try {
            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
            helper.assertTrue(goal.canUse(), "control: the goal does not want to act");
            goal.start();
            helper.assertTrue(level.getBlockState(cell).is(Blocks.FIRE), "a block was placed although mobGriefing is off");
        } finally {
            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, level.getServer());
        }
        Zombie vetoed = zombie(helper, 1, DEEP + 1, 4);
        vetoed.setTarget(target(helper, 8, DEEP + 1, 4));
        followPathWithoutAi(helper, vetoed, 8, DEEP + 1, 4);
        try {
            VETO_ON.set(true);
            helper.assertTrue(CoverGoal.of(vetoed).canUse(), "control: the second zombie does not want to act");
            CoverGoal.of(vetoed).start();
            helper.assertTrue(level.getBlockState(cell).is(Blocks.FIRE), "a block was placed although a handler vetoed it");
        } finally {
            VETO_ON.set(false);
        }
        Zombie placer = zombie(helper, 1, DEEP + 1, 4);
        placer.setTarget(target(helper, 8, DEEP + 1, 4));
        followPathWithoutAi(helper, placer, 8, DEEP + 1, 4);
        helper.assertTrue(CoverGoal.of(placer).canUse(), "control: the third zombie does not want to act");
        CoverGoal.of(placer).start();
        helper.assertTrue(level.getBlockState(cell).is(Blocks.DIRT), "control: nothing was placed once the refusals were lifted");
        helper.setBlock(2, DEEP + 1, 4, Blocks.FIRE); // a second danger on the path, right away: the interval holds the goal back
        helper.assertTrue(!CoverGoal.of(placer).canUse(), "the goal acts twice in a row (the interval is not respected)");
        helper.assertTrue(CoverGoal.coverCell(level, placer.getNavigation().getPath(), placer.blockPosition()) != null, "control: the second fire is not seen as a danger, so the interval test proves nothing");
        helper.succeed();
    }

    // ---- placement rules and the lifetime ----

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void aCellWithAMobInItIsNotFilled(GameTestHelper helper) {
        floor(helper);
        Zombie placer = zombie(helper, 2, 1, 2);
        Zombie standing = zombie(helper, 5, 1, 5);
        BlockPos cell = helper.absolutePos(new BlockPos(5, 1, 5));
        helper.assertTrue(BlockBuilding.place(placer, helper.getLevel(), cell) != null, "a block was placed on top of a mob");
        standing.discard();
        helper.assertTrue(BlockBuilding.place(placer, helper.getLevel(), cell) == null, "control: the free cell was refused");
        helper.assertTrue(helper.getLevel().getBlockState(cell).is(Blocks.DIRT), "control: no dirt in the free cell");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = COBBLE, timeoutTicks = 100)
    public static void theBlockPlacedIsTheOneOfTheConfig(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 2, 1, 2);
        BlockPos cell = helper.absolutePos(new BlockPos(5, 1, 5));
        helper.assertTrue(BlockBuilding.place(zombie, helper.getLevel(), cell) == null, "placement refused");
        helper.assertTrue(helper.getLevel().getBlockState(cell).is(Blocks.COBBLESTONE), "the Overworld entry is cobblestone but the block is " + helper.getLevel().getBlockState(cell));
        // other dimensions: their own entry, else the * entry
        Map<String, Block> map = Map.of("minecraft:overworld", Blocks.DIRT, "minecraft:the_nether", Blocks.NETHERRACK, "minecraft:the_end", Blocks.END_STONE, "*", Blocks.COBBLESTONE);
        BlockBuilding.State state = BlockBuilding.state().withBlocks(map);
        var server = helper.getLevel().getServer();
        helper.assertTrue(state.blockFor(server.getLevel(Level.NETHER)) == Blocks.NETHERRACK, "the Nether block is not netherrack");
        helper.assertTrue(state.blockFor(server.getLevel(Level.END)) == Blocks.END_STONE, "the End block is not end stone");
        helper.assertTrue(state.blockFor(server.overworld()) == Blocks.DIRT, "the Overworld block is not dirt");
        helper.assertTrue(BlockBuilding.state().withBlocks(Map.of("minecraft:the_end", Blocks.END_STONE)).blockFor(server.overworld()) == null,
            "a dimension with no entry and no * entry got a block");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = LIFETIME, timeoutTicks = 260)
    public static void placedBlocksDisappearAfterTheirLifetimeButReplacedOnesStay(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 2, 1, 2);
        BlockPos gone = helper.absolutePos(new BlockPos(5, 1, 5));
        BlockPos replaced = helper.absolutePos(new BlockPos(6, 1, 5));
        helper.assertTrue(BlockBuilding.place(zombie, helper.getLevel(), gone) == null, "placement refused");
        helper.assertTrue(BlockBuilding.place(zombie, helper.getLevel(), replaced) == null, "placement refused");
        helper.runAtTickTime(10, () -> helper.setBlock(new BlockPos(6, 1, 5), Blocks.STONE)); // a player replaced it
        helper.runAtTickTime(60, () -> helper.assertTrue(helper.getLevel().getBlockState(gone).is(Blocks.DIRT), "the block vanished before its lifetime (100 ticks)"));
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(gone).isAir(), "the block did not disappear after its lifetime");
            helper.assertTrue(helper.getLevel().getBlockState(replaced).is(Blocks.STONE), "a block that was replaced by something else was removed");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 260)
    public static void withoutALifetimeBlocksStayForever(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 2, 1, 2);
        BlockPos cell = helper.absolutePos(new BlockPos(5, 1, 5));
        helper.assertTrue(BlockBuilding.place(zombie, helper.getLevel(), cell) == null, "placement refused");
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(cell).is(Blocks.DIRT), "the block disappeared although placedBlockLifetimeSeconds is 0");
            helper.succeed();
        });
    }

    // ---- the approved breaking behavior is not disturbed ----

    /** The pits of the breaking tests, with breaking AND building on from day 0: the zombie must still get out, by the staircase. */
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
        zombie.setTarget(target(helper, 7, height + 1, 4));
        return zombie;
    }

    private static boolean stepIntact(GameTestHelper helper) {
        for (int z = 0; z < 9; z++) {
            if (helper.getBlockState(new BlockPos(3, 1, z)).isAir()) {
                return false;
            }
        }
        return true;
    }

    @GameTest(template = ARENA, batch = PITS, timeoutTicks = 600)
    public static void withBuildingOnAZombieStillClimbsOutOfATwoBlockPitByTheStaircase(GameTestHelper helper) {
        Zombie zombie = pit(helper, 2);
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getY() >= helper.absolutePos(new BlockPos(0, 3, 0)).getY() - 0.1 && zombie.getX() > helper.absolutePos(new BlockPos(4, 0, 0)).getX(),
                "the zombie did not climb out of the pit: y " + zombie.getY());
            helper.assertTrue(stepIntact(helper), "the zombie broke the block at its feet, which is the step it needs");
        });
    }

    @GameTest(template = ARENA, batch = PITS, timeoutTicks = 700)
    public static void withBuildingOnAZombieStillClimbsOutOfAThreeBlockPit(GameTestHelper helper) {
        Zombie zombie = pit(helper, 3);
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getY() >= helper.absolutePos(new BlockPos(0, 4, 0)).getY() - 0.1 && zombie.getX() > helper.absolutePos(new BlockPos(5, 0, 0)).getX(),
                "the zombie did not climb out of the three-block pit: y " + zombie.getY());
            helper.assertTrue(stepIntact(helper), "the zombie broke the block at its feet, which is the first step");
        });
    }

    /**
     * What a player sees with the default config after day 14: breaking and building both on, a zombie close to a higher target (between 0.75
     * and 1.5 blocks away sideways, where both goals can act). Only "no deadlock" is asserted, not which goal wins: the zombie gets into melee
     * reach of the target, or the target is hurt, or it is no longer where it stood.
     */
    private static void reachesItsTarget(GameTestHelper helper, Zombie zombie, Villager villager) {
        double startX = villager.getX();
        double startY = villager.getY();
        helper.succeedWhen(() -> helper.assertTrue(zombie.isWithinMeleeAttackRange(villager) || villager.getHealth() < villager.getMaxHealth()
                || villager.isRemoved() || villager.getX() != startX || villager.getY() != startY,
            "deadlock: the zombie is at " + zombie.position() + ", the target at " + villager.position() + ", placed " + ClimbGoal.of(zombie).placedCount()));
    }

    @GameTest(template = ARENA, batch = PITS, timeoutTicks = 700)
    public static void withBothOnAZombieAtTheFootOfATowerStillReachesTheTarget(GameTestHelper helper) {
        floor(helper);
        for (int x = 7; x <= 8; x++) {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(x, y, z, Blocks.STONE);
                }
            }
        }
        Zombie zombie = zombie(helper, PILLAR_X, 1, 4);
        Villager villager = target(helper, 7, 5, 4);
        zombie.setTarget(villager);
        reachesItsTarget(helper, zombie, villager);
    }

    @GameTest(template = ARENA, batch = PITS, timeoutTicks = 700)
    public static void withBothOnAZombieInAPitWithTheTargetAtTheRimStillReachesIt(GameTestHelper helper) {
        floor(helper);
        for (int x = 2; x <= 8; x++) {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y <= 2; y++) {
                    helper.setBlock(x, y, z, Blocks.DIRT);
                }
            }
        }
        Zombie zombie = zombie(helper, 1, 1, 4);
        Villager villager = target(helper, 2, 3, 4);
        zombie.setTarget(villager);
        reachesItsTarget(helper, zombie, villager);
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void theGoalIsInstalledOnlyOnceAndOnlyOnBreakers(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 2, 1, 2);
        helper.assertTrue(ClimbGoal.of(zombie) != null, "a zombie has no climb goal");
        long goals = zombie.goalSelector.getAvailableGoals().stream().filter(g -> g.getGoal() instanceof ClimbGoal).count();
        helper.assertTrue(goals == 1, "the zombie has " + goals + " climb goals");
        helper.assertTrue(ClimbGoal.of(helper.spawn(EntityType.SPIDER, 4, 1, 4)) == null, "a spider is not a breaker but got the goal");
        helper.succeed();
    }

    // ---- floors lower than a full block, plants in the cell, placed blocks that change ----

    /** The tower scene with another floor under the zombie, and optionally something standing on that floor. */
    private static Zombie towerSceneOn(GameTestHelper helper, Block ground, @Nullable Block inCell) {
        Zombie zombie = towerScene(helper);
        for (int x = 0; x <= PILLAR_X; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, ground);
                if (inCell != null) {
                    helper.setBlock(x, 1, z, inCell);
                }
            }
        }
        return zombie;
    }

    /** Two placed blocks show that the pillar grows; reaching the top is not asked (a known rare walk-off). */
    private static void expectPillar(GameTestHelper helper, Zombie zombie) {
        helper.succeedWhen(() -> helper.assertTrue(ClimbGoal.of(zombie).placedCount() >= 2,
            "the zombie placed " + ClimbGoal.of(zombie).placedCount() + " blocks, it stands at " + zombie.position()));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void aZombieClimbsFromADirtPath(GameTestHelper helper) {
        expectPillar(helper, towerSceneOn(helper, Blocks.DIRT_PATH, null));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void aZombieClimbsFromSoulSand(GameTestHelper helper) {
        expectPillar(helper, towerSceneOn(helper, Blocks.SOUL_SAND, null));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void aZombieClimbsFromAmongFlowers(GameTestHelper helper) {
        expectPillar(helper, towerSceneOn(helper, Blocks.GRASS_BLOCK, Blocks.DANDELION));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 500)
    public static void aZombieClimbsFromAmongTorches(GameTestHelper helper) {
        expectPillar(helper, towerSceneOn(helper, Blocks.STONE, Blocks.TORCH));
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 800)
    public static void aZombieBridgesAChasmFromSoulSand(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z < 9; z++) {
                if (x < GAP_FIRST || x > GAP_LAST) {
                    helper.setBlock(x, DEEP, z, Blocks.SOUL_SAND);
                }
            }
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(crossed(helper, zombie), "the zombie did not cross: " + zombie.position() + ", blocks in the gap at floor level " + gapDirt(helper, DEEP));
            helper.assertTrue(gapDirt(helper, DEEP) == 3, "expected a bridge of 3 blocks level with the floor, found " + gapDirt(helper, DEEP));
        });
    }

    @GameTest(template = ARENA, batch = BRIDGE_REPLACED, timeoutTicks = 800)
    public static void aPlacedFloorThatWasReplacedIsOrdinaryGroundForABridge(GameTestHelper helper) {
        Zombie zombie = bridgeScene(helper, DEEP, null, 4);
        helper.runAtTickTime(WAIT, () -> {
            helper.assertTrue(gapDirt(helper, DEEP) == 2, "setup: expected a bridge stopped at 2 blocks, found " + gapDirt(helper, DEEP));
            BlockPos end = null;
            for (int x = GAP_FIRST; x <= GAP_LAST; x++) {
                for (int z = 0; z < 9; z++) {
                    if (helper.getBlockState(new BlockPos(x, DEEP, z)).is(Blocks.DIRT)) {
                        helper.setBlock(x, DEEP, z, Blocks.STONE); // someone rebuilt it: not the zombie's work any more
                        end = new BlockPos(x, DEEP, z);
                    }
                }
            }
            // stand it on the far end, on a cell that the records still know
            Vec3 on = Vec3.atBottomCenterOf(helper.absolutePos(end.above()));
            zombie.teleportTo(on.x, on.y, on.z);
        });
        helper.runAtTickTime(WAIT + CONTROL, () -> {
            helper.assertTrue(gapDirt(helper, DEEP) >= 1, "no new block from ground that is no longer a placed block, zombie at " + zombie.position());
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = AREA_UNIT, timeoutTicks = 100)
    public static void placedDirtThatGrewGrassStillCountsForTheAreaLimit(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 2, 1, 2);
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(5, 1, 5));
        BlockPos b = helper.absolutePos(new BlockPos(6, 1, 5));
        helper.assertTrue(BlockBuilding.place(zombie, level, a) == null, "first placement refused");
        helper.assertTrue(BlockBuilding.place(zombie, level, b) == null, "second placement refused");
        level.setBlock(a, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        level.setBlock(b, Blocks.MYCELIUM.defaultBlockState(), 3);
        helper.assertTrue(BlockBuilding.place(zombie, level, helper.absolutePos(new BlockPos(7, 1, 5))) != null, "grass grew on the placed dirt and it stopped counting");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = LIFETIME, timeoutTicks = 300)
    public static void placedDirtThatGrewGrassStillExpires(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 2, 1, 2);
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(5, 1, 5));
        helper.assertTrue(BlockBuilding.place(zombie, level, a) == null, "placement refused");
        level.setBlock(a, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(level.getBlockState(a).isAir(), "the placed block grew grass and was never removed: " + level.getBlockState(a));
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void placedBlocksThatFallOrAreNotFullCubesAreRejected(GameTestHelper helper) {
        List<? extends String> configured = ZauConfig.PLACED_BLOCKS.get();
        BlockBuilding.State before = BlockBuilding.state();
        try {
            for (String bad : List.of("minecraft:sand", "minecraft:gravel", "minecraft:oak_slab", "minecraft:soul_sand", "minecraft:torch",
                "minecraft:suspicious_sand", "minecraft:suspicious_gravel")) {
                ZauConfig.PLACED_BLOCKS.set(List.of("minecraft:overworld=" + bad, "*=minecraft:cobblestone"));
                BlockBuilding.rebuild();
                Block chosen = BlockBuilding.state().blockFor(helper.getLevel());
                helper.assertTrue(chosen == Blocks.COBBLESTONE, bad + " was not rejected, the block is " + chosen);
            }
            ZauConfig.PLACED_BLOCKS.set(List.of("minecraft:overworld=minecraft:glass"));
            BlockBuilding.rebuild();
            helper.assertTrue(BlockBuilding.state().blockFor(helper.getLevel()) == Blocks.GLASS, "a full cube was rejected");
        } finally {
            ZauConfig.PLACED_BLOCKS.set(configured);
            BlockBuilding.publish(before);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = ON, timeoutTicks = 100)
    public static void onlyFragileThingsGiveWayToAPillarBlock(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 1, 1, 1);
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(4, 1, 4);
        BlockPos cell = helper.absolutePos(rel);
        for (Block fragile : List.of(Blocks.DANDELION, Blocks.TORCH, Blocks.RAIL)) {
            helper.setBlock(rel, fragile);
            helper.assertTrue(BlockBuilding.place(zombie, level, cell) != null, "a bridge or a cover replaced " + fragile);
            helper.assertTrue(BlockBuilding.place(zombie, level, cell, true) == null, "a pillar block was refused on " + fragile);
            helper.assertBlockPresent(Blocks.DIRT, rel);
            helper.assertItemEntityPresent(fragile.asItem(), rel, 2.0);
            helper.setBlock(rel, Blocks.AIR);
            helper.killAllEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class);
        }
        for (Block stays : List.of(Blocks.OAK_SIGN, Blocks.COBWEB, Blocks.WHITE_CARPET, Blocks.OAK_SLAB)) {
            helper.setBlock(rel, stays);
            helper.assertTrue(BlockBuilding.place(zombie, level, cell, true) != null, "a pillar block was placed over " + stays);
            helper.assertBlockPresent(stays, rel);
            helper.setBlock(rel, Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = AREA_UNIT, timeoutTicks = 100)
    public static void aRefusedPlacementLeavesTheFlowerAlone(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = zombie(helper, 2, 1, 2);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(BlockBuilding.place(zombie, level, helper.absolutePos(new BlockPos(5, 1, 5))) == null, "first placement refused");
        helper.assertTrue(BlockBuilding.place(zombie, level, helper.absolutePos(new BlockPos(6, 1, 5))) == null, "second placement refused");
        BlockPos rel = new BlockPos(7, 1, 5);
        helper.setBlock(rel, Blocks.DANDELION);
        String refused = BlockBuilding.place(zombie, level, helper.absolutePos(rel), true);
        helper.assertTrue(refused != null && refused.startsWith("area limit"), "expected the area limit, got " + refused);
        helper.assertBlockPresent(Blocks.DANDELION, rel);
        helper.succeed();
    }
}
