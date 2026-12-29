package com.rakku.zombieapocalypseutilities.gametest;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.horde.ZombieHorde;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.border.WorldBorder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/**
 * Module F GameTests. They call {@link ZombieHorde#second} and {@link ZombieHorde#round} directly with a spot of their
 * own, because adding a player to the level would also start the real tick hook, which would spawn zombies next to
 * every other arena. A zombie placed by a round is found by comparing the zombies of the level before and after the
 * call (a test body runs inside one tick, so nothing else can add one in between).
 *
 * <p>The state is static, so every state has its own batch, and zombies are counted level-wide by the limit, so each
 * batch starts and ends with no zombie in the level. The superflat floor is far below the fixed minimum height of the
 * module (1), so the tests publish a minimum of the world's bottom.
 */
@GameTestHolder(ZombieApocalypseUtilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZombieHordeGameTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String EMPTY = "empty";
    private static final String ON = "hordeOn";
    private static final String LIMIT = "hordeLimit";
    private static final String NO_LIMIT = "hordeNoLimit";
    private static final String START_DAY = "hordeStartDay";
    private static final String DIMENSION = "hordeDimension";
    private static final String PEACEFUL = "hordePeaceful";
    private static final String TIMING = "hordeTiming";
    private static final String MOB_SPAWNING = "hordeMobSpawning";
    private static final String BORDER = "hordeBorder";
    private static final String TWO_PLAYERS = "hordeTwoPlayers";
    private static final String CHANCE = "hordeChance";
    private static final String OVERWORLD = "minecraft:overworld";
    private static final int MIN_RING = 3;
    private static final int MAX_RING = 9;
    private static final int WANTED = 3;

    /** Chance 1, plenty of attempts, exactly {@code wanted} zombies per round, a small ring, the world's bottom as floor. */
    private static ZombieHorde.State state(int wanted, int maxZombies, long startDay, Set<String> dimensions) {
        return new ZombieHorde.State(true, 1.0, 200, wanted, wanted, MIN_RING, MAX_RING, maxZombies, startDay, dimensions, -64, 256, false);
    }

    /** The real tick hook must not act during these tests (a player of another test would get zombies): publish a disabled state. */
    private static void hookOff() {
        ZombieHorde.publish(new ZombieHorde.State(false, 0.0, 1, 1, 1, 0, 1, 0, 0, Set.of(), 1, 256, false));
    }

    private static ZombieHorde.State loud(ZombieHorde.State s) {
        return new ZombieHorde.State(s.enabled(), s.chancePerSecond(), s.attempts(), s.minAmount(), s.maxAmount(), s.minDistance(), s.maxDistance(),
            s.maxZombies(), s.startDay(), s.dimensions(), s.minHeight(), s.maxHeight(), true);
    }

    private static ZombieHorde.State plain() {
        return state(WANTED, 0, 0, Set.of(OVERWORLD));
    }

    @BeforeBatch(batch = ON) public static void beforeOn(ServerLevel l) { hookOff(); }
    @BeforeBatch(batch = LIMIT) public static void beforeLimit(ServerLevel l) { hookOff(); }
    @BeforeBatch(batch = NO_LIMIT) public static void beforeNoLimit(ServerLevel l) { hookOff(); }
    @BeforeBatch(batch = START_DAY) public static void beforeStartDay(ServerLevel l) { hookOff(); }
    @BeforeBatch(batch = DIMENSION) public static void beforeDimension(ServerLevel l) { hookOff(); }
    @BeforeBatch(batch = PEACEFUL) public static void beforePeaceful(ServerLevel l) { hookOff(); }
    @BeforeBatch(batch = TIMING) public static void beforeTiming(ServerLevel l) { hookOff(); }
    @BeforeBatch(batch = CHANCE) public static void beforeChance(ServerLevel l) { hookOff(); }
    @AfterBatch(batch = CHANCE) public static void afterChance(ServerLevel l) { ZombieHorde.rebuild(); }

    @AfterBatch(batch = ON) public static void afterOn(ServerLevel l) { ZombieHorde.rebuild(); }
    @AfterBatch(batch = LIMIT) public static void afterLimit(ServerLevel l) { ZombieHorde.rebuild(); }
    @AfterBatch(batch = NO_LIMIT) public static void afterNoLimit(ServerLevel l) { ZombieHorde.rebuild(); }
    @AfterBatch(batch = START_DAY) public static void afterStartDay(ServerLevel l) { ZombieHorde.rebuild(); }
    @AfterBatch(batch = DIMENSION) public static void afterDimension(ServerLevel l) { ZombieHorde.rebuild(); }
    @AfterBatch(batch = PEACEFUL) public static void afterPeaceful(ServerLevel l) { ZombieHorde.rebuild(); }
    @AfterBatch(batch = TIMING) public static void afterTiming(ServerLevel l) { ZombieHorde.rebuild(); }

    @BeforeBatch(batch = MOB_SPAWNING) public static void beforeMobSpawning(ServerLevel l) { hookOff(); }
    @BeforeBatch(batch = BORDER) public static void beforeBorder(ServerLevel l) { hookOff(); }
    @BeforeBatch(batch = TWO_PLAYERS) public static void beforeTwoPlayers(ServerLevel l) { hookOff(); }
    @AfterBatch(batch = MOB_SPAWNING) public static void afterMobSpawning(ServerLevel l) { ZombieHorde.rebuild(); }
    @AfterBatch(batch = BORDER) public static void afterBorder(ServerLevel l) { ZombieHorde.rebuild(); }
    @AfterBatch(batch = TWO_PLAYERS) public static void afterTwoPlayers(ServerLevel l) { ZombieHorde.rebuild(); }

    // ---- scenes ----

    /** The GameTest server runs with doMobSpawning off: {@link #run} turns it on around the call, this test does not. */
    @GameTest(template = EMPTY, batch = MOB_SPAWNING)
    public static void theHordeObeysDoMobSpawning(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = centre(helper);
        helper.assertTrue(!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING), "setup: the rule is expected to be off here");
        Set<Zombie> before = zombies(helper);
        int spawned = ZombieHorde.second(level, plain(), level.getRandom(), List.of(centre));
        List<Zombie> fresh = new ArrayList<>(zombies(helper));
        fresh.removeAll(before);
        discard(fresh);
        helper.assertTrue(spawned == 0 && fresh.isEmpty(), "doMobSpawning is off but " + spawned + " zombies spawned");
        List<Zombie> on = run(helper, centre, plain());
        helper.assertTrue(on.size() == WANTED, "with the rule on " + WANTED + " should spawn, found " + on.size());
        discard(on);
        helper.succeed();
    }

    /** The border covers only the half of the ring east of the centre. */
    @GameTest(template = EMPTY, batch = BORDER)
    public static void noZombieSpawnsOutsideTheWorldBorder(GameTestHelper helper) {
        BlockPos centre = centre(helper);
        WorldBorder border = helper.getLevel().getWorldBorder();
        double oldX = border.getCenterX();
        double oldZ = border.getCenterZ();
        double oldSize = border.getSize();
        List<Zombie> all = new ArrayList<>();
        int outside = 0;
        try {
            border.setCenter(centre.getX() + 20.0, centre.getZ());
            border.setSize(40.0); // from the centre's x eastwards
            for (int i = 0; i < 20; i++) {
                all.addAll(run(helper, centre, plain()));
            }
            for (Zombie z : all) {
                if (!border.isWithinBounds(z.getX(), z.getZ())) {
                    outside++;
                }
            }
        } finally {
            border.setCenter(oldX, oldZ);
            border.setSize(oldSize);
            discard(all);
        }
        helper.assertTrue(!all.isEmpty(), "control: nothing spawned inside the border");
        helper.assertTrue(outside == 0, outside + " of " + all.size() + " zombies spawned outside the world border");
        helper.succeed();
    }

    /** With two players closer together than the ring, no zombie appears nearer than minDistance to either. */
    @GameTest(template = EMPTY, batch = TWO_PLAYERS)
    public static void theMinimumDistanceHoldsForEveryPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos first = centre(helper);
        BlockPos other = first.offset(6, 0, 0);
        List<Zombie> all = new ArrayList<>();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, level.getServer());
        try {
            for (int i = 0; i < 20; i++) {
                Set<Zombie> before = zombies(helper);
                ZombieHorde.second(level, plain(), level.getRandom(), List.of(first, other));
                for (Zombie z : zombies(helper)) {
                    if (!before.contains(z)) {
                        all.add(z);
                    }
                }
            }
        } finally {
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        }
        double nearest = Double.MAX_VALUE;
        for (Zombie z : all) {
            for (BlockPos c : List.of(first, other)) {
                double dx = z.getX() - c.getX();
                double dy = z.getY() + 0.5 - c.getY();
                double dz = z.getZ() - c.getZ();
                nearest = Math.min(nearest, Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
        }
        discard(all);
        helper.assertTrue(all.size() >= 30, "control: only " + all.size() + " zombies spawned");
        helper.assertTrue(nearest >= MIN_RING - 0.01, "a zombie spawned " + nearest + " blocks from a player, under " + MIN_RING);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void aRoundPutsExactlyTheWantedZombiesInsideTheRing(GameTestHelper helper) {
        BlockPos centre = centre(helper);
        List<Zombie> fresh = run(helper, centre, loud(plain())); // debugLog on: also proves the log line does not throw
        helper.assertTrue(fresh.size() == WANTED, "expected " + WANTED + " zombies, found " + fresh.size());
        for (Zombie z : fresh) {
            double dx = z.getX() - centre.getX();
            double dy = z.getY() + 0.5 - centre.getY();
            double dz = z.getZ() - centre.getZ();
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            helper.assertTrue(dist >= MIN_RING - 0.01 && dist <= MAX_RING + 0.01, "a zombie spawned " + dist + " blocks away, outside " + MIN_RING + ".." + MAX_RING);
            helper.assertTrue(z.getSpawnType() == MobSpawnType.NATURAL, "the zombie has spawn type " + z.getSpawnType());
            helper.assertTrue(Math.abs(z.getX() - Math.floor(z.getX()) - 0.5) < 1e-6 && Math.abs(z.getZ() - Math.floor(z.getZ()) - 0.5) < 1e-6,
                "the zombie is not in the middle of its block: " + z.getX() + ", " + z.getZ());
            helper.assertTrue(!helper.getLevel().getBlockState(z.blockPosition().below()).isAir(), "the zombie has no floor below it");
        }
        discard(fresh);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = LIMIT)
    public static void aFullDimensionStopsTheRoundAndTheLimitCapsTheAmount(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = centre(helper);
        for (int i = 0; i < 3; i++) {
            Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
            z.setNoAi(true);
        }
        // 6 are wanted and the limit is 5: the room is 5 minus the zombies in the level, normally 3 + 0 = room for 2.
        List<Zombie> there = new ArrayList<>(zombies(helper));
        if (there.size() != 3) {
            for (Zombie z : there) {
                LOGGER.warn("[hordeLimit] zombie in the level: {} tickCount {} noAi {}", z.blockPosition(), z.tickCount, z.isNoAi());
            }
        }
        int room = Math.max(0, 5 - there.size());
        List<Zombie> first = run(helper, centre, state(6, 5, 0, Set.of(OVERWORLD)));
        helper.assertTrue(first.size() == room, "the limit leaves room for " + room + " (" + there.size() + " zombies were there), found " + first.size() + " new zombies");
        List<Zombie> second = run(helper, centre, state(6, 5, 0, Set.of(OVERWORLD)));
        helper.assertTrue(second.isEmpty(), "the dimension is full but a round still spawned " + second.size());
        discard(first);
        helper.succeed();
    }

    /** The control of the one above: the same scene with no limit spawns all 6 wanted. */
    @GameTest(template = EMPTY, batch = NO_LIMIT)
    public static void withoutALimitTheSameRoundSpawnsEverythingWanted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = centre(helper);
        for (int i = 0; i < 3; i++) {
            Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
            z.setNoAi(true);
        }
        List<Zombie> fresh = run(helper, centre, state(6, 0, 0, Set.of(OVERWORLD)));
        helper.assertTrue(fresh.size() == 6, "expected 6 zombies, found " + fresh.size());
        discard(fresh);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = START_DAY)
    public static void theHordeWaitsForItsStartDay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = centre(helper);
        ZombieHorde.State s = state(WANTED, 0, 5, Set.of(OVERWORLD));
        long dayTime = level.getDayTime();
        level.setDayTime(24_000L * 4 + 6000);
        List<Zombie> early = run(helper, centre, s);
        helper.assertTrue(early.isEmpty(), "day 4 is before startDay 5 but " + early.size() + " zombies spawned");
        level.setDayTime(24_000L * 5 + 6000);
        List<Zombie> on = run(helper, centre, s);
        level.setDayTime(dayTime); // put the clock back within this tick, for the tests that follow
        helper.assertTrue(on.size() == WANTED, "day 5 should spawn " + WANTED + ", found " + on.size());
        discard(on);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = DIMENSION)
    public static void aDimensionOutsideTheListGetsNothingAndTheListedOneDoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = centre(helper);
        List<Zombie> none = run(helper, centre, state(WANTED, 0, 0, Set.of("minecraft:the_nether")));
        helper.assertTrue(none.isEmpty(), "the overworld is not listed but " + none.size() + " zombies spawned");
        List<Zombie> on = run(helper, centre, plain());
        helper.assertTrue(on.size() == WANTED, "the listed overworld should spawn " + WANTED + ", found " + on.size());
        discard(on);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = PEACEFUL)
    public static void nothingSpawnsOnPeacefulAndSomethingDoesOnNormal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = centre(helper);
        Difficulty before = level.getDifficulty();
        level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
        List<Zombie> none = run(helper, centre, plain());
        level.getServer().setDifficulty(before, true);
        helper.assertTrue(none.isEmpty(), "Peaceful but " + none.size() + " zombies spawned");
        List<Zombie> on = run(helper, centre, plain());
        helper.assertTrue(on.size() == WANTED, "Normal should spawn " + WANTED + ", found " + on.size());
        discard(on);
        helper.succeed();
    }

    /** 100 seconds with a fixed random seed: chance 0 never spawns, chance 0.5 spawns in about half of them, chance 1 in all. */
    @GameTest(template = EMPTY, batch = CHANCE)
    public static void theChancePerSecondDecidesHowOftenARoundHappens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = centre(helper);
        Set<Zombie> before = zombies(helper);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, level.getServer()); // the test server has it off
        int[] withRound = new int[3];
        double[] chances = {0.0, 0.5, 1.0};
        try {
            for (int c = 0; c < chances.length; c++) {
                ZombieHorde.State s = new ZombieHorde.State(true, chances[c], 200, 1, 1, MIN_RING, MAX_RING, 0, 0,
                    Set.of(OVERWORLD), -64, 256, false);
                RandomSource random = RandomSource.create(20261223L);
                for (int i = 0; i < 100; i++) {
                    if (ZombieHorde.second(level, s, random, List.of(centre)) > 0) {
                        withRound[c]++;
                    }
                    for (Zombie z : zombies(helper)) {
                        if (!before.contains(z)) {
                            z.discard();
                        }
                    }
                }
            }
        } finally {
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        }
        helper.assertTrue(withRound[0] == 0, "chance 0 had " + withRound[0] + " rounds in 100 seconds");
        helper.assertTrue(withRound[1] >= 25 && withRound[1] <= 75, "chance 0.5 had " + withRound[1] + " rounds in 100 seconds");
        helper.assertTrue(withRound[2] == 100, "chance 1 had " + withRound[2] + " rounds in 100 seconds");
        helper.succeed();
    }

    /** Not an assertion of speed: it logs the cost of a round (superflat, three zombies) for the test notes. */
    @GameTest(template = EMPTY, batch = TIMING)
    public static void aRoundTakesAboutAMillisecondOrLess(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = centre(helper);
        int rounds = 50;
        long worst = 0;
        long total = 0;
        List<Zombie> all = new ArrayList<>();
        for (int i = 0; i < rounds; i++) {
            Set<Zombie> before = zombies(helper);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, level.getServer());
            long t0 = System.nanoTime();
            ZombieHorde.second(level, plain(), level.getRandom(), List.of(centre));
            long dt = System.nanoTime() - t0;
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            total += dt;
            worst = Math.max(worst, dt);
            for (Zombie z : zombies(helper)) {
                if (!before.contains(z)) {
                    all.add(z);
                }
            }
        }
        LOGGER.info("[hordeTiming] {} rounds of {} zombies: average {} us, worst {} us", rounds, WANTED, total / rounds / 1000, worst / 1000);
        discard(all);
        helper.succeed();
    }

    // ---- helpers ----

    private static BlockPos centre(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 1, 1));
    }

    private static Set<Zombie> zombies(GameTestHelper helper) {
        return new HashSet<>(helper.getLevel().getEntities(EntityType.ZOMBIE, e -> true));
    }

    /** Runs one second of the horde with the given state and returns the zombies it added; checks the count agrees. */
    private static List<Zombie> run(GameTestHelper helper, BlockPos centre, ZombieHorde.State s) {
        ServerLevel level = helper.getLevel();
        Set<Zombie> before = zombies(helper);
        int spawned;
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, level.getServer()); // the test server has it off
        try {
            spawned = ZombieHorde.second(level, s, level.getRandom(), List.of(centre));
        } finally {
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        }
        List<Zombie> fresh = new ArrayList<>();
        for (Zombie z : zombies(helper)) {
            if (!before.contains(z)) {
                fresh.add(z);
            }
        }
        helper.assertTrue(fresh.size() == spawned, "the round says it spawned " + spawned + " but " + fresh.size() + " new zombies exist");
        return fresh;
    }

    private static void discard(List<Zombie> list) {
        list.forEach(Zombie::discard);
    }

    private ZombieHordeGameTests() {}
}
