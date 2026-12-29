package com.rakku.zombieapocalypseutilities.core;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Mod options. The generated file is config/zombieapocalypseutilities-common.toml. */
public final class ZauConfig {
    public static final ModConfigSpec SPEC;
    private static final Map<ZauModule, ModConfigSpec.BooleanValue> ENABLED = new EnumMap<>(ZauModule.class);

    // ---- Module A: daytime zombies ----
    /** Chance (0-100) that a daytime zombie spawn attempt is accepted. */
    public static final ModConfigSpec.IntValue DAY_ZOMBIE_CHANCE;
    /** Whether daytime zombies may spawn next to torches and other block light. */
    public static final ModConfigSpec.BooleanValue DAY_ZOMBIE_IN_LIT_AREAS;
    /** Writes every accepted daytime spawn to the log. */
    public static final ModConfigSpec.BooleanValue DAY_ZOMBIE_DEBUG_LOG;

    // ---- Module B: zombies-only spawns ----
    /** Entity types that are replaced by a zombie (MobFilter syntax); only MONSTER types are ever replaced. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> REPLACED_MOBS;
    /** Default of {@link #REPLACED_MOBS}: every mob, vanilla or modded (mods are let through with {@link #ALLOWED_MOBS}). */
    public static final List<String> DEFAULT_REPLACED_MOBS = List.of("*");
    /** Types in {@link #REPLACED_MOBS} that are NOT replaced (MobFilter syntax). */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ALLOWED_MOBS;
    /** Dimension ids where the module does nothing. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_DIMENSIONS;
    /** Names of MobSpawnType values whose spawns are replaced by a zombie. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> REPLACE_SPAWN_TYPES;
    /** Default of {@link #REPLACE_SPAWN_TYPES}: no TRIAL_SPAWNER (a cancelled trial spawn is retried every tick). */
    public static final List<String> DEFAULT_REPLACE_SPAWN_TYPES = List.of(
        "SPAWNER", "PATROL", "JOCKEY", "REINFORCEMENT", "STRUCTURE", "CHUNK_GENERATION");
    /** Logs every replaced or cancelled spawn. */
    public static final ModConfigSpec.BooleanValue ZOMBIES_ONLY_DEBUG_LOG;

    // ---- Module C: sun immunity ----
    /** Entity types that never burn in sunlight (MobFilter syntax). */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SUN_IMMUNE_MOBS;
    /** Default of {@link #SUN_IMMUNE_MOBS}: every zombie kind and every sun-sensitive skeleton kind. */
    public static final List<String> DEFAULT_SUN_IMMUNE_MOBS = List.of(
        "minecraft:zombie", "minecraft:zombie_villager", "minecraft:drowned",
        "minecraft:skeleton", "minecraft:stray", "minecraft:bogged");

    // ---- Module D1: gradual block breaking ----
    /** First day (inclusive, see DayClock) on which mobs break blocks. */
    public static final ModConfigSpec.IntValue BREAK_START_DAY;
    /** Mobs that break blocks (MobFilter syntax). */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BREAKERS;
    /** Default of {@link #BREAKERS}: the four zombie kinds. */
    public static final List<String> DEFAULT_BREAKERS = List.of(
        "minecraft:zombie", "minecraft:husk", "minecraft:drowned", "minecraft:zombie_villager");
    public static final ModConfigSpec.DoubleValue DAMAGE_PER_HIT;
    public static final ModConfigSpec.DoubleValue HARDNESS_EXPONENT;
    public static final ModConfigSpec.DoubleValue LIFE_MULTIPLIER;
    public static final ModConfigSpec.IntValue HIT_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue STUCK_TICKS;
    public static final ModConfigSpec.IntValue TARGET_MEMORY_SECONDS;
    public static final ModConfigSpec.IntValue DAMAGE_EXPIRY_SECONDS;
    public static final ModConfigSpec.DoubleValue MAX_HARDNESS;
    public static final ModConfigSpec.BooleanValue RESPECT_MOB_GRIEFING;
    public static final ModConfigSpec.BooleanValue DROP_BROKEN_BLOCKS;
    public static final ModConfigSpec.BooleanValue BREAKING_DEBUG_LOG;

