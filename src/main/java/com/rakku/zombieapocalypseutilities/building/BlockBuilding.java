package com.rakku.zombieapocalypseutilities.building;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.breaking.BlockBreaking;
import com.rakku.zombieapocalypseutilities.core.ConfigReload;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.core.ZauModule;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Module D2 - building. The mobs of the {@code breakers} list (the same ones that break blocks) get a {@link ClimbGoal}, a {@link BridgeGoal} and a
 * {@link CoverGoal} when they enter a level; the goals do nothing before {@code buildStartDay}. This class holds the settings, places the blocks
 * (all the rules of placing are here, so every tactic places the same way) and removes them when their lifetime is over.
 *
 * <p>The settings are one immutable record in a {@code volatile} field, rebuilt when the server is about to start and when the
 * config reloads (on the server thread). The mobs that build, the target memory, the stuck time, {@code respectMobGriefing} and
 * {@code debugLog} are those of {@link BlockBreaking.State}.
 */
public final class BlockBuilding {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The lifetime removal looks at the list once per second. */
    private static final int LIFETIME_CHECK_INTERVAL = 20;
    /** The hardest block that counts as fragile: rails (0.7). Cobweb (4) and harder ones stay. */
    private static final float FRAGILE_MAX_HARDNESS = 0.7F;

    /** All the settings, published together. Times are in ticks; {@code blocks} maps a dimension id (or {@code *}) to its block. */
    public record State(boolean enabled, int startDay, boolean climb, boolean bridge, Map<String, Block> blocks, int lifetimeTicks,
                        int maxPerMob, int maxPerArea, int areaRadius, int bridgeIntervalTicks, int maxBridgeLength,
                        boolean cover, int coverIntervalTicks) {
        public State withEnabled(boolean v) {
            return new State(v, startDay, climb, bridge, blocks, lifetimeTicks, maxPerMob, maxPerArea, areaRadius, bridgeIntervalTicks, maxBridgeLength, cover, coverIntervalTicks);
        }

        public State withStartDay(int v) {
            return new State(enabled, v, climb, bridge, blocks, lifetimeTicks, maxPerMob, maxPerArea, areaRadius, bridgeIntervalTicks, maxBridgeLength, cover, coverIntervalTicks);
        }

        public State withClimb(boolean v) {
            return new State(enabled, startDay, v, bridge, blocks, lifetimeTicks, maxPerMob, maxPerArea, areaRadius, bridgeIntervalTicks, maxBridgeLength, cover, coverIntervalTicks);
        }

        public State withBridge(boolean v) {
            return new State(enabled, startDay, climb, v, blocks, lifetimeTicks, maxPerMob, maxPerArea, areaRadius, bridgeIntervalTicks, maxBridgeLength, cover, coverIntervalTicks);
        }

        public State withBlocks(Map<String, Block> v) {
            return new State(enabled, startDay, climb, bridge, Map.copyOf(v), lifetimeTicks, maxPerMob, maxPerArea, areaRadius, bridgeIntervalTicks, maxBridgeLength, cover, coverIntervalTicks);
        }

        public State withLifetimeTicks(int v) {
            return new State(enabled, startDay, climb, bridge, blocks, v, maxPerMob, maxPerArea, areaRadius, bridgeIntervalTicks, maxBridgeLength, cover, coverIntervalTicks);
        }

        public State withMaxPerMob(int v) {
            return new State(enabled, startDay, climb, bridge, blocks, lifetimeTicks, v, maxPerArea, areaRadius, bridgeIntervalTicks, maxBridgeLength, cover, coverIntervalTicks);
        }

        public State withMaxPerArea(int v, int radius) {
            return new State(enabled, startDay, climb, bridge, blocks, lifetimeTicks, maxPerMob, v, radius, bridgeIntervalTicks, maxBridgeLength, cover, coverIntervalTicks);
        }

        public State withCover(boolean v) {
            return new State(enabled, startDay, climb, bridge, blocks, lifetimeTicks, maxPerMob, maxPerArea, areaRadius, bridgeIntervalTicks, maxBridgeLength, v, coverIntervalTicks);
        }

        public State withMaxBridgeLength(int v) {
            return new State(enabled, startDay, climb, bridge, blocks, lifetimeTicks, maxPerMob, maxPerArea, areaRadius, bridgeIntervalTicks, v, cover, coverIntervalTicks);
        }

        /** The block placed in a dimension, or null when the dimension has no entry (and no {@code *} entry). */
        @Nullable
        public Block blockFor(Level level) {
            return PlacedBlockChoice.blockFor(blocks, level.dimension().location().toString());
        }

        /** The defaults of the config, as a starting point for the GameTests. */
        public static State defaults() {
            return new State(true, 14, true, true, Map.of(PlacedBlockChoice.FALLBACK, Blocks.DIRT), 0, 24, 64, 8, 20, 10, true, 10);
        }
    }

