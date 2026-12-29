package com.rakku.zombieapocalypseutilities.drops;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.core.ConfigReload;
import com.rakku.zombieapocalypseutilities.core.MobLists;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.core.ZauModule;
import com.rakku.zombieapocalypseutilities.spawn.ZombiesOnlySpawns;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * Module E - zombie drops. A plain zombie also gives the drops of the mobs module B removed. There is no loot code here:
 * the data loot tables {@code zombieapocalypseutilities:zombie_extras/overworld}, {@code nether} and {@code the_end} are added to
 * {@code minecraft:entities/zombie} by NeoForge {@code add_table} global loot modifiers (data files), and every pool of them carries the
 * {@link DropSourceCondition}, which asks {@link #isActive}. So Looting, "killed by a player" and the per-kill chance work
 * as in vanilla; this class only holds the switches, resolved from the config and cached in one {@code volatile} record.
 *
 * <p>Rebuilt at the same moments as the other modules (server about to start, datapack tags, config reload).
 */
public final class ZombieDrops {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<LootItemConditionType> CONDITIONS =
        DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, ZombieApocalypseUtilities.MOD_ID);

    static {
        CONDITIONS.register("drop_source", () -> DropSourceCondition.TYPE);
    }

    private static final Set<ResourceLocation> VANILLA_DIMENSIONS =
        Set.of(Level.OVERWORLD.location(), Level.NETHER.location(), Level.END.location());

    /** The module switch, the source mobs and the dimensions, published together. */
    private record State(boolean enabled, Set<EntityType<?>> sources, Set<ResourceLocation> dimensions, boolean debugLog) {}

    private static volatile State state = new State(false, Set.of(), Set.of(), false);

    /**
     * Whether zombies give the drops of {@code source} in {@code dimension} right now: module on, the mob in
     * {@code dropSources}, the dimension in {@code dropDimensions}, and module B replacing that mob (otherwise real mobs
     * spawn and drop it themselves).
     */
    public static boolean isActive(EntityType<?> source, ResourceLocation dimension) {
        State s = state;
        return s.enabled && s.sources.contains(source) && s.dimensions.contains(dimension)
            && ZombiesOnlySpawns.replaces(source, dimension);
    }

    /** Writes the debug line for a pool that passed every rule of the condition (only when {@code debugLog} is on). */
    static void logRoll(EntityType<?> source, ResourceLocation dimension) {
        if (state.debugLog) {
            LOGGER.info("[zombieDrops] rolling the drops of {} in {}", BuiltInRegistries.ENTITY_TYPE.getKey(source), dimension);
        }
    }

    /** Replaces the state directly. Used by the GameTests; the game itself uses {@link #rebuild}. */
    public static void publish(boolean enabled, Set<EntityType<?>> sources, Set<ResourceLocation> dimensions, boolean debugLog) {
        state = new State(enabled, Set.copyOf(sources), Set.copyOf(dimensions), debugLog);
    }

    /** The source types for a {@code dropSources} list, as the game itself resolves them. Used by the GameTests. */
    public static Set<EntityType<?>> resolveSources(List<?> entries) {
        return MobLists.resolve(LOGGER, "zombieDrops", "dropSources", entries);
    }

    /**
     * The dimensions of a {@code dropDimensions} list, as the game itself reads them. A dimension that is not one of the
     * three vanilla ones is kept (a datapack can use {@code drop_source} for it) but has no table in this mod: it is logged.
     */
    public static Set<ResourceLocation> resolveDimensions(List<?> entries) {
        Set<ResourceLocation> dimensions = new HashSet<>();
        for (Object o : entries) {
            ResourceLocation id = o instanceof String s ? ResourceLocation.tryParse(s.trim()) : null;
            if (id == null) {
                LOGGER.warn("[zombieDrops] ignoring dropDimensions entry '{}' (not a namespace:path id)", o);
            } else {
                if (!VANILLA_DIMENSIONS.contains(id)) {
                    LOGGER.warn("[zombieDrops] dropDimensions entry '{}': this mod has drop tables only for the three vanilla dimensions", id);
                }
                dimensions.add(id);
            }
        }
        return dimensions;
    }

    /** Resolves the config. Must run on the server thread, after the registries are final. */
    public static void rebuild() {
        boolean enabled = ZauConfig.isEnabled(ZauModule.ZOMBIE_DROPS);
        Set<EntityType<?>> sources = resolveSources(ZauConfig.DROP_SOURCES.get());
        Set<ResourceLocation> dimensions = resolveDimensions(ZauConfig.DROP_DIMENSIONS.get());
        publish(enabled, sources, dimensions, ZauConfig.ZOMBIE_DROPS_DEBUG_LOG.get());
        LOGGER.info("[zombieDrops] {}; {} source mobs, {} dimensions", enabled ? "enabled" : "disabled", sources.size(), dimensions.size());
    }

    /** Registers the loot condition and hooks the rebuild events. Called once from the mod constructor. */
    public static void register(IEventBus modBus) {
        CONDITIONS.register(modBus);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> rebuild());
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> {
            if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
                rebuild();
            }
        });
        ConfigReload.register(modBus, ZombieDrops::rebuild);
    }

    private ZombieDrops() {}
}