    // ---- Module D2: building ----
    /** First day (inclusive, see DayClock) on which mobs build. */
    public static final ModConfigSpec.IntValue BUILD_START_DAY;
    /** Block placed per dimension: entries {@code dimension=block}, {@code *} for any other dimension. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> PLACED_BLOCKS;
    /** Default of {@link #PLACED_BLOCKS}: one common block per dimension. */
    public static final List<String> DEFAULT_PLACED_BLOCKS = List.of(
        "minecraft:overworld=minecraft:dirt", "minecraft:the_nether=minecraft:netherrack", "minecraft:the_end=minecraft:end_stone",
        "*=minecraft:dirt");
    public static final ModConfigSpec.IntValue PLACED_BLOCK_LIFETIME_SECONDS;
    public static final ModConfigSpec.BooleanValue CLIMB;
    public static final ModConfigSpec.BooleanValue BRIDGE;
    public static final ModConfigSpec.IntValue BRIDGE_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue MAX_BRIDGE_LENGTH;
    public static final ModConfigSpec.BooleanValue COVER;
    public static final ModConfigSpec.IntValue COVER_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue MAX_BLOCKS_PER_MOB;
    public static final ModConfigSpec.IntValue MAX_BLOCKS_PER_AREA;
    public static final ModConfigSpec.IntValue AREA_RADIUS;

    // ---- Module E: zombie drops ----
    /** Mobs whose drops zombies also give (MobFilter syntax). */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DROP_SOURCES;
    /**
     * Default of {@link #DROP_SOURCES}: the mobs that spawn in Overworld caves, and the blaze and wither
     * skeleton, without which a new world could not be finished.
     */
    public static final List<String> DEFAULT_DROP_SOURCES = List.of(
        "minecraft:skeleton", "minecraft:creeper", "minecraft:spider", "minecraft:enderman", "minecraft:blaze",
        "minecraft:wither_skeleton");
    /** Dimension ids where zombies give the extra drops. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DROP_DIMENSIONS;
    /** Default of {@link #DROP_DIMENSIONS}. */
    public static final List<String> DEFAULT_DROP_DIMENSIONS = List.of("minecraft:overworld", "minecraft:the_nether");
    /** Logs every extra drop roll that passes the module's condition. */
    public static final ModConfigSpec.BooleanValue ZOMBIE_DROPS_DEBUG_LOG;

    // ---- Module F: zombie horde ----
    public static final ModConfigSpec.DoubleValue HORDE_CHANCE_PER_SECOND;
    public static final ModConfigSpec.IntValue HORDE_ATTEMPTS;
    public static final ModConfigSpec.IntValue HORDE_MIN_AMOUNT;
    public static final ModConfigSpec.IntValue HORDE_MAX_AMOUNT;
    public static final ModConfigSpec.IntValue HORDE_MIN_DISTANCE;
    public static final ModConfigSpec.IntValue HORDE_MAX_DISTANCE;
    public static final ModConfigSpec.IntValue HORDE_MAX_ZOMBIES;
    public static final ModConfigSpec.IntValue HORDE_START_DAY;
    /** Dimension ids where the horde spawns. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> HORDE_DIMENSIONS;
    /** Default of {@link #HORDE_DIMENSIONS}: the Overworld. */
    public static final List<String> DEFAULT_HORDE_DIMENSIONS = List.of("minecraft:overworld");
    public static final ModConfigSpec.BooleanValue HORDE_DEBUG_LOG;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        section(b, ZauModule.DAYTIME_ZOMBIES);
        DAY_ZOMBIE_CHANCE = b
            .comment("Chance (0-100) that each natural zombie spawn attempt during the day is accepted.",
                     "High values fill the world's monster limit; 0 switches daytime spawns off.",
                     "Without module C (sun immunity) these zombies burn in the sun.")
            .defineInRange("chance", 30, 0, 100);
        DAY_ZOMBIE_IN_LIT_AREAS = b
            .comment("If false, daytime zombies do not spawn near torches and other lights (block light above 7).")
            .define("allowInLitAreas", false);
        DAY_ZOMBIE_DEBUG_LOG = b
            .comment("Writes every accepted daytime zombie spawn check to the log (useful for testing).")
            .define("debugLog", false);
        b.pop();

