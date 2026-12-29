package com.rakku.zombieapocalypseutilities.breaking;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.core.ConfigReload;
import com.rakku.zombieapocalypseutilities.core.MobLists;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.core.ZauModule;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

/**
 * Module D1 - gradual block breaking. Mobs of the {@code breakers} list get a {@link BreakBlockGoal} when they enter
 * a level (no Mixin: {@code goalSelector} is public). The goal does nothing until the mob has a target, has been
 * standing still for a while and the world has reached {@code breakStartDay}.
 *
 * <p>The settings are one immutable record in a {@code volatile} field, rebuilt at the same moments as
 * {@code SunImmunity}'s set (server about to start, datapack tags loaded, config reload hopped to the server thread).
 */
public final class BlockBreaking {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Blocks that mobs never break (a block tag, editable by datapacks). */
    public static final TagKey<Block> UNBREAKABLE = TagKey.create(
        Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ZombieApocalypseUtilities.MOD_ID, "zombie_unbreakable"));

    /** All the settings, published together so a reader never sees half of an update. Times are in ticks. */
    public record State(boolean enabled, int startDay, Set<EntityType<?>> breakers, double damagePerHit, double hardnessExponent,
                        double lifeMultiplier, int hitIntervalTicks, int stuckTicks, int memoryTicks, int expiryTicks,
                        double maxHardness, boolean respectMobGriefing, boolean dropItems, boolean debugLog) {
        public State withEnabled(boolean value) {
            return new State(value, startDay, breakers, damagePerHit, hardnessExponent, lifeMultiplier, hitIntervalTicks, stuckTicks,
                memoryTicks, expiryTicks, maxHardness, respectMobGriefing, dropItems, debugLog);
        }

        public State withStartDay(int value) {
            return new State(enabled, value, breakers, damagePerHit, hardnessExponent, lifeMultiplier, hitIntervalTicks, stuckTicks,
                memoryTicks, expiryTicks, maxHardness, respectMobGriefing, dropItems, debugLog);
        }

        public State withMaxHardness(double value) {
            return new State(enabled, startDay, breakers, damagePerHit, hardnessExponent, lifeMultiplier, hitIntervalTicks, stuckTicks,
                memoryTicks, expiryTicks, value, respectMobGriefing, dropItems, debugLog);
        }

        public State withTiming(int hitInterval, int expiry) {
            return new State(enabled, startDay, breakers, damagePerHit, hardnessExponent, lifeMultiplier, hitInterval, stuckTicks,
                memoryTicks, expiry, maxHardness, respectMobGriefing, dropItems, debugLog);
        }

        public State withStuckTicks(int value) {
            return new State(enabled, startDay, breakers, damagePerHit, hardnessExponent, lifeMultiplier, hitIntervalTicks, value,
                memoryTicks, expiryTicks, maxHardness, respectMobGriefing, dropItems, debugLog);
        }

        public State withMemoryTicks(int value) {
            return new State(enabled, startDay, breakers, damagePerHit, hardnessExponent, lifeMultiplier, hitIntervalTicks, stuckTicks,
                value, expiryTicks, maxHardness, respectMobGriefing, dropItems, debugLog);
        }

        public State withRespectMobGriefing(boolean value) {
            return new State(enabled, startDay, breakers, damagePerHit, hardnessExponent, lifeMultiplier, hitIntervalTicks, stuckTicks,
                memoryTicks, expiryTicks, maxHardness, value, dropItems, debugLog);
        }

        public State withDebugLog(boolean value) {
            return new State(enabled, startDay, breakers, damagePerHit, hardnessExponent, lifeMultiplier, hitIntervalTicks, stuckTicks,
                memoryTicks, expiryTicks, maxHardness, respectMobGriefing, dropItems, value);
        }

        public State withDropItems(boolean value) {
            return new State(enabled, startDay, breakers, damagePerHit, hardnessExponent, lifeMultiplier, hitIntervalTicks, stuckTicks,
                memoryTicks, expiryTicks, maxHardness, respectMobGriefing, value, debugLog);
        }

        /** The defaults of the config, for the given breakers. Used by the GameTests as a starting point. */
        public static State defaults(Set<EntityType<?>> breakers) {
            return new State(true, 7, Set.copyOf(breakers), 2.0, 0.85, 4.0, 20, 30, 70 * 20, 5 * 20, 0.0, true, true, false);
        }
    }

    private static volatile State state = State.defaults(Set.of()).withEnabled(false);

    public static State state() {
        return state;
    }

    /** Replaces the settings directly. Used by the GameTests; the game itself uses {@link #rebuild}. */
    public static void publish(State newState) {
        state = newState;
    }

    /** Whether a mob may never break this block, whatever its tool and mood: protected, indestructible, or too hard. */
    public static boolean isProtected(State s, BlockState block, Level level, BlockPos pos) {
        if (block.is(UNBREAKABLE)) {
            return true;
        }
        float hardness = block.getDestroySpeed(level, pos);
        return hardness < 0.0F || (s.maxHardness > 0.0 && hardness > s.maxHardness);
    }

    /** Resolves the config into the settings. Must run on the server thread, after the registries are final. */
    public static void rebuild() {
        Set<EntityType<?>> breakers = MobLists.resolve(LOGGER, "blockBreaking", "config", ZauConfig.BREAKERS.get());
        boolean enabled = ZauConfig.isEnabled(ZauModule.BLOCK_BREAKING_AND_BUILDING);
        publish(new State(enabled, ZauConfig.BREAK_START_DAY.get(), Set.copyOf(breakers),
            ZauConfig.DAMAGE_PER_HIT.get(), ZauConfig.HARDNESS_EXPONENT.get(), ZauConfig.LIFE_MULTIPLIER.get(),
            ZauConfig.HIT_INTERVAL_TICKS.get(), ZauConfig.STUCK_TICKS.get(), ZauConfig.TARGET_MEMORY_SECONDS.get() * 20,
            ZauConfig.DAMAGE_EXPIRY_SECONDS.get() * 20, ZauConfig.MAX_HARDNESS.get(), ZauConfig.RESPECT_MOB_GRIEFING.get(),
            ZauConfig.DROP_BROKEN_BLOCKS.get(), ZauConfig.BREAKING_DEBUG_LOG.get()));
        LOGGER.info("[blockBreaking] {}; {} entity types break blocks from day {}", enabled ? "enabled" : "disabled",
            breakers.size(), ZauConfig.BREAK_START_DAY.get());
    }

    /** Hooks the rebuild events and the goal's installation. Called once from the mod constructor. */
    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            BlockDamage.clearAll(); // positions from another world (single player switching worlds) mean nothing here
            rebuild();
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> BlockDamage.clearAll());
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> {
            if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
                rebuild();
            }
        });
        ConfigReload.register(modBus, BlockBreaking::rebuild);
        // The goal is added whatever the module switch says, so that turning the module on later needs no restart;
        // BreakBlockGoal#canUse checks the switch. Only mobs of the breakers list get it.
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof PathfinderMob mob
                && state.breakers.contains(mob.getType()) && BreakBlockGoal.of(mob) == null) {
                mob.goalSelector.addGoal(3, new BreakBlockGoal(mob));
            }
        });
        NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof PathfinderMob mob) {
                BreakBlockGoal goal = BreakBlockGoal.of(mob);
                if (goal != null) {
                    goal.clearCrack(); // a dying or unloaded mob must not leave its crack on the block
                }
            }
        });
    }

    private BlockBreaking() {}
}
