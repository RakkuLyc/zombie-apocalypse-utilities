package com.rakku.zombieapocalypseutilities.horde;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.core.ConfigReload;
import com.rakku.zombieapocalypseutilities.core.DayClock;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.core.ZauModule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;

/**
 * Module F - zombie horde. Once a second, in each configured dimension, it spawns a few plain zombies at a random spot
 * 26 to 80 blocks (by default) from a randomly chosen player, day and night, on the surface and in caves, with no
 * light or biome rules: the behavior of the {@code ic_horda} rule of InControl's {@code spawner.json} (studied for
 * behaviour only), without that mod. Zombies are scattered, not packed, and follow the vanilla
 * despawn rules. Nothing spawns with the {@code doMobSpawning} rule off, while the game is frozen, outside the world border or
 * nearer than {@code minDistance} to any player.
 *
 * <p>No Mixin. One {@link LevelTickEvent.Post} handler that leaves at once unless the module is on and the level's game
 * time is a multiple of 20. Everything the round reads comes from chunks that are already loaded and ticking (never a
 * chunk load, rule 9 of the project), and the zombies are placed in the middle of their block so that none of the
 * checks reaches a neighbouring chunk.
 */
public final class ZombieHorde {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Ticks between two rounds: one second. */
    public static final int ROUND_TICKS = 20;
    /** Tries to find a spot for one zombie before the attempt is given up. */
    private static final int SPOT_TRIES = 40;
    /** The lowest and highest y the horde uses. Fixed for now (the values of the InControl rule): no spawns below y = 1. */
    public static final int MIN_HEIGHT = 1;
    public static final int MAX_HEIGHT = 256;

    /** The settings, published together. */
    public record State(boolean enabled, double chancePerSecond, int attempts, int minAmount, int maxAmount, int minDistance,
                        int maxDistance, int maxZombies, long startDay, Set<String> dimensions, int minHeight, int maxHeight,
                        boolean debugLog) {}

    private static volatile State state = off();

    private static State off() {
        return new State(false, 0.0, 1, 1, 1, 0, 1, 0, 0, Set.of(), MIN_HEIGHT, MAX_HEIGHT, false);
    }

    /** Reads the config into the cached state. Safe to call from any thread after the config has loaded. */
    public static void rebuild() {
        int minAmount = ZauConfig.HORDE_MIN_AMOUNT.get();
        int maxAmount = Math.max(ZauConfig.HORDE_MAX_AMOUNT.get(), minAmount);
        int minDistance = ZauConfig.HORDE_MIN_DISTANCE.get();
        int maxDistance = ZauConfig.HORDE_MAX_DISTANCE.get();
        if (maxDistance <= minDistance) {
            LOGGER.warn("[zombieHorde] maxDistance ({}) must be above minDistance ({}); using {}", maxDistance, minDistance, minDistance + 1);
            maxDistance = minDistance + 1;
        }
        Set<String> dimensions = new HashSet<>();
        for (String entry : ZauConfig.HORDE_DIMENSIONS.get()) {
            ResourceLocation id = ResourceLocation.tryParse(entry.trim());
            if (id == null) {
                LOGGER.warn("[zombieHorde] dimensions: '{}' is not a valid dimension id, ignored", entry);
            } else {
                dimensions.add(id.toString());
            }
        }
        state = new State(ZauConfig.isEnabled(ZauModule.ZOMBIE_HORDE), ZauConfig.HORDE_CHANCE_PER_SECOND.get(),
            ZauConfig.HORDE_ATTEMPTS.get(), minAmount, maxAmount, minDistance, maxDistance, ZauConfig.HORDE_MAX_ZOMBIES.get(),
            ZauConfig.HORDE_START_DAY.get(), Set.copyOf(dimensions), MIN_HEIGHT, MAX_HEIGHT, ZauConfig.HORDE_DEBUG_LOG.get());
    }

    /** Replaces the settings directly. Used by the GameTests; the game itself uses {@link #rebuild}. */
    public static void publish(State s) {
        state = s;
    }