    private static volatile State state = State.defaults().withEnabled(false);

    public static State state() {
        return state;
    }

    /** Replaces the settings directly. Used by the GameTests; the game itself uses {@link #rebuild}. */
    public static void publish(State newState) {
        state = newState;
    }

    /** Resolves the config into the settings. Must run on the server thread, after the registries are final. */
    public static void rebuild() {
        PlacedBlockChoice.Parsed parsed = PlacedBlockChoice.parse(ZauConfig.PLACED_BLOCKS.get());
        for (String bad : parsed.invalid()) {
            LOGGER.warn("[blockBuilding] ignoring placedBlocks entry {}", bad);
        }
        Map<String, Block> blocks = new HashMap<>();
        for (Map.Entry<String, String> e : parsed.blocks().entrySet()) {
            ResourceLocation id = ResourceLocation.tryParse(e.getValue());
            Block block = id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            if (block == null || block == Blocks.AIR) {
                LOGGER.warn("[blockBuilding] placedBlocks entry {}={} names no block (typo, or the mod is not installed?)", e.getKey(), e.getValue());
                continue;
            }
            // a block that falls would leave the pillar or the bridge; one that is not a full cube would not carry it
            if (block instanceof Fallable || !block.defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                LOGGER.warn("[blockBuilding] ignoring placedBlocks entry {}={}: the block falls or is not a full cube", e.getKey(), e.getValue());
                continue;
            }
            blocks.put(e.getKey(), block);
        }
        boolean enabled = ZauConfig.isEnabled(ZauModule.BLOCK_BREAKING_AND_BUILDING);
        publish(new State(enabled, ZauConfig.BUILD_START_DAY.get(), ZauConfig.CLIMB.get(), ZauConfig.BRIDGE.get(), Map.copyOf(blocks),
            ZauConfig.PLACED_BLOCK_LIFETIME_SECONDS.get() * 20, ZauConfig.MAX_BLOCKS_PER_MOB.get(),
            ZauConfig.MAX_BLOCKS_PER_AREA.get(), ZauConfig.AREA_RADIUS.get(), ZauConfig.BRIDGE_INTERVAL_TICKS.get(),
            ZauConfig.MAX_BRIDGE_LENGTH.get(), ZauConfig.COVER.get(), ZauConfig.COVER_INTERVAL_TICKS.get()));
        LOGGER.info("[blockBuilding] {}; building from day {}, climb {}, bridge {}, cover {}", enabled ? "enabled" : "disabled",
            ZauConfig.BUILD_START_DAY.get(), ZauConfig.CLIMB.get() ? "on" : "off", ZauConfig.BRIDGE.get() ? "on" : "off", ZauConfig.COVER.get() ? "on" : "off");
    }

    /**
     * Places the block of the mob's dimension at {@code cell}, or says why not (null on success, else the reason, for the debug log).
     * The rules, in this order: a block is set for the dimension, the cell is free (replaceable, nothing standing in it, the block can
     * stand there), {@code mobGriefing} (when the config respects it), the area limit, and the veto of {@code EntityPlaceEvent}
     * (protection mods). The event is posted with the snapshot taken before the block is set, as vanilla does for an enderman.
     */
    @Nullable
    public static String place(PathfinderMob mob, Level level, BlockPos cell) {
        return place(mob, level, cell, false);
    }

