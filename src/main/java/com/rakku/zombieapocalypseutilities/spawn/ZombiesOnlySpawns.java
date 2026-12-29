package com.rakku.zombieapocalypseutilities.spawn;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.core.ConfigReload;
import com.rakku.zombieapocalypseutilities.core.MobLists;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.core.ZauModule;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

/**
 * Module B - zombies-only spawns. Every hostile mob in {@code replacedMobs} (default: every mod, vanilla and
 * modded; never zombie, ender dragon or wither; minus {@code allowedMobs}) is replaced by a plain zombie, in three places:
 * <ol>
 *   <li><b>Natural spawning</b>: the monster spawn list of the place is rewritten ({@link LevelEvent.PotentialSpawns}):
 *       replaced entries are removed and one zombie entry with the removed weight is added. Natural spawning picks the
 *       position first and then runs the zombie's own placement rules there, so no zombie appears in the air or in
 *       water. The injected entry must be the same object every time: {@code NaturalSpawner} draws an entry and then
 *       validates it with {@code unwrap().contains(entry)}, which compares by identity.</li>
 *   <li><b>Other spawns</b> ({@link FinalizeSpawnEvent}): spawners, patrols, jockeys, structures... the mob is cancelled
 *       and a zombie takes its place only if one fits there. A natural spawn that slipped through (phantoms, other mods'
 *       spawners) is only cancelled. A cancelled jockey rider is also kept off its mount ({@link EntityMountEvent}):
 *       vanilla mounts it right after the spawn event whatever its outcome.</li>
 *   <li><b>Phantoms</b> ({@link PlayerSpawnPhantomsEvent}): denied at the source, since the phantom spawner does not use
 *       the biome list.</li>
 * </ol>
 * Raids and sieges (EVENT), conversions, spawn eggs, {@code /summon} and spawns without a type are never touched.
 * Mobs already saved in the world are not converted.
 */
public final class ZombiesOnlySpawns {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Never replaced, whatever the config says. */
    private static final Set<EntityType<?>> ALWAYS_KEPT = Set.of(EntityType.ZOMBIE, EntityType.ENDER_DRAGON, EntityType.WITHER);
    /** The group size of the injected zombie entry, as in the overworld zombie entry. */
    private static final int GROUP_SIZE = 4;
    /** Same limit as a vanilla spawner (MaxNearbyEntities 6, SpawnRange 4), applied to zombies near a replaced spawner. */
    private static final int SPAWNER_MAX_NEARBY = 6;
    private static final int SPAWNER_RANGE = 4;
    private static final int MAX_CACHED_ENTRIES = 256;

    /** The settings, published together so a reader never sees half of an update. Defaults to "off". */
    private record State(boolean enabled, Set<EntityType<?>> replaced, Set<ResourceLocation> disabledDimensions,
                         Set<MobSpawnType> replaceTypes, boolean debugLog) {}

    private static volatile State state = new State(false, Set.of(), Set.of(), Set.of(), false);

    /** Injected zombie entries by weight. Must hand out the same object for the same weight (identity comparison). */
    private static final Map<Integer, MobSpawnSettings.SpawnerData> INJECTED = new ConcurrentHashMap<>();

    /**
     * Whether module B is replacing this type right now in this dimension (module on, type in the replaced set,
     * dimension not disabled). Module E asks this so a zombie never gives the drops of a mob that still spawns.
     */
    public static boolean replaces(EntityType<?> type, ResourceLocation dimension) {
        State s = state;
        return s.enabled && s.replaced.contains(type) && !s.disabledDimensions.contains(dimension);
    }

    /** Replaces the settings directly. Used by the GameTests; the game itself uses {@link #rebuild}. */
    public static void publish(boolean enabled, Set<EntityType<?>> replaced, Set<ResourceLocation> disabledDimensions,
                               Set<MobSpawnType> replaceTypes, boolean debugLog) {
        INJECTED.clear();
        state = new State(enabled, Set.copyOf(replaced), Set.copyOf(disabledDimensions), Set.copyOf(replaceTypes), debugLog);
    }