    /** Hooks the events. Called once from the mod constructor. */
    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(ZombieHorde::onLevelTick);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> rebuild());
        ConfigReload.register(modBus, ZombieHorde::rebuild);
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        State s = state;
        if (!HordeMath.shouldRun(s.enabled, level.tickRateManager().runsNormally(), level.getGameTime(), ROUND_TICKS)) {
            return;
        }
        second(level, s, level.getRandom(), null);
    }

    /**
     * One second of the horde in one level: the checks that decide whether a round runs, then the round. Returns the
     * number of zombies spawned. The game calls it from the tick, with {@code centres} null (the players of the level);
     * the GameTests call it with their own settings and spots, so that no player has to be added to the level.
     */
    public static int second(ServerLevel level, State s, RandomSource random, @Nullable List<BlockPos> centres) {
        if (!s.dimensions.contains(level.dimension().location().toString()) || level.getDifficulty() == Difficulty.PEACEFUL
            || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) || DayClock.currentDay(level) < s.startDay) {
            return 0;
        }
        if (centres == null) {
            centres = new ArrayList<>();
            for (ServerPlayer player : level.players()) {
                if (player.isAlive() && !player.isSpectator()) {
                    centres.add(player.blockPosition());
                }
            }
        }
        if (centres.isEmpty() || random.nextDouble() >= s.chancePerSecond) {
            return 0;
        }
        int existing = s.maxZombies > 0 ? countZombies(level, s.maxZombies) : 0;
        return round(level, s, random, centres, existing);
    }

    /** Counts the loaded {@code minecraft:zombie}s, and stops counting at {@code limit}. */
    static int countZombies(ServerLevel level, int limit) {
        int[] count = {0};
        level.getEntities().get(EntityType.ZOMBIE, zombie -> {
            count[0]++;
            return count[0] >= limit ? AbortableIterationConsumer.Continuation.ABORT : AbortableIterationConsumer.Continuation.CONTINUE;
        });
        return count[0];
    }

    /**
     * One round: draws how many zombies are wanted (never more than the limit leaves room for) and tries up to
     * {@code attempts} spots around the given centres, one random centre per attempt. Returns the number spawned.
     */
    public static int round(ServerLevel level, State s, RandomSource random, List<BlockPos> centres, int existing) {
        int wanted = HordeMath.amount(s.minAmount, s.maxAmount, random::nextInt);
        if (s.maxZombies > 0) {
            wanted = Math.min(wanted, s.maxZombies - existing);
        }
        int spawned = 0;
        int attempts = 0;
        List<BlockPos> placed = new ArrayList<>();
        while (attempts < s.attempts && spawned < wanted) {
            attempts++;
            BlockPos centre = centres.get(random.nextInt(centres.size()));
            BlockPos spot = findSpot(level, s, random, centre, centres);
            if (spot != null && spawnAt(level, random, spot)) {
                spawned++;
                placed.add(spot);
            }
        }
        if (s.debugLog && spawned > 0) {
            LOGGER.info("[zombieHorde] {}: spawned {} of {} wanted in {} attempts (zombies before: {}) at {}, around {}",
                level.dimension().location(), spawned, wanted, attempts, existing, placed.stream().map(ZombieHorde::xyz).toList(),
                centres.size() == 1 ? xyz(centres.get(0)) : centres.size() + " players");
        }
        return spawned;
    }

    /**
     * A random spot in the ring around the centre: a random column of the square of side {@code 2 * (maxDistance + 1) + 1}
     * whose chunk is loaded and ticking and is inside the world border, a standing cell chosen by {@link HordeMath#columnSpot},
     * and a distance (from the middle of the cell to the centre, height included) inside the ring and at least
     * {@code minDistance} from every other centre. Gives up after {@link #SPOT_TRIES} tries.
     */
    private static BlockPos findSpot(ServerLevel level, State s, RandomSource random, BlockPos centre, List<BlockPos> centres) {
        int reach = s.maxDistance + 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int tries = 0; tries < SPOT_TRIES; tries++) {
            int x = centre.getX() - reach + random.nextInt(2 * reach + 1);
            int z = centre.getZ() - reach + random.nextInt(2 * reach + 1);
            if (!level.getWorldBorder().isWithinBounds(x + 0.5, z + 0.5)) {
                continue;
            }
            LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null // getChunkNow only returns full chunks
                || !level.isPositionEntityTicking(pos.set(x, centre.getY(), z))) {
                continue;
            }
            // The heightmap value is the top block; Level#getHeight adds one (first free cell), the horde one more.
            int surfaceTop = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15) + 2;
            BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
            int y = HordeMath.columnSpot(surfaceTop, level.getMinBuildHeight(), s.minHeight, s.maxHeight, random::nextInt,
                cellY -> canStand(chunk, probe, x, cellY, z));
            if (y == HordeMath.NONE) {
                continue;
            }
            if (HordeMath.inRing(distanceSqr(x, y, z, centre), s.minDistance, s.maxDistance) && farFromAll(x, y, z, centres, s.minDistance)) {
                return new BlockPos(x, y, z);
            }
        }
        return null;
    }

    /** Squared distance from the middle of the cell to a centre, height included. */
    private static double distanceSqr(int x, int y, int z, BlockPos centre) {
        double dx = x + 0.5 - centre.getX();
        double dy = y + 0.5 - centre.getY();
        double dz = z + 0.5 - centre.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean farFromAll(int x, int y, int z, List<BlockPos> centres, int minDistance) {
        for (BlockPos centre : centres) {
            if (distanceSqr(x, y, z, centre) < (double) minDistance * minDistance) {
                return false;
            }
        }
        return true;
    }

    /** A cell a zombie can walk in whose floor is a block that can occlude. Reads only the given chunk. */
    private static boolean canStand(LevelChunk chunk, BlockPos.MutableBlockPos probe, int x, int y, int z) {
        BlockState feet = chunk.getBlockState(probe.set(x, y, z));
        if (!feet.isPathfindable(PathComputationType.LAND)) {
            return false;
        }
        return chunk.getBlockState(probe.set(x, y - 1, z)).canOcclude();
    }

    /** Creates, checks and adds one zombie in the middle of the cell. False if a check refused it. */
    private static boolean spawnAt(ServerLevel level, RandomSource random, BlockPos spot) {
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie == null) {
            return false;
        }
        zombie.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
        if (!level.noCollision(zombie.getBoundingBox()) || !zombie.checkSpawnObstruction(level)) {
            return false;
        }
        EventHooks.finalizeMobSpawn(zombie, level, level.getCurrentDifficultyAt(spot), MobSpawnType.NATURAL, null);
        if (zombie.isSpawnCancelled()) {
            return false;
        }
        level.addFreshEntityWithPassengers(zombie);
        return true;
    }

    private static String xyz(BlockPos pos) {
        return "(" + pos.getX() + " " + pos.getY() + " " + pos.getZ() + ")";
    }

    private ZombieHorde() {}
}