        section(b, ZauModule.ZOMBIES_ONLY_SPAWNS);
        REPLACED_MOBS = b
            .comment("Which mobs are replaced by a plain zombie. Only hostile mobs (the monster category) are ever replaced,",
                     "and zombie, ender dragon and wither never are. The default (\"*\") replaces the hostile mobs of every mod, vanilla",
                     "included; to let a mod keep its own mobs use allowedMobs (a whitelist), for example \"iceandfire:*\".",
                     "Same entry syntax as sunImmunity.mobs:",
                     "  minecraft:skeleton  one entity id;  minecraft:*  every vanilla mob;  @monster  a category;",
                     "  #minecraft:skeletons  a tag;  !minecraft:husk  exclusion, it beats every other entry")
            .defineListAllowEmpty("replacedMobs", DEFAULT_REPLACED_MOBS, () -> "*", o -> o instanceof String);
        ALLOWED_MOBS = b
            .comment("Whitelist: mobs that keep spawning as themselves even if replacedMobs includes them. Empty (the default)",
                     "means nothing is let through. A whole mod: \"iceandfire:*\"; one mob: \"minecraft:piglin\" (keeps bartering).",
                     "Same entry syntax as replacedMobs.")
            .defineListAllowEmpty("allowedMobs", List.of(), () -> "minecraft:piglin", o -> o instanceof String);
        DISABLED_DIMENSIONS = b
            .comment("Dimensions where this module does nothing, for example \"minecraft:the_nether\".")
            .defineListAllowEmpty("disabledDimensions", List.of(), () -> "minecraft:the_nether", o -> o instanceof String);
        REPLACE_SPAWN_TYPES = b
            .comment("Which non-natural spawns are replaced by a zombie. Natural spawns are always handled. Names of the",
                     "game's spawn types: SPAWNER, TRIAL_SPAWNER, PATROL, JOCKEY, REINFORCEMENT, STRUCTURE, CHUNK_GENERATION.",
                     "Raids and sieges (EVENT), conversions, spawn eggs, /summon and mods that spawn without a type are never touched.",
                     "TRIAL_SPAWNER is ignored if listed: the vanilla trial spawner retries a cancelled spawn every tick, so a",
                     "replacement would create a zombie every tick and the trial could never finish.")
            .defineListAllowEmpty("replaceSpawnTypes", DEFAULT_REPLACE_SPAWN_TYPES, () -> "SPAWNER", o -> o instanceof String);
        ZOMBIES_ONLY_DEBUG_LOG = b
            .comment("Writes every replaced or cancelled spawn to the log (useful for testing).")
            .define("debugLog", false);
        b.pop();

        section(b, ZauModule.SUN_IMMUNITY);
        SUN_IMMUNE_MOBS = b
            .comment("Mobs that do not burn in sunlight. Fire from other sources (flint and steel, fire aspect, lava)",
                     "still burns them, and helmets are not worn down by the sun.",
                     "Each entry is one of:",
                     "  minecraft:zombie   one entity id",
                     "  iceandfire:*       every entity of a mod (* matches any text; a lone * is every mob)",
                     "  @monster           a mob category (monster, creature, ambient, water_creature, ...)",
                     "  #minecraft:skeletons   an entity type tag",
                     "  !minecraft:husk    exclusion; it beats every other entry, whatever the order",
                     "Entries that cannot be understood are ignored and reported in the log.")
            .defineListAllowEmpty("mobs", DEFAULT_SUN_IMMUNE_MOBS, () -> "minecraft:zombie", o -> o instanceof String);
        b.pop();