    /**
     * The replaced types for the given scope and allowed lists, as the game itself resolves them: monsters that match
     * {@code replacedEntries}, minus the always-kept types, minus {@code allowedEntries}. Used by the GameTests.
     */
    public static Set<EntityType<?>> resolveReplaced(List<?> replacedEntries, List<?> allowedEntries) {
        Set<EntityType<?>> scope = MobLists.resolve(LOGGER, "zombiesOnlySpawns", "replacedMobs", replacedEntries);
        Set<EntityType<?>> allowed = MobLists.resolve(LOGGER, "zombiesOnlySpawns", "allowedMobs", allowedEntries);
        Set<EntityType<?>> replaced = new HashSet<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (type.getCategory() == MobCategory.MONSTER && scope.contains(type)
                && !ALWAYS_KEPT.contains(type) && !allowed.contains(type)) {
                replaced.add(type);
            }
        }
        return replaced;
    }

    /** Resolves the config into the cached state. Must run on the server thread, after the registries are final. */
    public static void rebuild() {
        boolean enabled = ZauConfig.isEnabled(ZauModule.ZOMBIES_ONLY_SPAWNS);
        Set<EntityType<?>> replaced = resolveReplaced(ZauConfig.REPLACED_MOBS.get(), ZauConfig.ALLOWED_MOBS.get());

        Set<ResourceLocation> dims = new HashSet<>();
        for (String s : ZauConfig.DISABLED_DIMENSIONS.get()) {
            ResourceLocation id = ResourceLocation.tryParse(s.trim());
            if (id == null) {
                LOGGER.warn("[zombiesOnlySpawns] ignoring disabledDimensions entry '{}' (not a namespace:path id)", s);
            } else {
                dims.add(id);
            }
        }
        Set<MobSpawnType> types = EnumSet.noneOf(MobSpawnType.class);
        for (String s : ZauConfig.REPLACE_SPAWN_TYPES.get()) {
            try {
                types.add(MobSpawnType.valueOf(s.trim().toUpperCase(java.util.Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                LOGGER.warn("[zombiesOnlySpawns] ignoring replaceSpawnTypes entry '{}' (not a spawn type)", s);
            }
        }
        if (types.remove(MobSpawnType.NATURAL)) {
            LOGGER.warn("[zombiesOnlySpawns] NATURAL in replaceSpawnTypes is ignored: natural spawns are always handled");
        }
        if (types.remove(MobSpawnType.TRIAL_SPAWNER)) {
            LOGGER.warn("[zombiesOnlySpawns] TRIAL_SPAWNER in replaceSpawnTypes is ignored: a trial spawner retries a cancelled spawn every tick, so a zombie would be created every tick");
        }
        publish(enabled, replaced, dims, types, ZauConfig.ZOMBIES_ONLY_DEBUG_LOG.get());
        LOGGER.info("[zombiesOnlySpawns] {}; {} monster types replaced, {} spawn types, {} dimensions disabled",
            enabled ? "enabled" : "disabled", replaced.size(), types.size(), dims.size());
    }

    private static String idOf(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
    }

    /** Hooks the events. Called once from the mod constructor. */
    public static void register(IEventBus modBus) {
        // LOWEST: run after other mods have added their entries, so those are rewritten too.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ZombiesOnlySpawns::onPotentialSpawns);
        // HIGH: cancel before other mods spend work (equipment, attributes) on a mob that will not exist.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ZombiesOnlySpawns::onFinalizeSpawn);
        NeoForge.EVENT_BUS.addListener(ZombiesOnlySpawns::onPhantoms);
        NeoForge.EVENT_BUS.addListener(ZombiesOnlySpawns::onMount);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> rebuild());
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> {
            if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
                rebuild();
            }
        });
        ConfigReload.register(modBus, ZombiesOnlySpawns::rebuild);
    }

    private static boolean dimensionDisabled(State s, ServerLevelAccessor level) {
        return !s.disabledDimensions.isEmpty() && s.disabledDimensions.contains(level.getLevel().dimension().location());
    }

    // ---- 1. natural spawning: rewrite the monster list ----

    private static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        State s = state;
        if (!s.enabled || event.getMobCategory() != MobCategory.MONSTER) {
            return;
        }
        if (event.getLevel() instanceof ServerLevelAccessor level && dimensionDisabled(s, level)) {
            return;
        }
        int removedWeight = 0;
        for (MobSpawnSettings.SpawnerData data : List.copyOf(event.getSpawnerDataList())) {
            if (s.replaced.contains(data.type) && event.removeSpawnerData(data)) {
                removedWeight += data.getWeight().asInt();
            }
        }
        if (removedWeight > 0) {
            event.addSpawnerData(zombieEntry(removedWeight));
        }
    }

    /** The one zombie entry for this weight. Same object on every call, until the settings are published again. */
    public static MobSpawnSettings.SpawnerData zombieEntry(int weight) {
        if (INJECTED.size() > MAX_CACHED_ENTRIES) {
            INJECTED.clear();
        }
        return INJECTED.computeIfAbsent(weight, w -> new MobSpawnSettings.SpawnerData(EntityType.ZOMBIE, w, GROUP_SIZE, GROUP_SIZE));
    }

    // ---- 2. other spawns: cancel, and put a zombie in place if it fits ----

    private static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        State s = state;
        if (!s.enabled) {
            return;
        }
        Mob mob = event.getEntity();
        if (!s.replaced.contains(mob.getType())) {
            return;
        }
        MobSpawnType spawnType = event.getSpawnType();
        if (spawnType == null) {
            return; // spawned by a mod without a type (for example a horde): not ours
        }
        ServerLevelAccessor level = event.getLevel();
        if (dimensionDisabled(s, level)) {
            return;
        }
        if (spawnType == MobSpawnType.NATURAL) {
            cancel(event);
            if (s.debugLog) {
                LOGGER.info("[zombiesOnlySpawns] cancelled a natural {} at {}", idOf(mob.getType()), mob.blockPosition());
            }
            return;
        }
        if (!s.replaceTypes.contains(spawnType)) {
            return;
        }
        cancel(event);
        boolean replaced = tryPlaceZombie(event, mob, spawnType, level);
        if (s.debugLog) {
            LOGGER.info("[zombiesOnlySpawns] {} {} spawn of {} at {}", replaced ? "replaced" : "cancelled", spawnType,
                idOf(mob.getType()), mob.blockPosition());
        }
    }

    private static void cancel(FinalizeSpawnEvent event) {
        event.setSpawnCancelled(true); // blocks the mob from being added to the world
        event.setCanceled(true);       // skips Mob#finalizeSpawn (equipment, attributes) for a mob that will not exist
    }

    /** Puts a zombie where the cancelled mob was, only if a zombie can stand there (and the spawner cap allows it). */
    private static boolean tryPlaceZombie(FinalizeSpawnEvent event, Mob original, MobSpawnType spawnType, ServerLevelAccessor level) {
        BlockPos below = original.blockPosition().below();
        // Mob.checkMobSpawnRules skips the floor check for SPAWNER, so it is done here for every spawn type.
        if (!level.getBlockState(below).isValidSpawn(level, below, EntityType.ZOMBIE)) {
            return false;
        }
        Zombie zombie = EntityType.ZOMBIE.create(level.getLevel());
        if (zombie == null) {
            return false;
        }
        zombie.moveTo(original.getX(), original.getY(), original.getZ(), original.getYRot(), 0.0F);
        // checkSpawnObstruction only looks at liquids and entities. The replaced mob may be much smaller than a zombie
        // (a vanilla spawner checks the room with the size of its own mob), so the blocks are checked here.
        if (!level.noCollision(zombie) || !zombie.checkSpawnObstruction(level)) {
            return false; // inside blocks, in liquid or on top of another entity
        }
        if (spawnType == MobSpawnType.SPAWNER && zombiesNearSpawner(event, original, level) >= SPAWNER_MAX_NEARBY) {
            return false;
        }
        if (original.isPersistenceRequired()) {
            zombie.setPersistenceRequired();
        }
        // The original spawn type is kept, so Zombie#getSpawnType() still says SPAWNER (module E needs that).
        EventHooks.finalizeMobSpawn(zombie, level, level.getCurrentDifficultyAt(zombie.blockPosition()), spawnType, null);
        // NetherPortalBlock gives the portal cooldown to the piglin it spawned; without it the zombie that took its place
        // goes straight through to the Nether.
        if (level.getBlockState(zombie.blockPosition()).is(Blocks.NETHER_PORTAL)) {
            zombie.setPortalCooldown();
        }
        level.addFreshEntityWithPassengers(zombie);
        return true;
    }

    /**
     * The vanilla spawner counts entities of the exact class it created, so replacement zombies would never count as
     * its skeletons and would pile up without limit. This applies the same limit to zombies.
     */
    private static int zombiesNearSpawner(FinalizeSpawnEvent event, Mob original, ServerLevelAccessor level) {
        BlockPos center = event.getSpawner() != null
            ? event.getSpawner().map(be -> be.getBlockPos(), Entity::blockPosition)
            : original.blockPosition();
        AABB area = new AABB(center).inflate(SPAWNER_RANGE);
        return level.getLevel().getEntities(EntityTypeTest.forExactClass(Zombie.class), area, EntitySelector.NO_SPECTATORS).size();
    }

    /**
     * Strider and spider jockeys: vanilla finalizes the rider (where it is cancelled) and then calls {@code startRiding}
     * anyway. The rider never enters the level, but the mount would keep it as a passenger nobody can see: it takes over
     * the mount's movement and is saved with it, so it comes back after a reload.
     */
    private static void onMount(EntityMountEvent event) {
        State s = state;
        if (s.enabled && event.isMounting() && event.getEntityMounting() instanceof Mob rider && rider.isSpawnCancelled()
            && s.replaced.contains(rider.getType())) {
            event.setCanceled(true);
        }
    }

    // ---- 3. phantoms ----

    private static void onPhantoms(PlayerSpawnPhantomsEvent event) {
        State s = state;
        if (!s.enabled || !s.replaced.contains(EntityType.PHANTOM)) {
            return;
        }
        if (!s.disabledDimensions.isEmpty() && s.disabledDimensions.contains(event.getEntity().level().dimension().location())) {
            return;
        }
        event.setResult(PlayerSpawnPhantomsEvent.Result.DENY);
    }

    private ZombiesOnlySpawns() {}
}
