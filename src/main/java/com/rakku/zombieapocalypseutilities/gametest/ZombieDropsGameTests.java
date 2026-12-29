package com.rakku.zombieapocalypseutilities.gametest;

import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.drops.ZombieDrops;
import com.rakku.zombieapocalypseutilities.spawn.ZombiesOnlySpawns;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Module E GameTests. They roll the REAL zombie loot table, fetched through the server's reloadable registries, because
 * only a table loaded that way carries the id that the global loot modifier matches: a table built inside a test would
 * never trigger the modifier and the tests would prove nothing. The simulation uses one seeded {@link RandomSource}, so
 * the recorded numbers are reproducible. Every state has its own batch (the state is static); the
 * controls are the batches where the same rolls must give no extras, and every "no extras" test also checks that the
 * vanilla rotten flesh still drops, so an empty result cannot come from a table that did not run at all.
 */
@GameTestHolder(ZombieApocalypseUtilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZombieDropsGameTests {
    private static final String EMPTY = "empty";
    private static final String ON = "zdropOn";
    private static final String NO_SKELETON = "zdropNoSkeleton";
    private static final String OFF = "zdropOff";
    private static final String B_OFF = "zdropBOff";
    private static final String ALLOW_CREEPER = "zdropAllowCreeper";
    private static final String NO_DIMENSIONS = "zdropNoDimensions";
    private static final String B_DIM_OFF = "zdropBDimensionOff";
    /** Every vanilla source, all three dimensions: the areas of stage 4b. */
    private static final String ALL = "zdropAll";
    private static final String ALL_OVERWORLD_ONLY = "zdropAllOverworldOnly";

    private static final int ROLLS = 20_000;
    private static final long SEED = 20261208L;
    /** The Overworld share of the skeleton, creeper and spider (100 of 515) and of the enderman (10 of 515). */
    private static final double SHARE = 100.0 / 515.0;
    private static final double ENDERMAN_SHARE = 10.0 / 515.0;
    private static final ResourceLocation OVERWORLD = ResourceLocation.withDefaultNamespace("overworld");

    // ---- state helpers ----

    private static Set<MobSpawnType> defaultTypes() {
        return ZauConfig.DEFAULT_REPLACE_SPAWN_TYPES.stream().map(MobSpawnType::valueOf).collect(Collectors.toSet());
    }

    private static void publishB(boolean enabled, Set<ResourceLocation> disabledDimensions, List<String> allowed) {
        ZombiesOnlySpawns.publish(enabled, ZombiesOnlySpawns.resolveReplaced(ZauConfig.DEFAULT_REPLACED_MOBS, allowed),
            disabledDimensions, defaultTypes(), false);
    }

    private static void publishE(boolean enabled, List<String> sources, List<String> dimensions) {
        Set<ResourceLocation> dims = new HashSet<>();
        dimensions.forEach(d -> dims.add(ResourceLocation.parse(d)));
        ZombieDrops.publish(enabled, ZombieDrops.resolveSources(sources), dims, false);
    }

    private static void defaults() {
        publishB(true, Set.of(), List.of());
        publishE(true, ZauConfig.DEFAULT_DROP_SOURCES, ZauConfig.DEFAULT_DROP_DIMENSIONS);
    }

    private static void restore() {
        ZombiesOnlySpawns.rebuild();
        ZombieDrops.rebuild();
    }

    @BeforeBatch(batch = ON) public static void beforeOn(ServerLevel l) { defaults(); }
    @AfterBatch(batch = ON) public static void afterOn(ServerLevel l) { restore(); }
    @BeforeBatch(batch = NO_SKELETON) public static void beforeNoSkeleton(ServerLevel l) {
        publishB(true, Set.of(), List.of());
        publishE(true, List.of("minecraft:creeper", "minecraft:spider", "minecraft:enderman"), ZauConfig.DEFAULT_DROP_DIMENSIONS);
    }
    @AfterBatch(batch = NO_SKELETON) public static void afterNoSkeleton(ServerLevel l) { restore(); }
    @BeforeBatch(batch = OFF) public static void beforeOff(ServerLevel l) {
        publishB(true, Set.of(), List.of());
        publishE(false, ZauConfig.DEFAULT_DROP_SOURCES, ZauConfig.DEFAULT_DROP_DIMENSIONS);
    }
    @AfterBatch(batch = OFF) public static void afterOff(ServerLevel l) { restore(); }
    @BeforeBatch(batch = B_OFF) public static void beforeBOff(ServerLevel l) {
        publishB(false, Set.of(), List.of());
        publishE(true, ZauConfig.DEFAULT_DROP_SOURCES, ZauConfig.DEFAULT_DROP_DIMENSIONS);
    }
    @AfterBatch(batch = B_OFF) public static void afterBOff(ServerLevel l) { restore(); }
    @BeforeBatch(batch = ALLOW_CREEPER) public static void beforeAllowCreeper(ServerLevel l) {
        publishB(true, Set.of(), List.of("minecraft:creeper"));
        publishE(true, ZauConfig.DEFAULT_DROP_SOURCES, ZauConfig.DEFAULT_DROP_DIMENSIONS);
    }
    @AfterBatch(batch = ALLOW_CREEPER) public static void afterAllowCreeper(ServerLevel l) { restore(); }
    @BeforeBatch(batch = NO_DIMENSIONS) public static void beforeNoDimensions(ServerLevel l) {
        publishB(true, Set.of(), List.of());
        publishE(true, ZauConfig.DEFAULT_DROP_SOURCES, List.of());
    }
    @AfterBatch(batch = NO_DIMENSIONS) public static void afterNoDimensions(ServerLevel l) { restore(); }
    @BeforeBatch(batch = B_DIM_OFF) public static void beforeBDimOff(ServerLevel l) {
        publishB(true, Set.of(OVERWORLD), List.of());
        publishE(true, ZauConfig.DEFAULT_DROP_SOURCES, ZauConfig.DEFAULT_DROP_DIMENSIONS);
    }
    @AfterBatch(batch = B_DIM_OFF) public static void afterBDimOff(ServerLevel l) { restore(); }

    @BeforeBatch(batch = ALL) public static void beforeAll(ServerLevel l) {
        publishB(true, Set.of(), List.of());
        publishE(true, List.of("minecraft:*"), List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"));
    }
    @AfterBatch(batch = ALL) public static void afterAll(ServerLevel l) { restore(); }
    @BeforeBatch(batch = ALL_OVERWORLD_ONLY) public static void beforeAllOverworldOnly(ServerLevel l) {
        publishB(true, Set.of(), List.of());
        publishE(true, List.of("minecraft:*"), List.of("minecraft:overworld"));
    }
    @AfterBatch(batch = ALL_OVERWORLD_ONLY) public static void afterAllOverworldOnly(ServerLevel l) { restore(); }

    // ---- rolling the real zombie table ----

    private static LootTable zombieTable(ServerLevel level) {
        return level.getServer().reloadableRegistries().getLootTable(EntityType.ZOMBIE.getDefaultLootTable());
    }

    /** Parameters of a zombie death; {@code killer} null means a death that no player caused. */
    private static LootParams params(ServerLevel level, Zombie zombie, ServerPlayer killer) {
        LootParams.Builder b = new LootParams.Builder(level)
            .withParameter(LootContextParams.THIS_ENTITY, zombie)
            .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(zombie.blockPosition()))
            .withParameter(LootContextParams.DAMAGE_SOURCE,
                killer == null ? level.damageSources().generic() : level.damageSources().playerAttack(killer));
        if (killer != null) {
            b.withOptionalParameter(LootContextParams.ATTACKING_ENTITY, killer)
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, killer)
                .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer);
        }
        return b.create(LootContextParamSets.ENTITY);
    }

    private static Zombie zombieAt(ServerLevel level, BlockPos pos) {
        Zombie zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(Vec3.atBottomCenterOf(pos));
        return zombie;
    }

    /** Rolls the zombie table {@code rolls} times and adds up the items. */
    private static Map<Item, Integer> roll(ServerLevel level, Zombie zombie, ServerPlayer killer, int rolls) {
        LootTable table = zombieTable(level);
        RandomSource random = RandomSource.create(SEED);
        Map<Item, Integer> totals = new HashMap<>();
        for (int i = 0; i < rolls; i++) {
            for (ItemStack stack : table.getRandomItems(params(level, zombie, killer), random)) {
                totals.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return totals;
    }

    @SuppressWarnings("removal")
    private static ServerPlayer mockPlayer(GameTestHelper helper) {
        return helper.makeMockServerPlayerInLevel();
    }

    private static void removePlayer(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static int count(Map<Item, Integer> totals, Item item) {
        return totals.getOrDefault(item, 0);
    }

    private static String describe(Map<Item, Integer> totals) {
        return "bone " + count(totals, Items.BONE) + ", gunpowder " + count(totals, Items.GUNPOWDER) + ", string " + count(totals, Items.STRING)
            + ", spider eye " + count(totals, Items.SPIDER_EYE) + ", ender pearl " + count(totals, Items.ENDER_PEARL)
            + ", rotten flesh " + count(totals, Items.ROTTEN_FLESH);
    }

    private static void assertNear(GameTestHelper helper, String what, int observed, double expected, double tolerance) {
        helper.assertTrue(Math.abs(observed - expected) <= expected * tolerance,
            what + ": " + observed + " but expected about " + Math.round(expected) + " (+-" + Math.round(tolerance * 100) + "%)");
    }

    private static void assertVanillaStillDrops(GameTestHelper helper, Map<Item, Integer> totals) {
        helper.assertTrue(count(totals, Items.ROTTEN_FLESH) > ROLLS / 2,
            "the vanilla rotten flesh did not drop, so the table did not run: " + describe(totals));
    }

    private static void assertNoExtras(GameTestHelper helper, Map<Item, Integer> totals) {
        helper.assertTrue(count(totals, Items.BONE) + count(totals, Items.GUNPOWDER) + count(totals, Items.STRING)
            + count(totals, Items.SPIDER_EYE) + count(totals, Items.ENDER_PEARL) == 0, "extra drops appeared: " + describe(totals));
    }

    // ---- module on: the numbers ----

    @GameTest(template = EMPTY, batch = ON)
    public static void theDropsMatchTheSpawnSharesOverTwentyThousandKills(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        try {
            Map<Item, Integer> totals = roll(helper.getLevel(), zombieAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))), player, ROLLS);
            System.out.println("ZDROP-SIM " + ROLLS + " kills, seed " + SEED + ": " + describe(totals));
            // uniform 0-2 has mean 1; the spider eye count -1..1 gives an item only on +1 (one third of the rolls)
            assertNear(helper, "bone", count(totals, Items.BONE), ROLLS * SHARE, 0.06);
            assertNear(helper, "gunpowder", count(totals, Items.GUNPOWDER), ROLLS * SHARE, 0.06);
            assertNear(helper, "string", count(totals, Items.STRING), ROLLS * SHARE, 0.06);
            assertNear(helper, "spider eye", count(totals, Items.SPIDER_EYE), ROLLS * SHARE / 3.0, 0.10);
            assertNear(helper, "ender pearl", count(totals, Items.ENDER_PEARL), ROLLS * ENDERMAN_SHARE * 0.5, 0.25);
            assertVanillaStillDrops(helper, totals);
            // the music disc pool of the creeper and the arrow pool of the skeleton are not part of the extras
            helper.assertTrue(count(totals, Items.ARROW) == 0, "arrows dropped: the skeleton must give only bones");
        } finally {
            removePlayer(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void aDeathNoPlayerCausedGivesNoSpiderEyeButStillGivesString(GameTestHelper helper) {
        Map<Item, Integer> totals = roll(helper.getLevel(), zombieAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))), null, 5_000);
        helper.assertTrue(count(totals, Items.SPIDER_EYE) == 0, "a spider eye dropped without a player kill: " + describe(totals));
        helper.assertTrue(count(totals, Items.STRING) > 0, "no string dropped, so the module did not run: " + describe(totals));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void lootingRaisesTheExtraDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = mockPlayer(helper);
        try {
            Zombie zombie = zombieAt(level, helper.absolutePos(new BlockPos(1, 2, 1)));
            int plain = count(roll(level, zombie, player, 5_000), Items.BONE);
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            sword.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            int looted = count(roll(level, zombie, player, 5_000), Items.BONE);
            System.out.println("ZDROP-LOOTING bones without " + plain + ", with Looting III " + looted);
            helper.assertTrue(plain > 0 && looted > plain * 3 / 2, "Looting III did not raise the bones enough: " + plain + " -> " + looted);
        } finally {
            removePlayer(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void aZombieFromASpawnerGivesTheExtrasToo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        Zombie zombie = zombieAt(level, pos);
        EventHooks.finalizeMobSpawn(zombie, level, level.getCurrentDifficultyAt(pos), MobSpawnType.SPAWNER, null);
        helper.assertTrue(zombie.getSpawnType() == MobSpawnType.SPAWNER, "the test zombie is not a spawner zombie");
        ServerPlayer player = mockPlayer(helper);
        try {
            Map<Item, Integer> totals = roll(level, zombie, player, 5_000);
            helper.assertTrue(count(totals, Items.BONE) > 0 && count(totals, Items.GUNPOWDER) > 0 && count(totals, Items.STRING) > 0,
                "a spawner zombie gave no extras: " + describe(totals));
        } finally {
            removePlayer(helper, player);
        }
        helper.succeed();
    }

    /**
     * The defaults: the Nether is on, with blaze rods and wither skeleton skulls inside a fortress, so a
     * new world can be finished. The bones and pearls of the older sources come with it; the other Nether mobs stay off, and so
     * does the End.
     */
    @GameTest(template = EMPTY, batch = ON, timeoutTicks = 400)
    public static void theDefaultsGiveBlazeRodsAndSkullsInsideAFortress(GameTestHelper helper) {
        ServerLevel nether = dimension(helper, Level.NETHER);
        BlockPos inPiece = addStructure(nether, "fortress", new BlockPos(9000, 70, 9000)).getPieces().get(0).getBoundingBox().getCenter();
        setBiome(nether, inPiece, "minecraft:basalt_deltas");
        Map<Item, Integer> fortress = rollIn(helper, nether, inPiece, ROLLS);
        System.out.println("ZDROP-DEFAULT fortress, " + ROLLS + " kills: blaze rod " + count(fortress, Items.BLAZE_ROD) + ", skull "
            + count(fortress, Items.WITHER_SKELETON_SKULL) + ", bone " + count(fortress, Items.BONE));
        assertNear(helper, "blaze rods", count(fortress, Items.BLAZE_ROD), ROLLS * (10.0 / 28.0) * 0.5, 0.08);
        assertNear(helper, "wither skeleton skulls", count(fortress, Items.WITHER_SKELETON_SKULL), ROLLS * (8.0 / 28.0) * 0.025, 0.35);
        helper.assertTrue(total(fortress, Items.MAGMA_CREAM, Items.GOLD_NUGGET, Items.GOLD_INGOT) == 0,
            "mobs that are not sources dropped in the fortress: " + describe(fortress));
        Map<Item, Integer> warped = rollIn(helper, nether, netherSpot(helper, 5, "minecraft:warped_forest"), 3_000);
        helper.assertTrue(count(warped, Items.ENDER_PEARL) > 0, "no ender pearls in the warped forest: " + describe(warped));
        Map<Item, Integer> end = rollIn(helper, dimension(helper, Level.END), new BlockPos(2000, 70, 2128), 3_000);
        helper.assertTrue(count(end, Items.ENDER_PEARL) == 0, "the End is not a default dimension but gave pearls: " + describe(end));
        helper.succeed();
    }

    /** Kills zombies one by one with the mock player (the real death path, not a loot roll) and adds up the dropped items. */
    private static Map<Item, Integer> killZombies(GameTestHelper helper, int kills) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer player = mockPlayer(helper);
        Map<Item, Integer> totals = new HashMap<>();
        try {
            for (int i = 0; i < kills; i++) {
                Zombie zombie = zombieAt(level, pos);
                level.addFreshEntity(zombie);
                zombie.hurt(level.damageSources().playerAttack(player), 1000.0F);
            }
            AABB box = new AABB(pos).inflate(6.0);
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
                totals.merge(item.getItem().getItem(), item.getItem().getCount(), Integer::sum);
                item.discard();
            }
        } finally {
            removePlayer(helper, player);
        }
        return totals;
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void killingZombiesDropsTheExtrasEndToEnd(GameTestHelper helper) {
        Map<Item, Integer> totals = killZombies(helper, 400);
        System.out.println("ZDROP-E2E 400 real kills: " + describe(totals));
        helper.assertTrue(count(totals, Items.ROTTEN_FLESH) > 0, "no rotten flesh dropped, so the kills did not drop loot: " + describe(totals));
        helper.assertTrue(count(totals, Items.BONE) + count(totals, Items.GUNPOWDER) + count(totals, Items.STRING) > 0,
            "400 real zombie kills gave no extra drop: " + describe(totals));
        helper.succeed();
    }

    // ---- stage 4b: biomes, dimensions, structures ----

    /** Sets the biome around {@code pos} with /fillbiome and checks that it took, so a biome test cannot pass on the wrong biome. */
    private static void setBiome(ServerLevel level, BlockPos pos, String biome) {
        for (int cx = (pos.getX() - 4) >> 4; cx <= (pos.getX() + 4) >> 4; cx++) { // /fillbiome refuses chunks that are not loaded
            for (int cz = (pos.getZ() - 4) >> 4; cz <= (pos.getZ() + 4) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level).withPermission(4).withSuppressedOutput();
        level.getServer().getCommands().performPrefixedCommand(source, "fillbiome " + (pos.getX() - 4) + " " + (pos.getY() - 4) + " " + (pos.getZ() - 4)
            + " " + (pos.getX() + 4) + " " + (pos.getY() + 4) + " " + (pos.getZ() + 4) + " " + biome);
        var key = net.minecraft.resources.ResourceKey.create(Registries.BIOME, ResourceLocation.parse(biome));
        if (!level.getBiome(pos).is(key)) {
            throw new IllegalStateException("could not set the biome " + biome + " at " + pos);
        }
    }

    private static Map<Item, Integer> rollIn(GameTestHelper helper, ServerLevel level, BlockPos pos, int rolls) {
        ServerPlayer player = mockPlayer(helper);
        try {
            return roll(level, zombieAt(level, pos), player, rolls);
        } finally {
            removePlayer(helper, player);
        }
    }

    private static BlockPos overworldSpot(GameTestHelper helper, String biome) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        setBiome(helper.getLevel(), pos, biome);
        return pos;
    }

    private static ServerLevel dimension(GameTestHelper helper, net.minecraft.resources.ResourceKey<Level> key) {
        ServerLevel level = helper.getLevel().getServer().getLevel(key);
        if (level == null) {
            throw new IllegalStateException("the level " + key.location() + " is not loaded in the GameTest server");
        }
        return level;
    }

    private static BlockPos netherSpot(GameTestHelper helper, int slot, String biome) {
        BlockPos pos = new BlockPos(2000 + slot * 64, 70, 2000);
        setBiome(dimension(helper, Level.NETHER), pos, biome);
        return pos;
    }

    private static int total(Map<Item, Integer> totals, Item... items) {
        int sum = 0;
        for (Item item : items) {
            sum += count(totals, item);
        }
        return sum;
    }

    @GameTest(template = EMPTY, batch = ALL)
    public static void slimeFamilyDropsFourPointThreeSlimeballsPerReplacedSlime(GameTestHelper helper) {
        BlockPos pos = overworldSpot(helper, "minecraft:plains");
        Map<Item, Integer> totals = rollIn(helper, helper.getLevel(), pos, ROLLS);
        System.out.println("ZDROP-SLIME plains " + ROLLS + " kills: slime ball " + count(totals, Items.SLIME_BALL));
        // the share 100/515 times 13/3 slimeballs for a whole slime family (1, 2-4 or 2-4 x 2-4 size-1 slimes, each 0-2)
        assertNear(helper, "slime ball", count(totals, Items.SLIME_BALL), ROLLS * SHARE * 13.0 / 3.0, 0.08);
        // a plains list has no stray, bogged, drowned or hoglin: their drops must not appear
        helper.assertTrue(total(totals, Items.ARROW, Items.TIPPED_ARROW, Items.COPPER_INGOT, Items.LEATHER, Items.GOLD_NUGGET, Items.GHAST_TEAR) == 0,
            "drops of mobs that the plains list does not have: " + describe(totals));
        helper.assertTrue(count(totals, Items.REDSTONE) > 0, "the witch (5 of 515) dropped nothing: " + describe(totals));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALL)
    public static void snowyBiomesGiveStrayArrowsAndFewerBones(GameTestHelper helper) {
        BlockPos pos = overworldSpot(helper, "minecraft:snowy_plains");
        Map<Item, Integer> totals = rollIn(helper, helper.getLevel(), pos, ROLLS);
        System.out.println("ZDROP-SNOWY " + ROLLS + " kills: arrow " + count(totals, Items.ARROW) + ", bone " + count(totals, Items.BONE));
        assertNear(helper, "stray arrows (80 of 515)", count(totals, Items.ARROW), ROLLS * 80.0 / 515.0, 0.08);
        // skeleton 20/515 plus stray 80/515, one bone each on average
        assertNear(helper, "bones", count(totals, Items.BONE), ROLLS * 100.0 / 515.0, 0.08);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALL)
    public static void swampBiomesGiveBoggedArrows(GameTestHelper helper) {
        BlockPos pos = overworldSpot(helper, "minecraft:swamp");
        Map<Item, Integer> totals = rollIn(helper, helper.getLevel(), pos, ROLLS);
        // swamp: bogged 30 of 516 in the list (slime 1 + 100, skeleton 70, spider 100, creeper 100, zombie 95, ...)
        assertNear(helper, "bogged arrows", count(totals, Items.ARROW), ROLLS * 30.0 / 516.0, 0.10);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALL)
    public static void dripstoneCavesGiveDrownedCopper(GameTestHelper helper) {
        BlockPos pos = overworldSpot(helper, "minecraft:dripstone_caves");
        Map<Item, Integer> totals = rollIn(helper, helper.getLevel(), pos, ROLLS);
        // drowned 95 of 610; copper is the rare drop (11% without Looting) of a player kill
        assertNear(helper, "copper ingots", count(totals, Items.COPPER_INGOT), ROLLS * (95.0 / 610.0) * 0.11, 0.20);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALL)
    public static void basaltDeltasGiveGhastTearsAndMagmaCreamOnly(GameTestHelper helper) {
        ServerLevel nether = dimension(helper, Level.NETHER);
        Map<Item, Integer> totals = rollIn(helper, nether, netherSpot(helper, 0, "minecraft:basalt_deltas"), ROLLS);
        System.out.println("ZDROP-BASALT " + ROLLS + " kills: ghast tear " + count(totals, Items.GHAST_TEAR) + ", magma cream " + count(totals, Items.MAGMA_CREAM));
        assertNear(helper, "ghast tears", count(totals, Items.GHAST_TEAR), ROLLS * (40.0 / 140.0) * 0.5, 0.08);
        // magma cube 100 of 140; one spawn is 0 (size 1), 1 (size 2) or 3-5 (size 4) cream rolls of 1/4 each
        assertNear(helper, "magma cream", count(totals, Items.MAGMA_CREAM), ROLLS * (100.0 / 140.0) * 0.25 * (0 + 1 + 4) / 3.0, 0.10);
        helper.assertTrue(total(totals, Items.GOLD_NUGGET, Items.LEATHER, Items.BLAZE_ROD, Items.BONE) == 0, "drops that basalt deltas do not have: " + describe(totals));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALL)
    public static void crimsonForestGivesHoglinAndPiglinDrops(GameTestHelper helper) {
        ServerLevel nether = dimension(helper, Level.NETHER);
        Map<Item, Integer> totals = rollIn(helper, nether, netherSpot(helper, 1, "minecraft:crimson_forest"), ROLLS);
        helper.assertTrue(count(totals, Items.LEATHER) > 0 && count(totals, Items.PORKCHOP) + count(totals, Items.COOKED_PORKCHOP) > 0 && count(totals, Items.GOLD_NUGGET) > 0,
            "hoglin or zombified piglin drops are missing: " + describe(totals));
        helper.assertTrue(total(totals, Items.GHAST_TEAR, Items.MAGMA_CREAM, Items.BLAZE_ROD) == 0, "drops that the crimson forest does not have: " + describe(totals));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALL)
    public static void netherWastesGiveGoldAndTearsButNoLeather(GameTestHelper helper) {
        ServerLevel nether = dimension(helper, Level.NETHER);
        Map<Item, Integer> totals = rollIn(helper, nether, netherSpot(helper, 2, "minecraft:nether_wastes"), ROLLS);
        helper.assertTrue(count(totals, Items.GOLD_NUGGET) > 0 && count(totals, Items.GHAST_TEAR) > 0, "gold or ghast drops are missing: " + describe(totals));
        helper.assertTrue(total(totals, Items.LEATHER, Items.BLAZE_ROD, Items.WITHER_SKELETON_SKULL) == 0, "drops that the nether wastes do not have: " + describe(totals));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALL)
    public static void warpedForestIsAllEndermenAndTheEndToo(GameTestHelper helper) {
        ServerLevel nether = dimension(helper, Level.NETHER);
        Map<Item, Integer> warped = rollIn(helper, nether, netherSpot(helper, 3, "minecraft:warped_forest"), ROLLS);
        assertNear(helper, "warped forest ender pearls", count(warped, Items.ENDER_PEARL), ROLLS * 0.5, 0.06);
        ServerLevel end = dimension(helper, Level.END);
        BlockPos pos = new BlockPos(2000, 70, 2000);
        end.getChunk(pos);
        Map<Item, Integer> theEnd = rollIn(helper, end, pos, ROLLS);
        System.out.println("ZDROP-END " + ROLLS + " kills: ender pearl " + count(theEnd, Items.ENDER_PEARL));
        assertNear(helper, "End ender pearls", count(theEnd, Items.ENDER_PEARL), ROLLS * 0.5, 0.06);
        helper.succeed();
    }

    private static net.minecraft.world.level.levelgen.structure.StructureStart addStructure(ServerLevel level, String name, BlockPos pos) {
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(
            net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE, ResourceLocation.withDefaultNamespace(name)));
        var generator = level.getChunkSource().getGenerator();
        // the same call as /place structure; the command does not register the start, so it is registered here like world generation does
        var start = holder.value().generate(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(),
            level.getStructureManager(), level.getSeed(), new net.minecraft.world.level.ChunkPos(pos), 0, level, b -> true);
        if (!start.isValid()) {
            throw new IllegalStateException("could not generate " + name + " at " + pos);
        }
        var box = start.getBoundingBox();
        var origin = new net.minecraft.world.level.ChunkPos(pos);
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                level.getChunk(cx, cz).addReferenceForStructure(holder.value(), origin.toLong());
            }
        }
        level.getChunk(origin.x, origin.z).setStartForStructure(holder.value(), start);
        return start;
    }

    @GameTest(template = EMPTY, batch = ALL, timeoutTicks = 400)
    public static void insideAFortressTheFortressListReplacesTheBiomeList(GameTestHelper helper) {
        ServerLevel nether = dimension(helper, Level.NETHER);
        var start = addStructure(nether, "fortress", new BlockPos(6000, 70, 6000));
        BlockPos inPiece = start.getPieces().get(0).getBoundingBox().getCenter();
        setBiome(nether, inPiece, "minecraft:basalt_deltas"); // outside the fortress this biome gives ghast tears
        Map<Item, Integer> inside = rollIn(helper, nether, inPiece, ROLLS);
        System.out.println("ZDROP-FORTRESS inside a piece, " + ROLLS + " kills: blaze rod " + count(inside, Items.BLAZE_ROD) + ", skull "
            + count(inside, Items.WITHER_SKELETON_SKULL) + ", coal " + count(inside, Items.COAL) + ", ghast tear " + count(inside, Items.GHAST_TEAR));
        // blaze 10 of 28, rod 0-1 (player kill); wither skeleton 8 of 28, skull 2.5%
        assertNear(helper, "blaze rods", count(inside, Items.BLAZE_ROD), ROLLS * (10.0 / 28.0) * 0.5, 0.08);
        assertNear(helper, "wither skeleton skulls", count(inside, Items.WITHER_SKELETON_SKULL), ROLLS * (8.0 / 28.0) * 0.025, 0.35);
        helper.assertTrue(count(inside, Items.COAL) > 0, "no coal inside the fortress: " + describe(inside));
        helper.assertTrue(count(inside, Items.GHAST_TEAR) == 0,
            "the basalt deltas list still applies inside the fortress: ghast tears " + count(inside, Items.GHAST_TEAR));
        // control: a spot 500 blocks away in the same biome has no blaze and does have ghast tears
        BlockPos away = new BlockPos(7000, 70, 7000);
        setBiome(nether, away, "minecraft:basalt_deltas");
        Map<Item, Integer> outside = rollIn(helper, nether, away, ROLLS);
        helper.assertTrue(count(outside, Items.BLAZE_ROD) == 0 && count(outside, Items.GHAST_TEAR) > 0,
            "control: outside the fortress expected tears and no rods: " + describe(outside) + " rods " + count(outside, Items.BLAZE_ROD));
        // piece versus whole box: a point inside the fortress bounding box but in no piece uses the biome list, as vanilla does
        var box = start.getBoundingBox();
        BlockPos gap = null;
        for (int x = box.minX(); x <= box.maxX() && gap == null; x += 2) {
            for (int z = box.minZ(); z <= box.maxZ() && gap == null; z += 2) {
                BlockPos probe = new BlockPos(x, (box.minY() + box.maxY()) / 2, z);
                if (!com.rakku.zombieapocalypseutilities.drops.DropSourceCondition.isIn(nether, probe, new com.rakku.zombieapocalypseutilities.drops.DropSourceCondition.StructureSpec(
                    ResourceLocation.withDefaultNamespace("fortress"), com.rakku.zombieapocalypseutilities.drops.DropSourceCondition.Box.PIECE))) {
                    gap = probe;
                }
            }
        }
        helper.assertTrue(gap != null, "the fortress bounding box has no point outside every piece, so the piece test cannot be checked");
        setBiome(nether, gap, "minecraft:basalt_deltas");
        Map<Item, Integer> inGap = rollIn(helper, nether, gap, ROLLS);
        helper.assertTrue(count(inGap, Items.BLAZE_ROD) == 0 && count(inGap, Items.GHAST_TEAR) > 0,
            "in the box but between the pieces the biome list should apply: rods " + count(inGap, Items.BLAZE_ROD) + ", tears " + count(inGap, Items.GHAST_TEAR));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALL, timeoutTicks = 400)
    public static void aSwampHutIsAllWitchesAndAnOutpostDropsNothingExtra(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(1, 2, 1));
        var hut = addStructure(level, "swamp_hut", new BlockPos(base.getX() + 900, 70, base.getZ() + 900));
        BlockPos inHut = hut.getPieces().get(0).getBoundingBox().getCenter();
        setBiome(level, inHut, "minecraft:plains");
        Map<Item, Integer> inside = rollIn(helper, level, inHut, ROLLS);
        System.out.println("ZDROP-HUT " + ROLLS + " kills: redstone " + count(inside, Items.REDSTONE) + ", bone " + count(inside, Items.BONE));
        // witch share 1/1 inside the hut: redstone on nearly every kill, and none of the plains drops
        helper.assertTrue(count(inside, Items.REDSTONE) > ROLLS, "the swamp hut did not give witch drops on every kill: " + describe(inside));
        // gunpowder is also a witch drop, so it is the one plains item that may appear; bones, string and slime balls may not
        helper.assertTrue(total(inside, Items.BONE, Items.STRING, Items.SLIME_BALL) == 0, "plains drops apply inside the swamp hut: " + describe(inside));
        var outpost = addStructure(level, "pillager_outpost", new BlockPos(base.getX() + 1300, 70, base.getZ() + 1300));
        BlockPos inOutpost = outpost.getBoundingBox().getCenter();
        setBiome(level, inOutpost, "minecraft:plains");
        Map<Item, Integer> atOutpost = rollIn(helper, level, inOutpost, ROLLS);
        helper.assertTrue(total(atOutpost, Items.BONE, Items.GUNPOWDER, Items.STRING, Items.SLIME_BALL, Items.ENDER_PEARL, Items.REDSTONE) == 0,
            "plains drops apply inside the outpost's box (its own list is pillagers only): " + describe(atOutpost));
        BlockPos far = outpost.getBoundingBox().getCenter().offset(300, 0, 0);
        setBiome(level, far, "minecraft:plains");
        Map<Item, Integer> away = rollIn(helper, level, far, ROLLS);
        helper.assertTrue(count(away, Items.BONE) > 0, "control: plains drops are missing away from the outpost: " + describe(away));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALL_OVERWORLD_ONLY)
    public static void withOnlyTheOverworldListedTheNetherAndTheEndGiveNothing(GameTestHelper helper) {
        Map<Item, Integer> nether = rollIn(helper, dimension(helper, Level.NETHER), netherSpot(helper, 4, "minecraft:warped_forest"), 3_000);
        Map<Item, Integer> end = rollIn(helper, dimension(helper, Level.END), new BlockPos(2000, 70, 2064), 3_000);
        assertNoExtras(helper, nether);
        helper.assertTrue(count(end, Items.ENDER_PEARL) == 0, "the End gave pearls although only the Overworld is listed: " + describe(end));
        Map<Item, Integer> overworld = rollIn(helper, helper.getLevel(), overworldSpot(helper, "minecraft:plains"), 3_000);
        helper.assertTrue(count(overworld, Items.BONE) > 0, "control: the Overworld gave nothing: " + describe(overworld));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ON)
    public static void withTheDefaultSourcesASnowyBiomeStillGivesOnlyTheSkeletonBones(GameTestHelper helper) {
        BlockPos pos = overworldSpot(helper, "minecraft:snowy_plains");
        Map<Item, Integer> totals = rollIn(helper, helper.getLevel(), pos, ROLLS);
        helper.assertTrue(total(totals, Items.ARROW, Items.TIPPED_ARROW) == 0, "stray drops appeared although the stray is not a source: " + describe(totals));
        assertNear(helper, "skeleton bones (20 of 515)", count(totals, Items.BONE), ROLLS * 20.0 / 515.0, 0.10);
        helper.succeed();
    }

    // ---- controls ----

    @GameTest(template = EMPTY, batch = NO_SKELETON)
    public static void aSourceLeftOutOfTheListLosesItsDropAndTheOthersStayTheSame(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        try {
            Map<Item, Integer> totals = roll(helper.getLevel(), zombieAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))), player, ROLLS);
            System.out.println("ZDROP-SIM no skeleton: " + describe(totals));
            helper.assertTrue(count(totals, Items.BONE) == 0, "bones dropped although the skeleton is not a source: " + describe(totals));
            // no redistribution: the other sources keep exactly their own means
            assertNear(helper, "gunpowder", count(totals, Items.GUNPOWDER), ROLLS * SHARE, 0.06);
            assertNear(helper, "string", count(totals, Items.STRING), ROLLS * SHARE, 0.06);
        } finally {
            removePlayer(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = OFF)
    public static void withTheModuleOffOnlyTheVanillaDropsRemain(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        try {
            Map<Item, Integer> totals = roll(helper.getLevel(), zombieAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))), player, ROLLS);
            assertNoExtras(helper, totals);
            assertVanillaStillDrops(helper, totals);
        } finally {
            removePlayer(helper, player);
        }
        Map<Item, Integer> killed = killZombies(helper, 400);
        assertNoExtras(helper, killed);
        helper.assertTrue(count(killed, Items.ROTTEN_FLESH) > 0, "control: the real kills dropped nothing at all: " + describe(killed));
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = B_OFF)
    public static void withTheZombiesOnlyModuleOffThereAreNoExtras(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        try {
            Map<Item, Integer> totals = roll(helper.getLevel(), zombieAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))), player, ROLLS);
            assertNoExtras(helper, totals);
            assertVanillaStillDrops(helper, totals);
        } finally {
            removePlayer(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = B_DIM_OFF)
    public static void inADimensionWhereTheZombiesOnlyModuleIsOffThereAreNoExtras(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        try {
            Map<Item, Integer> totals = roll(helper.getLevel(), zombieAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))), player, ROLLS);
            assertNoExtras(helper, totals);
            assertVanillaStillDrops(helper, totals);
        } finally {
            removePlayer(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = ALLOW_CREEPER)
    public static void aMobTheZombiesOnlyModuleLeavesAloneGivesNoExtras(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        try {
            Map<Item, Integer> totals = roll(helper.getLevel(), zombieAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))), player, ROLLS);
            helper.assertTrue(count(totals, Items.GUNPOWDER) == 0, "gunpowder dropped although creepers are allowed to spawn: " + describe(totals));
            helper.assertTrue(count(totals, Items.BONE) > 0, "control: the other sources gave nothing: " + describe(totals));
            assertVanillaStillDrops(helper, totals);
        } finally {
            removePlayer(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = NO_DIMENSIONS)
    public static void anEmptyDimensionListMeansNoExtras(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        try {
            Map<Item, Integer> totals = roll(helper.getLevel(), zombieAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))), player, ROLLS);
            assertNoExtras(helper, totals);
            assertVanillaStillDrops(helper, totals);
        } finally {
            removePlayer(helper, player);
        }
        helper.succeed();
    }

    /** Spaces around a dimension id do not lose it, another mod's dimension is kept, a bad id is left out. */
    @GameTest(template = EMPTY, batch = ON)
    public static void dropDimensionsAreTrimmed(GameTestHelper helper) {
        Set<ResourceLocation> found = ZombieDrops.resolveDimensions(List.of(" minecraft:the_nether ", "minecraft:overworld", "othermod:dim", "bad id"));
        Set<ResourceLocation> wanted = Set.of(ResourceLocation.parse("minecraft:the_nether"), ResourceLocation.parse("minecraft:overworld"),
            ResourceLocation.parse("othermod:dim"));
        helper.assertTrue(found.equals(wanted), "resolved " + found);
        helper.succeed();
    }
}