        section(b, ZauModule.BLOCK_BREAKING_AND_BUILDING);
        BREAK_START_DAY = b
            .comment("Mobs break blocks from this day on (inclusive). The day is the world's day time divided by 24000, the",
                     "\"Day\" on the F3 screen: /time set changes it, and with doDaylightCycle off it stays frozen.",
                     "0 means from the start.")
            .defineInRange("breakStartDay", 7, 0, 1_000_000);
        BREAKERS = b
            .comment("Mobs that break blocks when they are stuck on the way to their target. Same entry syntax as sunImmunity.mobs.",
                     "A mob added here while the game runs only gets the ability when it next enters the world; a mob removed",
                     "loses it at once.")
            .defineListAllowEmpty("breakers", DEFAULT_BREAKERS, () -> "minecraft:zombie", o -> o instanceof String);
        DAMAGE_PER_HIT = b
            .comment("Damage of one hit by a zombie-sized mob with an empty hand. Scaled by the square root of the mob's size",
                     "(a baby zombie hits for about 35%) and of the speed of the tool in its hand (an iron pickaxe on stone about 2.4 times).")
            .defineInRange("damagePerHit", 2.0, 0.01, 1000.0);
        HARDNESS_EXPONENT = b
            .comment("A block's life is hardness ^ hardnessExponent * lifeMultiplier, rounded (at least 1).",
                     "With the defaults: dirt 2, stone 6, wood planks 7, deepslate 10, obsidian 111.")
            .defineInRange("hardnessExponent", 0.85, 0.1, 3.0);
        LIFE_MULTIPLIER = b
            .comment("See hardnessExponent. Raise it to make everything take longer.")
            .defineInRange("lifeMultiplier", 4.0, 0.1, 1000.0);
        HIT_INTERVAL_TICKS = b
            .comment("Ticks between two hits of the same mob (20 ticks = 1 second).")
            .defineInRange("hitIntervalTicks", 20, 1, 200);
        STUCK_TICKS = b
            .comment("A mob starts breaking, climbing or bridging after staying within half a block of the same spot, with a target, this many ticks.")
            .defineInRange("stuckTicks", 30, 5, 200);
        TARGET_MEMORY_SECONDS = b
            .comment("Seconds a mob keeps digging towards its target after losing sight of it (vanilla forgets the target after",
                     "about 3 seconds). It uses the last place the target was seen; nothing is traced or loaded. 0 means vanilla.",
                     "Climbing and bridging use the same memory.")
            .defineInRange("targetMemorySeconds", 70, 0, 120);
        DAMAGE_EXPIRY_SECONDS = b
            .comment("Damage on a block, added up across all mobs, is forgotten this many seconds after the last hit.",
                     "Never less than hitIntervalTicks plus one second, or no block would ever break.")
            .defineInRange("damageExpirySeconds", 5, 1, 120);
        MAX_HARDNESS = b
            .comment("Blocks harder than this are never broken. 0 means no limit (stone is 1.5, deepslate 3, obsidian 50).",
                     "Blocks in the tag zombieapocalypseutilities:zombie_unbreakable are never broken whatever this says.")
            .defineInRange("maxHardness", 0.0, 0.0, 1000.0);
        RESPECT_MOB_GRIEFING = b
            .comment("If true, the mobGriefing game rule (and mods that veto mob griefing) stop the breaking and the building.")
            .define("respectMobGriefing", true);
        DROP_BROKEN_BLOCKS = b
            .comment("If true, a broken block drops what its loot table gives with no tool: stone drops cobblestone and ores drop their item",
                     "(a player with an empty hand would get nothing from them). If false, broken blocks drop nothing.")
            .define("dropItems", true);
        BREAKING_DEBUG_LOG = b
            .comment("Writes every block that starts being broken, every block broken and what the building mobs do to the log (useful for testing).")
            .define("debugLog", false);
        BUILD_START_DAY = b
            .comment("Mobs build from this day on (inclusive), counted like breakStartDay. 0 means from the start.",
                     "Mobs that build are the ones in breakers.")
            .defineInRange("buildStartDay", 14, 0, 1_000_000);
        PLACED_BLOCKS = b
            .comment("The block mobs place, per dimension. Entries are dimension=block, for example minecraft:the_nether=minecraft:netherrack.",
                     "The dimension * is used for every dimension not listed (other mods' dimensions). A dimension with no entry",
                     "and no * entry gets no building. Entries that cannot be understood, or whose block does not exist, are",
                     "ignored and reported in the log, and so are blocks that fall (sand, gravel) or are not full cubes (slabs).")
            .defineListAllowEmpty("placedBlocks", DEFAULT_PLACED_BLOCKS, () -> "minecraft:overworld=minecraft:dirt", o -> o instanceof String);
        PLACED_BLOCK_LIFETIME_SECONDS = b
            .comment("Seconds after which a block placed by a mob disappears. 0 means never. The list of placed blocks lives in memory only:",
                     "blocks placed before the server was last started never disappear, and neither do blocks forgotten when the list",
                     "(4096 blocks) is full.")
            .defineInRange("placedBlockLifetimeSeconds", 0, 0, 86_400);
        CLIMB = b
            .comment("Climb: a mob stuck below a target that is above it jumps and places a block under itself, over and over,",
                     "making a pillar. Does nothing before buildStartDay.")
            .define("climb", true);
        BRIDGE = b
            .comment("Bridge: a mob that has stood still at the edge of a hole or of lava (any depth) with its target across at about its",
                     "own height places blocks in front of itself and walks over them. Drops of up to 2 blocks are jumped",
                     "into as in vanilla and water is swum, so nothing is built there. A deeper hole can stop the",
                     "mob at the edge, because the bottom is farther from its target than the edge is. Does nothing before buildStartDay.")
            .define("bridge", true);
        BRIDGE_INTERVAL_TICKS = b
            .comment("Ticks between two blocks of a bridge (20 ticks = 1 second).")
            .defineInRange("bridgeIntervalTicks", 20, 1, 200);
        MAX_BRIDGE_LENGTH = b
            .comment("The most blocks one mob adds to a bridge. Another mob that reaches the end can add as many again.",
                     "The count restarts when the mob stands on ground that mobs did not place.")
            .defineInRange("maxBridgeLength", 10, 1, 100);
        COVER = b
            .comment("Cover: a mob chasing a target looks at the next few steps of its path; where a block of the tag",
                     "zombieapocalypseutilities:zombie_danger (fire, soul fire, magma block by default) is in the way, it covers it with a block",
                     "(fire is replaced, magma gets the block on top) and hops onto it. Does nothing before buildStartDay.")
            .define("cover", true);
        COVER_INTERVAL_TICKS = b
            .comment("Ticks between two covering blocks of one mob (20 ticks = 1 second). A zombie crosses a cell in about 12 ticks, so with 20",
                     "a field of three or more fire cells burns it at the last cells; 10 covers fields of four cells in time.")
            .defineInRange("coverIntervalTicks", 10, 1, 200);
        MAX_BLOCKS_PER_MOB = b
            .comment("A mob stops building after placing this many blocks, climbing, bridging and covering together (the count restarts when the mob is loaded again).")
            .defineInRange("maxBlocksPerMob", 24, 1, 1000);
        MAX_BLOCKS_PER_AREA = b
            .comment("No mob places a block while this many placed blocks lie within areaRadius blocks of the spot,",
                     "so a horde cannot pile up a mountain. Blocks that were broken do not count.")
            .defineInRange("maxBlocksPerArea", 64, 1, 4096);
        AREA_RADIUS = b
            .comment("Radius in blocks of the area for maxBlocksPerArea (a cube around the spot).")
            .defineInRange("areaRadius", 8, 1, 64);
        b.pop();
        section(b, ZauModule.ZOMBIE_DROPS);
        DROP_SOURCES = b
            .comment("Mobs whose drops zombies also give, at the rate those mobs would have spawned: the mob's weight in the vanilla",
                     "spawn list of the biome (or structure) divided by the list's total (a skeleton is 100 of 515 in most Overworld",
                     "biomes, so about 19 bones per 100 zombies). A mob is only used while the zombies-only module replaces it (module",
                     "off, or the mob in allowedMobs: no extra, so the drop is not doubled). Same entry syntax as sunImmunity.mobs.",
                     "Drops exist for: skeleton (bone only), creeper (gunpowder only), spider, enderman, witch, slime, magma cube,",
                     "ghast, blaze, wither skeleton, zombified piglin, hoglin, drowned, stray, bogged and guardian. Other mobs have",
                     "no drops: the zombie already gives the husk's and zombie villager's, and some (cave spider, silverfish,",
                     "evoker, vindicator, ravager, vex, piglin brute, shulker, breeze, endermite, phantom, elder guardian) have no spawn list.")
            .defineListAllowEmpty("dropSources", DEFAULT_DROP_SOURCES, () -> "minecraft:skeleton", o -> o instanceof String);
        DROP_DIMENSIONS = b
            .comment("Dimensions where zombies give the extra drops. Add \"minecraft:the_end\" to use the End drops too; a mob's",
                     "drops need both the mob in dropSources and its dimension here.",
                     "There are drop tables only for the three vanilla dimensions.")
            .defineListAllowEmpty("dropDimensions", DEFAULT_DROP_DIMENSIONS, () -> "minecraft:overworld", o -> o instanceof String);
        ZOMBIE_DROPS_DEBUG_LOG = b
            .comment("Writes every extra drop roll that passes the module's condition to the log (useful for testing).")
            .define("debugLog", false);
        b.pop();