    /**
     * As {@link #place(PathfinderMob, Level, BlockPos)}; with {@code clearFragile} something {@linkplain #isFragile fragile} in the
     * cell is not an obstacle: it is destroyed (with its drops, as the breaking settings say) right before the block goes in, so a
     * refused placement changes nothing. Destroying it asks the same vetoes as breaking a block.
     */
    @Nullable
    public static String place(PathfinderMob mob, Level level, BlockPos cell, boolean clearFragile) {
        State b = state;
        Block block = b.blockFor(level);
        if (block == null) {
            return "no block set for this dimension";
        }
        BlockState placed = block.defaultBlockState();
        if (!level.isInWorldBounds(cell) || !level.hasChunkAt(cell)) {
            return "outside the loaded world";
        }
        BlockState occupant = level.getBlockState(cell);
        boolean clear = clearFragile && !occupant.canBeReplaced() && isFragile(level, cell, occupant);
        if (!(occupant.canBeReplaced() || clear) || !placed.canSurvive(level, cell)
            || !level.isUnobstructed(placed, cell, CollisionContext.empty())) {
            return "the cell is not free";
        }
        BlockBreaking.State s = BlockBreaking.state();
        if (s.respectMobGriefing() && !EventHooks.canEntityGrief(level, mob)) {
            return "mobGriefing";
        }
        if (clear && !(occupant.canEntityDestroy(level, cell, mob) && EventHooks.onEntityDestroyBlock(mob, cell, occupant))) {
            return "what stands in the cell may not be destroyed";
        }
        var dimension = level.dimension();
        int nearby = PlacedBlocks.countNear(dimension, cell.asLong(), b.areaRadius(),
            pos -> {
                BlockPos at = BlockPos.of(pos);
                return !level.hasChunkAt(at) || isStillPlaced(level, at, level.getBlockState(at));
            });
        if (nearby >= b.maxPerArea()) {
            return "area limit (" + nearby + " blocks within " + b.areaRadius() + ")";
        }
        if (EventHooks.onBlockPlace(mob, BlockSnapshot.create(dimension, level, cell), Direction.UP)) {
            return "vetoed by an event handler";
        }
        if (clear) {
            level.destroyBlock(cell, s.dropItems(), mob);
        }
        if (!level.setBlock(cell, placed, 3)) {
            return "the block was not set";
        }
        PlacedBlocks.add(dimension, cell.asLong(), placed, level.getGameTime());
        mob.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, cell, placed.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
        level.gameEvent(GameEvent.BLOCK_PLACE, cell, GameEvent.Context.of(mob, placed));
        return null;
    }

    /** Room for a mob: no collision shape and no fluid. */
    static boolean isFree(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    /**
     * Something small that a climbing mob may destroy to put its block there: it has no collision shape and no block entity (so no
     * signs), is no harder than a rail, and is not protected from the breaking zombies. Flowers, saplings, crops, torches, rails,
     * redstone dust, buttons and pressure plates.
     */
    public static boolean isFragile(Level level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !state.hasBlockEntity() && state.getCollisionShape(level, pos).isEmpty()
            && state.getDestroySpeed(level, pos) <= FRAGILE_MAX_HARDNESS && !BlockBreaking.isProtected(BlockBreaking.state(), state, level, pos);
    }

    /**
     * Whether {@code current} at {@code pos} is still a block a mob placed there. The block counts, not its exact state, and dirt that
     * grass or mycelium grew on is still that dirt.
     */
    public static boolean isStillPlaced(Level level, BlockPos pos, BlockState current) {
        return PlacedBlocks.isStillPlaced(level.dimension(), pos.asLong(), current, (recorded, now) -> {
            BlockState was = (BlockState) recorded;
            BlockState is = (BlockState) now;
            return is.is(was.getBlock()) || was.is(Blocks.DIRT) && (is.is(Blocks.GRASS_BLOCK) || is.is(Blocks.MYCELIUM));
        });
    }

    /** Removes the blocks whose lifetime is over. Only loaded chunks are read; a block in an unloaded chunk waits until it loads. */
    private static void removeExpired(MinecraftServer server) {
        State b = state;
        if (!b.enabled() || b.lifetimeTicks() <= 0 || PlacedBlocks.isEmpty()) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            List<Long> old = PlacedBlocks.expired(level.dimension(), level.getGameTime(), b.lifetimeTicks());
            for (long pos : old) {
                BlockPos at = BlockPos.of(pos);
                if (!level.hasChunkAt(at)) {
                    continue;
                }
                if (isStillPlaced(level, at, level.getBlockState(at))) {
                    level.destroyBlock(at, false);
                }
                PlacedBlocks.remove(level.dimension(), pos);
            }
        }
    }

    /** Hooks the rebuild events, the goal's installation and the lifetime check. Called once from the mod constructor. */
    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            PlacedBlocks.clearAll(); // positions from another world mean nothing here
            rebuild();
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> PlacedBlocks.clearAll());
        ConfigReload.register(modBus, BlockBuilding::rebuild);
        // Like the breaking goal: added whatever the switch says (the goal checks it), only to mobs of the breakers list.
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof PathfinderMob mob
                && BlockBreaking.state().breakers().contains(mob.getType()) && ClimbGoal.of(mob) == null && BridgeGoal.of(mob) == null && CoverGoal.of(mob) == null) {
                Budget budget = new Budget(); // shared: the three tactics draw on the same maxBlocksPerMob
                mob.goalSelector.addGoal(3, new ClimbGoal(mob, budget));
                mob.goalSelector.addGoal(3, new BridgeGoal(mob, budget));
                mob.goalSelector.addGoal(3, new CoverGoal(mob, budget));
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % LIFETIME_CHECK_INTERVAL == 0) {
                removeExpired(e.getServer());
            }
        });
    }

    private BlockBuilding() {}
}
