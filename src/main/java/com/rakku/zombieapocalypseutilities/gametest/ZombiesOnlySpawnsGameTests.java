package com.rakku.zombieapocalypseutilities.gametest;

import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.spawn.ZombiesOnlySpawns;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.Entity;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Module B GameTests. Natural spawning only runs near a player and the GameTest server has none, so the hooks are
 * called directly: {@code EventHooks.getPotentialSpawns} (the list rewrite, called by {@code NaturalSpawner.mobsAt}),
 * {@code EventHooks.finalizeMobSpawn} (the other spawns) and a posted {@code PlayerSpawnPhantomsEvent}.
 * Every state has its own batch (the state is static); OFF and DIMENSION_DISABLED are the controls: the same call
 * must leave things alone.
 */
@GameTestHolder(ZombieApocalypseUtilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZombiesOnlySpawnsGameTests {
    private static final String EMPTY = "empty";
    private static final String ON = "zonlyOn";
    private static final String ALLOW_CREEPER = "zonlyAllowCreeper";
    private static final String SCOPE = "zonlyScope";
    /** A real spawner block ticked at midnight on a sky platform: module on, and module off (the control). */
    private static final String SPAWNER_ON = "zonlySpawnerBlockOn";
    private static final String SPAWNER_OFF = "zonlySpawnerBlockOff";
    private static final String CAP = "zonlyCap";
    private static final String CAP_EDGE = "zonlyCapEdge";
    private static final String OFF = "zonlyOff";
    /** End to end through NaturalSpawner at midnight, module on / module off (the control). */
    private static final String E2E_ON = "zonlyEndToEndOn";
    private static final String E2E_OFF = "zonlyEndToEndOff";
    private static final String DIM_OFF = "zonlyDimensionDisabled";
    /** Riders of cancelled jockeys, portal zombies and tight spaces: module on, off, and with the rider allowed. */
    private static final String FIT_ON = "zonlyFitOn";
    private static final String FIT_OFF = "zonlyFitOff";
    private static final String FIT_ALLOW_PIGLIN = "zonlyFitAllowPiglin";
    private static final String ARENA = "arena";
    private static final ResourceLocation OVERWORLD = ResourceLocation.withDefaultNamespace("overworld");

    private static Set<MobSpawnType> defaultTypes() {
        Set<MobSpawnType> types = new java.util.HashSet<>();
        for (String s : ZauConfig.DEFAULT_REPLACE_SPAWN_TYPES) {
            types.add(MobSpawnType.valueOf(s));
        }
        return types;
    }

    private static Set<EntityType<?>> replaced(List<String> allowed) {
        return ZombiesOnlySpawns.resolveReplaced(ZauConfig.DEFAULT_REPLACED_MOBS, allowed);
    }

    private static void publishOn(List<String> allowed) {
        ZombiesOnlySpawns.publish(true, replaced(allowed), Set.of(), defaultTypes(), false);
    }

    @BeforeBatch(batch = ON) public static void beforeOn(ServerLevel l) { publishOn(List.of()); }
    @BeforeBatch(batch = SCOPE) public static void beforeScope(ServerLevel l) {
        ZombiesOnlySpawns.publish(true, ZombiesOnlySpawns.resolveReplaced(List.of("minecraft:skeleton"), List.of()), Set.of(), defaultTypes(), false);
    }
    @AfterBatch(batch = SCOPE) public static void afterScope(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }
    @BeforeBatch(batch = SPAWNER_ON) public static void beforeSpawnerOn(ServerLevel l) { publishOn(List.of()); midnight(l); }
    @BeforeBatch(batch = SPAWNER_OFF) public static void beforeSpawnerOff(ServerLevel l) {
        ZombiesOnlySpawns.publish(false, replaced(List.of()), Set.of(), defaultTypes(), false);
        midnight(l);
    }
    @AfterBatch(batch = SPAWNER_ON) public static void afterSpawnerOn(ServerLevel l) { ZombiesOnlySpawns.rebuild(); l.setDayTime(6000); }
    @AfterBatch(batch = SPAWNER_OFF) public static void afterSpawnerOff(ServerLevel l) { ZombiesOnlySpawns.rebuild(); l.setDayTime(6000); }
    @BeforeBatch(batch = CAP) public static void beforeCap(ServerLevel l) { publishOn(List.of()); }
    @BeforeBatch(batch = CAP_EDGE) public static void beforeCapEdge(ServerLevel l) { publishOn(List.of()); }
    @BeforeBatch(batch = ALLOW_CREEPER) public static void beforeAllow(ServerLevel l) { publishOn(List.of("minecraft:creeper")); }
    @BeforeBatch(batch = OFF) public static void beforeOff(ServerLevel l) {
        ZombiesOnlySpawns.publish(false, replaced(List.of()), Set.of(), defaultTypes(), false);
    }
    @BeforeBatch(batch = DIM_OFF) public static void beforeDim(ServerLevel l) {
        ZombiesOnlySpawns.publish(true, replaced(List.of()), Set.of(OVERWORLD), defaultTypes(), false);
    }
    @BeforeBatch(batch = E2E_ON) public static void beforeE2eOn(ServerLevel l) { publishOn(List.of()); midnight(l); }
    @BeforeBatch(batch = E2E_OFF) public static void beforeE2eOff(ServerLevel l) {
        ZombiesOnlySpawns.publish(false, replaced(List.of()), Set.of(), defaultTypes(), false);
        midnight(l);
    }
    @AfterBatch(batch = E2E_ON) public static void afterE2eOn(ServerLevel l) { ZombiesOnlySpawns.rebuild(); l.setDayTime(6000); }
    @AfterBatch(batch = E2E_OFF) public static void afterE2eOff(ServerLevel l) { ZombiesOnlySpawns.rebuild(); l.setDayTime(6000); }
    @AfterBatch(batch = ON) public static void afterOn(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }
    @AfterBatch(batch = CAP) public static void afterCap(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }
    @AfterBatch(batch = CAP_EDGE) public static void afterCapEdge(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }
    @AfterBatch(batch = ALLOW_CREEPER) public static void afterAllow(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }
    @AfterBatch(batch = OFF) public static void afterOff(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }
    @AfterBatch(batch = DIM_OFF) public static void afterDim(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }
    @BeforeBatch(batch = FIT_ON) public static void beforeFitOn(ServerLevel l) { publishOn(List.of()); }
    @BeforeBatch(batch = FIT_OFF) public static void beforeFitOff(ServerLevel l) {
        ZombiesOnlySpawns.publish(false, replaced(List.of()), Set.of(), defaultTypes(), false);
    }
    @BeforeBatch(batch = FIT_ALLOW_PIGLIN) public static void beforeFitAllow(ServerLevel l) { publishOn(List.of("minecraft:zombified_piglin")); }
    @AfterBatch(batch = FIT_ON) public static void afterFitOn(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }
    @AfterBatch(batch = FIT_OFF) public static void afterFitOff(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }
    @AfterBatch(batch = FIT_ALLOW_PIGLIN) public static void afterFitAllow(ServerLevel l) { ZombiesOnlySpawns.rebuild(); }

    // ---- helpers ----

    private static WeightedRandomList<MobSpawnSettings.SpawnerData> plainsMonsters(GameTestHelper helper) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS)
            .getMobSettings().getMobs(MobCategory.MONSTER);
    }

    private static WeightedRandomList<MobSpawnSettings.SpawnerData> netherMonsters(GameTestHelper helper) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(Biomes.NETHER_WASTES)
            .getMobSettings().getMobs(MobCategory.MONSTER);
    }

    private static WeightedRandomList<MobSpawnSettings.SpawnerData> rewrite(GameTestHelper helper, MobCategory category,
                                                                           WeightedRandomList<MobSpawnSettings.SpawnerData> old) {
        return EventHooks.getPotentialSpawns(helper.getLevel(), category, helper.absolutePos(new BlockPos(1, 1, 1)), old);
    }

    private static int totalWeight(WeightedRandomList<MobSpawnSettings.SpawnerData> list) {
        return list.unwrap().stream().mapToInt(d -> d.getWeight().asInt()).sum();
    }

    private static boolean allZombies(WeightedRandomList<MobSpawnSettings.SpawnerData> list) {
        return list.unwrap().stream().allMatch(d -> d.type == EntityType.ZOMBIE);
    }

    private static BlockPos spot(GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        return helper.absolutePos(new BlockPos(1, 1, 1));
    }

    private static <T extends Mob> T mobAt(GameTestHelper helper, EntityType<T> type, BlockPos pos) {
        T mob = type.create(helper.getLevel());
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 90.0F, 0.0F);
        return mob;
    }

    private static void finalizeSpawn(GameTestHelper helper, Mob mob, MobSpawnType type) {
        EventHooks.finalizeMobSpawn(mob, helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(mob.blockPosition()), type, null);
    }

    private static List<Zombie> zombiesAround(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getEntitiesOfClass(Zombie.class, new AABB(pos).inflate(2.0));
    }

    // ---- 1. natural spawning: the list rewrite (module on) ----

    @GameTest(template = EMPTY, batch = ON)
    public static void overworldListKeepsNoReplacedMobAndTheWeightMovesToZombies(GameTestHelper helper) {
        WeightedRandomList<MobSpawnSettings.SpawnerData> old = plainsMonsters(helper);
        WeightedRandomList<MobSpawnSettings.SpawnerData> now = rewrite(helper, MobCategory.MONSTER, old);
        helper.assertTrue(old.unwrap().stream().anyMatch(d -> d.type != EntityType.ZOMBIE), "setup: the plains list has only zombies already");
        helper.assertTrue(allZombies(now), "a replaced mob is still in the list: " + now.unwrap().stream().map(d -> d.type).collect(Collectors.toList()));
        helper.assertTrue(totalWeight(now) == totalWeight(old), "the total weight changed: " + totalWeight(old) + " -> " + totalWeight(now));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void theInjectedZombieEntryIsTheSameObjectOnEveryCall(GameTestHelper helper) {
        WeightedRandomList<MobSpawnSettings.SpawnerData> old = plainsMonsters(helper);
        WeightedRandomList<MobSpawnSettings.SpawnerData> first = rewrite(helper, MobCategory.MONSTER, old);
        WeightedRandomList<MobSpawnSettings.SpawnerData> second = rewrite(helper, MobCategory.MONSTER, old);
        List<MobSpawnSettings.SpawnerData> injected1 = new ArrayList<>(first.unwrap());
        injected1.removeAll(old.unwrap());
        helper.assertTrue(injected1.size() == 1, "expected exactly one injected entry, found " + injected1.size());
        // NaturalSpawner draws an entry from one call and validates it with unwrap().contains(entry) on another call;
        // SpawnerData has no equals(), so this only works if the very same object comes back.
        helper.assertTrue(second.unwrap().contains(injected1.get(0)), "the second call did not return the same injected object: a natural zombie would never spawn");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void netherListGainsAZombieEntry(GameTestHelper helper) {
        WeightedRandomList<MobSpawnSettings.SpawnerData> old = netherMonsters(helper);
        WeightedRandomList<MobSpawnSettings.SpawnerData> now = rewrite(helper, MobCategory.MONSTER, old);
        helper.assertTrue(old.unwrap().stream().noneMatch(d -> d.type == EntityType.ZOMBIE), "setup: the nether list already has a zombie");
        helper.assertTrue(allZombies(now) && !now.unwrap().isEmpty(), "the nether list is not all zombies: " + now.unwrap().stream().map(d -> d.type).collect(Collectors.toList()));
        helper.assertTrue(totalWeight(now) == totalWeight(old), "the total weight changed");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void otherCategoriesAreNotTouched(GameTestHelper helper) {
        WeightedRandomList<MobSpawnSettings.SpawnerData> old = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME)
            .getOrThrow(Biomes.PLAINS).getMobSettings().getMobs(MobCategory.CREATURE);
        WeightedRandomList<MobSpawnSettings.SpawnerData> now = rewrite(helper, MobCategory.CREATURE, old);
        helper.assertTrue(now.unwrap().equals(old.unwrap()), "a creature list was changed");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALLOW_CREEPER)
    public static void anAllowedMobStaysInTheListAndStillSpawnsFromSpawners(GameTestHelper helper) {
        WeightedRandomList<MobSpawnSettings.SpawnerData> old = plainsMonsters(helper);
        WeightedRandomList<MobSpawnSettings.SpawnerData> now = rewrite(helper, MobCategory.MONSTER, old);
        MobSpawnSettings.SpawnerData creeper = old.unwrap().stream().filter(d -> d.type == EntityType.CREEPER).findFirst().orElseThrow();
        helper.assertTrue(now.unwrap().contains(creeper), "the allowed creeper entry was removed");
        helper.assertTrue(now.unwrap().stream().noneMatch(d -> d.type == EntityType.SKELETON), "a skeleton entry is still there");
        BlockPos pos = spot(helper);
        Mob creeperMob = mobAt(helper, EntityType.CREEPER, pos);
        finalizeSpawn(helper, creeperMob, MobSpawnType.SPAWNER);
        helper.assertFalse(creeperMob.isSpawnCancelled(), "an allowed creeper from a spawner was cancelled");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = SCOPE)
    public static void replacedMobsLimitsTheScope(GameTestHelper helper) {
        WeightedRandomList<MobSpawnSettings.SpawnerData> old = plainsMonsters(helper);
        WeightedRandomList<MobSpawnSettings.SpawnerData> now = rewrite(helper, MobCategory.MONSTER, old);
        helper.assertTrue(now.unwrap().stream().noneMatch(d -> d.type == EntityType.SKELETON), "the skeleton entry is still in the list");
        MobSpawnSettings.SpawnerData creeper = old.unwrap().stream().filter(d -> d.type == EntityType.CREEPER).findFirst().orElseThrow();
        helper.assertTrue(now.unwrap().contains(creeper), "a creeper entry was removed although only skeletons are in replacedMobs");
        helper.assertTrue(totalWeight(now) == totalWeight(old), "the total weight changed");
        helper.succeed();
    }

    // ---- controls for the list: module off, dimension disabled ----

    @GameTest(template = EMPTY, batch = OFF)
    public static void offLeavesTheListAlone(GameTestHelper helper) {
        WeightedRandomList<MobSpawnSettings.SpawnerData> old = plainsMonsters(helper);
        helper.assertTrue(rewrite(helper, MobCategory.MONSTER, old).unwrap().equals(old.unwrap()), "the module is off but the list changed");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = DIM_OFF)
    public static void aDisabledDimensionLeavesTheListAlone(GameTestHelper helper) {
        WeightedRandomList<MobSpawnSettings.SpawnerData> old = plainsMonsters(helper);
        helper.assertTrue(rewrite(helper, MobCategory.MONSTER, old).unwrap().equals(old.unwrap()), "the overworld is disabled but the list changed");
        helper.succeed();
    }

    // ---- 2. other spawns (module on) ----

    @GameTest(template = EMPTY, batch = ON)
    public static void aSpawnerSkeletonOnStoneBecomesAZombieThatKeepsTheSpawnerType(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, skeleton, MobSpawnType.SPAWNER);
        helper.assertTrue(skeleton.isSpawnCancelled(), "the skeleton was not cancelled");
        List<Zombie> zombies = zombiesAround(helper, pos);
        helper.assertTrue(zombies.size() == 1, "expected one replacement zombie, found " + zombies.size());
        helper.assertTrue(zombies.get(0).getSpawnType() == MobSpawnType.SPAWNER, "the zombie lost the SPAWNER spawn type: " + zombies.get(0).getSpawnType());
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void aSkeletonInMidAirIsCancelledWithoutAZombie(GameTestHelper helper) {
        BlockPos pos = spot(helper).above();
        Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, skeleton, MobSpawnType.SPAWNER);
        helper.assertTrue(skeleton.isSpawnCancelled(), "the skeleton was not cancelled");
        helper.assertTrue(zombiesAround(helper, pos).isEmpty(), "a zombie was created in mid-air");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void aSkeletonInWaterIsCancelledWithoutAZombie(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        helper.setBlock(1, 1, 1, Blocks.WATER);
        helper.setBlock(1, 2, 1, Blocks.WATER);
        Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, skeleton, MobSpawnType.SPAWNER);
        helper.assertTrue(skeleton.isSpawnCancelled(), "the skeleton was not cancelled");
        helper.assertTrue(zombiesAround(helper, pos).isEmpty(), "a zombie was created in water");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void aNaturalSpawnThatSlippedThroughIsCancelledWithoutAZombie(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, skeleton, MobSpawnType.NATURAL);
        helper.assertTrue(skeleton.isSpawnCancelled(), "the natural skeleton was not cancelled");
        helper.assertTrue(zombiesAround(helper, pos).isEmpty(), "a natural cancel also created a zombie (the list already provides zombies)");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void eventZombieAndTrialSpawnerSpawnsAreNotTouched(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Mob raider = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, raider, MobSpawnType.EVENT);
        helper.assertFalse(raider.isSpawnCancelled(), "an EVENT (raid or siege) spawn was cancelled");
        Mob trial = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, trial, MobSpawnType.TRIAL_SPAWNER);
        helper.assertFalse(trial.isSpawnCancelled(), "a TRIAL_SPAWNER spawn was cancelled (it is off by default)");
        Mob zombie = mobAt(helper, EntityType.ZOMBIE, pos);
        finalizeSpawn(helper, zombie, MobSpawnType.SPAWNER);
        helper.assertFalse(zombie.isSpawnCancelled(), "a zombie spawn was cancelled");
        Mob spawnEgg = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, spawnEgg, MobSpawnType.SPAWN_EGG);
        helper.assertFalse(spawnEgg.isSpawnCancelled(), "a spawn egg spawn was cancelled");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void patrolJockeyAndReinforcementSpawnsBecomeZombiesOfTheSameType(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        for (MobSpawnType type : List.of(MobSpawnType.PATROL, MobSpawnType.JOCKEY, MobSpawnType.REINFORCEMENT)) {
            Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
            finalizeSpawn(helper, skeleton, type);
            helper.assertTrue(skeleton.isSpawnCancelled(), "the " + type + " skeleton was not cancelled");
            List<Zombie> zombies = zombiesAround(helper, pos);
            helper.assertTrue(zombies.size() == 1, type + ": expected one replacement zombie, found " + zombies.size());
            helper.assertTrue(zombies.get(0).getSpawnType() == type, type + ": the zombie has spawn type " + zombies.get(0).getSpawnType());
            zombies.get(0).discard(); // or it would stand in the way of the next one
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void theReplacementZombieKeepsThePersistenceOfTheOriginal(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        for (boolean persistent : new boolean[] {true, false}) {
            Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
            if (persistent) {
                skeleton.setPersistenceRequired();
            }
            finalizeSpawn(helper, skeleton, MobSpawnType.SPAWNER);
            List<Zombie> zombies = zombiesAround(helper, pos);
            helper.assertTrue(zombies.size() == 1, "expected one replacement zombie, found " + zombies.size());
            helper.assertTrue(zombies.get(0).isPersistenceRequired() == persistent,
                "the original " + (persistent ? "was" : "was not") + " persistent, the zombie is " + zombies.get(0).isPersistenceRequired());
            zombies.get(0).discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void zombieWitherAndDragonAreNeverReplaced(GameTestHelper helper) {
        for (List<String> entries : List.of(List.of("*"),
                List.of("minecraft:zombie", "minecraft:wither", "minecraft:ender_dragon", "minecraft:husk"))) {
            Set<EntityType<?>> types = ZombiesOnlySpawns.resolveReplaced(entries, List.of());
            helper.assertTrue(types.contains(EntityType.HUSK), "control: the husk is missing for " + entries);
            for (EntityType<?> kept : List.of(EntityType.ZOMBIE, EntityType.WITHER, EntityType.ENDER_DRAGON)) {
                helper.assertFalse(types.contains(kept), kept + " would be replaced with " + entries);
            }
        }
        helper.succeed();
    }

    /** A #tag entry asks the game's own tags (vanilla's skeletons tag also holds the skeleton horse, which is not a monster). */
    @GameTest(template = EMPTY, batch = ON)
    public static void aTagEntrySelectsTheMonstersInTheTag(GameTestHelper helper) {
        Set<EntityType<?>> types = ZombiesOnlySpawns.resolveReplaced(List.of("#minecraft:skeletons"), List.of());
        Set<EntityType<?>> expected = Set.of(EntityType.SKELETON, EntityType.STRAY, EntityType.WITHER_SKELETON, EntityType.BOGGED);
        helper.assertTrue(types.equals(expected), "#minecraft:skeletons resolved to " + types);
        helper.succeed();
    }

    // ---- the spawner cap ----
    // The nearby zombies stand around the spot, not on it: a zombie on the spot would block the replacement through
    // the collision check and the cap would not be what is tested. Each test has its own batch because zombies of a
    // neighbouring structure could fall inside the 4-block range.

    private static void surroundWithZombies(GameTestHelper helper, int count) {
        int[][] around = {{0, 0}, {1, 0}, {2, 0}, {0, 2}, {1, 2}, {2, 2}};
        for (int i = 0; i < count; i++) {
            Zombie z = mobAt(helper, EntityType.ZOMBIE, helper.absolutePos(new BlockPos(around[i][0], 1, around[i][1])));
            z.setNoAi(true);
            z.setPersistenceRequired();
            helper.getLevel().addFreshEntity(z);
        }
    }

    @GameTest(template = EMPTY, batch = CAP)
    public static void aSpawnerWithSixZombiesNearbyCancelsWithoutAddingAnother(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        surroundWithZombies(helper, 6);
        Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, skeleton, MobSpawnType.SPAWNER);
        helper.assertTrue(skeleton.isSpawnCancelled(), "the skeleton was not cancelled");
        int count = zombiesAround(helper, pos).size();
        helper.assertTrue(count == 6, "the cap did not hold: " + count + " zombies");
        helper.succeed();
    }

    /** Control for the cap: one below the limit still gets its replacement, so the cap test above is not blocked by something else. */
    @GameTest(template = EMPTY, batch = CAP_EDGE)
    public static void aSpawnerWithFiveZombiesNearbyStillGetsItsReplacement(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        surroundWithZombies(helper, 5);
        Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, skeleton, MobSpawnType.SPAWNER);
        int count = zombiesAround(helper, pos).size();
        helper.assertTrue(count == 6, "expected the sixth zombie, found " + count);
        helper.succeed();
    }

    // ---- controls for the other spawns ----

    @GameTest(template = EMPTY, batch = OFF)
    public static void offLeavesASpawnerSkeletonAlone(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, skeleton, MobSpawnType.SPAWNER);
        helper.assertFalse(skeleton.isSpawnCancelled(), "the module is off but the skeleton was cancelled");
        helper.assertTrue(zombiesAround(helper, pos).isEmpty(), "the module is off but a zombie appeared");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = DIM_OFF)
    public static void aDisabledDimensionLeavesASpawnerSkeletonAlone(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Mob skeleton = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, skeleton, MobSpawnType.SPAWNER);
        helper.assertFalse(skeleton.isSpawnCancelled(), "the overworld is disabled but the skeleton was cancelled");
        helper.succeed();
    }

    // ---- end to end: the real NaturalSpawner at midnight ----

    private static void midnight(ServerLevel level) {
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(18000);
        level.setWeatherParameters(24000, 0, false, false);
    }

    /**
     * Runs NaturalSpawner.spawnCategoryForPosition many times on a stone platform in the sky, with a (mock) player 40
     * blocks away (the spawner needs a player and only spawns farther than 24 blocks from it), and returns what was
     * spawned. The platform is high above the test grid on purpose: the framework's beacons light every test spot, and
     * the overworld allows monsters only where block light is 0 (found with a diagnostic: with the spot near the
     * beacons not even the module-off control spawned anything).
     */
    @SuppressWarnings("removal")
    private static List<Mob> naturalMonsterSpawns(GameTestHelper helper, int attempts) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(1, 80, 1));
        int radius = 12;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                level.setBlock(base.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel(); // already added to the level by the helper
        player.teleportTo(base.getX() + 40.5, base.getY(), base.getZ() + 0.5);
        List<Mob> spawned = new ArrayList<>();
        try {
            for (int i = 0; i < attempts; i++) {
                net.minecraft.world.level.NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER, level, level.getChunk(base), base,
                    (type, pos, chunk) -> true, (mob, chunk) -> spawned.add(mob));
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
            spawned.forEach(m -> m.discard());
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    level.setBlock(base.offset(x, -1, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        return spawned;
    }

    private static String kinds(List<Mob> mobs) {
        return mobs.stream().map(m -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString()).distinct().collect(Collectors.joining(", "));
    }

    @GameTest(template = EMPTY, batch = E2E_OFF, timeoutTicks = 100)
    public static void endToEndControlWithTheModuleOffOtherMonstersSpawn(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            List<Mob> spawned = naturalMonsterSpawns(helper, 400);
            helper.assertTrue(spawned.stream().anyMatch(m -> m.getType() != EntityType.ZOMBIE),
                "control: with the module off only zombies (or nothing) spawned, so the end-to-end setup proves nothing: " + kinds(spawned));
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = E2E_ON, timeoutTicks = 100)
    public static void endToEndOnlyZombiesSpawnNaturally(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            List<Mob> spawned = naturalMonsterSpawns(helper, 400);
            helper.assertTrue(!spawned.isEmpty(), "no natural spawn at all: a natural zombie never spawns with the rewritten list");
            helper.assertTrue(spawned.stream().allMatch(m -> m.getType() == EntityType.ZOMBIE), "something other than a zombie spawned: " + kinds(spawned));
            helper.succeed();
        });
    }

    // ---- a real spawner block ----

    /**
     * Places a real skeleton spawner on the sky platform, ticks it 600 times with a mock player nearby and returns the
     * mobs found around it (skeletons and zombies). Delays are 1-2 ticks so many attempts fit in one test.
     */
    @SuppressWarnings("removal")
    private static List<Mob> tickSkeletonSpawner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(1, 80, 1));
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                level.setBlock(base.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        BlockPos spawnerPos = base.above(); // the spawner block sits one above the platform; mobs appear around it
        level.setBlock(spawnerPos, Blocks.SPAWNER.defaultBlockState(), 3);
        net.minecraft.world.level.block.entity.SpawnerBlockEntity spawner =
            (net.minecraft.world.level.block.entity.SpawnerBlockEntity) level.getBlockEntity(spawnerPos);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putShort("MinSpawnDelay", (short) 1);
        tag.putShort("MaxSpawnDelay", (short) 2);
        tag.putShort("SpawnCount", (short) 4);
        tag.putShort("MaxNearbyEntities", (short) 6);
        tag.putShort("RequiredPlayerRange", (short) 16);
        tag.putShort("SpawnRange", (short) 4);
        tag.putShort("Delay", (short) 0);
        net.minecraft.nbt.CompoundTag entity = new net.minecraft.nbt.CompoundTag();
        entity.putString("id", "minecraft:skeleton");
        net.minecraft.nbt.CompoundTag spawnData = new net.minecraft.nbt.CompoundTag();
        spawnData.put("entity", entity);
        tag.put("SpawnData", spawnData);
        spawner.getSpawner().load(level, spawnerPos, tag);

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 8.5);
        List<Mob> found = new ArrayList<>();
        try {
            for (int i = 0; i < 600; i++) {
                spawner.getSpawner().serverTick(level, spawnerPos);
            }
            found.addAll(level.getEntitiesOfClass(Mob.class, new AABB(spawnerPos).inflate(5.0), m -> m.getType() == EntityType.SKELETON || m.getType() == EntityType.ZOMBIE));
        } finally {
            level.getServer().getPlayerList().remove(player);
            // read the types before discarding
            found = new ArrayList<>(found);
            found.forEach(m -> m.discard());
            level.setBlock(spawnerPos, Blocks.AIR.defaultBlockState(), 3);
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    level.setBlock(base.offset(x, -1, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        return found;
    }

    @GameTest(template = EMPTY, batch = SPAWNER_OFF, timeoutTicks = 100)
    public static void spawnerBlockControlWithTheModuleOffSkeletonsSpawn(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            List<Mob> found = tickSkeletonSpawner(helper);
            helper.assertTrue(found.stream().anyMatch(m -> m.getType() == EntityType.SKELETON),
                "control: with the module off the spawner produced no skeleton, so the spawner setup proves nothing (found " + found.size() + " mobs)");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = SPAWNER_ON, timeoutTicks = 100)
    public static void spawnerBlockProducesBetweenOneAndSixZombiesAndNoSkeleton(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            List<Mob> found = tickSkeletonSpawner(helper);
            long skeletons = found.stream().filter(m -> m.getType() == EntityType.SKELETON).count();
            long zombies = found.stream().filter(m -> m.getType() == EntityType.ZOMBIE).count();
            helper.assertTrue(skeletons == 0, "the spawner still produced " + skeletons + " skeletons");
            helper.assertTrue(zombies >= 1, "the spawner produced no zombie after 600 ticks");
            helper.assertTrue(zombies <= 6, "the spawner limit did not hold: " + zombies + " zombies");
            helper.succeed();
        });
    }

    // ---- 3. phantoms ----

    @SuppressWarnings("removal")
    private static PlayerSpawnPhantomsEvent.Result phantomResult(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        PlayerSpawnPhantomsEvent event = new PlayerSpawnPhantomsEvent(player, 1);
        NeoForge.EVENT_BUS.post(event);
        helper.getLevel().getServer().getPlayerList().remove(player);
        return event.getResult();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void phantomSpawnAttemptsAreDenied(GameTestHelper helper) {
        helper.assertTrue(phantomResult(helper) == PlayerSpawnPhantomsEvent.Result.DENY, "phantoms were not denied");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALLOW_CREEPER)
    public static void phantomsStayDeniedWhileOnlyACreeperIsAllowed(GameTestHelper helper) {
        helper.assertTrue(phantomResult(helper) == PlayerSpawnPhantomsEvent.Result.DENY, "phantoms were not denied");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = OFF)
    public static void offLeavesPhantomsAlone(GameTestHelper helper) {
        helper.assertTrue(phantomResult(helper) == PlayerSpawnPhantomsEvent.Result.DEFAULT, "the module is off but phantoms were touched");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = DIM_OFF)
    public static void aDisabledDimensionLeavesPhantomsAlone(GameTestHelper helper) {
        helper.assertTrue(phantomResult(helper) == PlayerSpawnPhantomsEvent.Result.DEFAULT, "the overworld is disabled but phantoms were touched");
        helper.succeed();
    }

    // ---- jockeys: a cancelled rider must not stay on its mount ----

    /** Rolls striders until one takes the piglin jockey branch, which is the only one that saddles it (1 in 30). */
    private static Strider piglinJockeyStrider(GameTestHelper helper, BlockPos pos) {
        for (int i = 0; i < 3000; i++) {
            Strider strider = mobAt(helper, EntityType.STRIDER, pos);
            finalizeSpawn(helper, strider, MobSpawnType.NATURAL);
            if (strider.isSaddled()) {
                return strider;
            }
            strider.getPassengers().forEach(Entity::discard);
        }
        throw new GameTestAssertException("setup: no piglin jockey strider rolled in 3000 tries");
    }

    private static void discardZombies(GameTestHelper helper, BlockPos pos) {
        zombiesAround(helper, pos).forEach(Entity::discard);
    }

    @GameTest(template = EMPTY, batch = FIT_ON)
    public static void aCancelledStriderRiderIsNotMounted(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Strider strider = piglinJockeyStrider(helper, pos);
        discardZombies(helper, pos); // on a stone floor the cancelled rider is replaced by a zombie standing on its own
        helper.assertTrue(strider.getPassengers().isEmpty(), "the cancelled rider is still mounted: " + strider.getPassengers());
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = FIT_OFF)
    public static void offAStriderKeepsItsRider(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Strider strider = piglinJockeyStrider(helper, pos);
        helper.assertTrue(strider.getFirstPassenger() instanceof ZombifiedPiglin, "module off, yet the rider is gone: " + strider.getPassengers());
        strider.getPassengers().forEach(Entity::discard);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = FIT_ALLOW_PIGLIN)
    public static void anAllowedRiderStaysOnItsStrider(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Strider strider = piglinJockeyStrider(helper, pos);
        helper.assertTrue(strider.getFirstPassenger() instanceof ZombifiedPiglin, "an allowed rider was not mounted: " + strider.getPassengers());
        strider.getPassengers().forEach(Entity::discard);
        helper.succeed();
    }

    /** The spider jockey gets the spider's spawn type, so the rider of a natural spider is a cancelled NATURAL spawn. */
    @GameTest(template = EMPTY, batch = FIT_ON)
    public static void aCancelledNaturalRiderCannotMount(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        Spider spider = mobAt(helper, EntityType.SPIDER, pos);
        Skeleton skeleton = mobAt(helper, EntityType.SKELETON, pos);
        finalizeSpawn(helper, skeleton, MobSpawnType.NATURAL);
        helper.assertTrue(skeleton.isSpawnCancelled(), "setup: the natural skeleton was not cancelled");
        helper.assertFalse(skeleton.startRiding(spider), "a cancelled skeleton mounted the spider");
        helper.assertTrue(spider.getPassengers().isEmpty(), "the spider has a passenger: " + spider.getPassengers());
        helper.succeed();
    }

    // ---- tight spaces: a zombie is taller than the mob it replaces ----

    @GameTest(template = EMPTY, batch = FIT_ON)
    public static void noZombieInASpaceOneBlockHigh(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        helper.setBlock(1, 2, 1, Blocks.STONE);
        finalizeSpawn(helper, mobAt(helper, EntityType.CAVE_SPIDER, pos), MobSpawnType.SPAWNER);
        helper.assertTrue(zombiesAround(helper, pos).isEmpty(), "a zombie was put inside the ceiling");
        helper.setBlock(1, 2, 1, Blocks.AIR); // the control: the same call with room for a zombie
        finalizeSpawn(helper, mobAt(helper, EntityType.CAVE_SPIDER, pos), MobSpawnType.SPAWNER);
        helper.assertTrue(zombiesAround(helper, pos).size() == 1, "with two blocks of room no zombie replaced the cave spider");
        discardZombies(helper, pos);
        helper.succeed();
    }

    // ---- nether portals: the replacement must not be sent through ----

    @GameTest(template = ARENA, batch = FIT_ON, timeoutTicks = 100)
    public static void aPortalZombieStaysInItsDimension(GameTestHelper helper) {
        for (int x = 2; x <= 5; x++) {
            for (int y = 0; y <= 4; y++) {
                if (x == 2 || x == 5 || y == 0 || y == 4) {
                    helper.setBlock(x, y, 4, Blocks.OBSIDIAN);
                }
            }
        }
        ServerLevel level = helper.getLevel();
        for (int x = 3; x <= 4; x++) {
            for (int y = 1; y <= 3; y++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, y, 4)),
                    Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X), 18);
            }
        }
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 4));
        // the call NetherPortalBlock#randomTick makes; it sets the cooldown only on the mob it gets back
        EntityType.ZOMBIFIED_PIGLIN.spawn(level, pos, MobSpawnType.STRUCTURE);
        List<Zombie> zombies = zombiesAround(helper, pos);
        helper.assertTrue(zombies.size() == 1, "setup: expected one replacement zombie in the portal, found " + zombies.size());
        Zombie zombie = zombies.get(0);
        helper.runAtTickTime(40, () -> {
            helper.assertFalse(zombie.isRemoved(), "the zombie left through the portal: " + zombie.getRemovalReason());
            zombie.discard();
            helper.succeed();
        });
    }

    private ZombiesOnlySpawnsGameTests() {}
}