        section(b, ZauModule.ZOMBIE_HORDE);
        HORDE_CHANCE_PER_SECOND = b
            .comment("Once a second, in each dimension of the list, the horde acts with this chance (0 to 1). When it acts it tries to",
                     "spawn minAmount to maxAmount zombies around a randomly chosen player. Nothing spawns while the doMobSpawning rule is off.")
            .defineInRange("chancePerSecond", 0.8, 0.0, 1.0);
        HORDE_ATTEMPTS = b
            .comment("How many places are tried each time the horde acts, at most (the round stops early once it has its zombies).")
            .defineInRange("attempts", 20, 1, 200);
        HORDE_MIN_AMOUNT = b
            .comment("Fewest zombies one round wants. The amount is drawn from minAmount to maxAmount, both included.")
            .defineInRange("minAmount", 2, 1, 64);
        HORDE_MAX_AMOUNT = b
            .comment("Most zombies one round wants (included). If it is below minAmount, minAmount is used.")
            .defineInRange("maxAmount", 8, 1, 64);
        HORDE_MIN_DISTANCE = b
            .comment("Zombies spawn at least this far from every player (blocks, straight line, height included).")
            .defineInRange("minDistance", 26, 0, 256);
        HORDE_MAX_DISTANCE = b
            .comment("Zombies spawn at most this far from the player. Only chunks that are loaded and ticking are used, so",
                     "a distance beyond the server's simulation distance only lowers the number of places found. Must be above minDistance.")
            .defineInRange("maxDistance", 80, 1, 256);
        HORDE_MAX_ZOMBIES = b
            .comment("The horde stops while this many zombies (minecraft:zombie, of any origin: natural, daytime, replaced by module B,",
                     "other mods) are loaded in the dimension; the count is shared by all players. 0 means no limit.",
                     "With module B on every hostile spawn becomes a zombie, so ordinary spawns can reach this number on their own.")
            .defineInRange("maxZombies", 40, 0, 10_000);
        HORDE_START_DAY = b
            .comment("The horde works from this day on (inclusive), counted like breakStartDay (the day of the F3 screen). 0 means from the start.")
            .defineInRange("startDay", 0, 0, 1_000_000);
        HORDE_DIMENSIONS = b
            .comment("Dimensions where the horde spawns, for example \"minecraft:overworld\".")
            .defineListAllowEmpty("dimensions", DEFAULT_HORDE_DIMENSIONS, () -> "minecraft:overworld", o -> o instanceof String);
        HORDE_DEBUG_LOG = b
            .comment("Writes every round that spawned zombies to the log (useful for testing).")
            .define("debugLog", false);
        b.pop();

        SPEC = b.build();
    }

    /** Opens the table of a module and defines its `enabled` switch (true by default). */
    private static void section(ModConfigSpec.Builder b, ZauModule m) {
        b.push(m.configSection);
        ENABLED.put(m, b
            .comment("Module " + m.letter + " (" + m.displayName + "). Set to false to switch the whole module off.")
            .define("enabled", true));
    }

    /** Whether the module is switched on in the config. Only call after the config has loaded. */
    public static boolean isEnabled(ZauModule module) {
        return ENABLED.get(module).get();
    }

    private ZauConfig() {}
}
