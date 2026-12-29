package com.rakku.zombieapocalypseutilities.building;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.breaking.BlockBreaking;
import com.rakku.zombieapocalypseutilities.core.DayClock;
import com.rakku.zombieapocalypseutilities.core.StandingCell;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import org.slf4j.Logger;

/**
 * Cover: a mob chasing a target looks at the next {@link #LOOKAHEAD} nodes of the path its navigation already computed. Where one of
 * them is a danger (a block of the tag {@code zombieapocalypseutilities:zombie_danger}: fire, soul fire and the magma block by
 * default), it places the block of its dimension on that node's cell before stepping there: a fire is replaced, and a magma floor gets
 * the block on top. The mob then hops onto it, one block up, as it does onto any one-block step. It never drives the mob; it only
 * places, at most one block every {@code coverIntervalTicks}.
 *
 * <p>Measured in vanilla (stage 6c, Normal, a one-block-wide corridor): a zombie walks through fire (lost 8.8 of 20 health), magma,
 * a campfire and a wither rose without stopping, and stops in front of a cactus, a sweet berry bush, powder snow and lava; the
 * pathfinding gives fire, magma and a lit campfire a cost but no veto. That is why this goal watches the path and not whether the mob is
 * stuck, and why it cannot help with what stops the mob (the breaking goal can break a cactus, not a berry bush). A danger that is not a floor
 * and is not replaceable (a campfire, a cactus) is left alone.
 *
 * <p>It acts when all of this is true: the module and {@code cover} are on, the mob is in {@code breakers}, the world has reached
 * {@code buildStartDay}, the mob has placed fewer than {@code maxBlocksPerMob} blocks, it has a live target and a path, and the cell
 * of one of the next nodes is a danger as above with room (two cells) above it for the mob to stand on the new block.
 * All timing uses the level's game time; nothing here loads a chunk.
 */
public final class CoverGoal extends Goal {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The block tag of the dangers; editable by a datapack. */
    public static final TagKey<Block> DANGER = TagKey.create(
        Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ZombieApocalypseUtilities.MOD_ID, "zombie_danger"));
    /** How many nodes of the path, from the next one, are looked at. */
    private static final int LOOKAHEAD = 3;

    private final PathfinderMob mob;
    private final Budget budget;
    private long nextAt;
    @Nullable private BlockPos pending;

    public CoverGoal(PathfinderMob mob, Budget budget) {
        this.mob = mob;
        this.budget = budget;
    }

    /** The goal installed on a mob, or null. */
    @Nullable
    public static CoverGoal of(PathfinderMob mob) {
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof CoverGoal goal) {
                return goal;
            }
        }
        return null;
    }

    @Override
    public boolean canUse() {
        BlockBuilding.State b = BlockBuilding.state();
        Level level = mob.level();
        if (!b.enabled() || !b.cover() || !BlockBreaking.state().breakers().contains(mob.getType())
            || budget.placed() >= b.maxPerMob() || DayClock.currentDay(level) < b.startDay()) {
            return false;
        }
        if (level.getGameTime() < nextAt || mob.getTarget() == null || !mob.getTarget().isAlive() || b.blockFor(level) == null) {
            return false;
        }
        pending = coverCell(level, mob.getNavigation().getPath(), StandingCell.of(mob));
        return pending != null;
    }

    @Override
    public boolean canContinueToUse() {
        return false;
    }

    @Override
    public void start() {
        Level level = mob.level();
        BlockPos cell = pending;
        pending = null;
        if (cell == null) {
            return;
        }
        BlockBuilding.State b = BlockBuilding.state();
        nextAt = level.getGameTime() + b.coverIntervalTicks();
        String refused = BlockBuilding.place(mob, level, cell);
        if (refused == null) {
            budget.spend();
        }
        debug("cover at " + cell + ": " + (refused == null ? "placed (" + budget.placed() + " by this mob)" : "refused: " + refused));
    }

    /**
     * The cell to fill, or null: the first of the next {@link #LOOKAHEAD} nodes of {@code path}, not the cell the mob stands in, whose
     * cell holds a danger that {@link #target} accepts. Public for the tests.
     */
    @Nullable
    public static BlockPos coverCell(Level level, @Nullable Path path, BlockPos own) {
        if (path == null || path.isDone()) {
            return null;
        }
        int end = Math.min(path.getNodeCount(), path.getNextNodeIndex() + LOOKAHEAD);
        for (int i = path.getNextNodeIndex(); i < end; i++) {
            Node node = path.getNode(i);
            BlockPos cell = new BlockPos(node.x, node.y, node.z);
            if (cell.equals(own)) {
                continue;
            }
            if (!level.hasChunkAt(cell) || !level.hasChunkAt(cell.below())) {
                return null;
            }
            BlockPos target = target(level, cell);
            if (target != null) {
                return target;
            }
        }
        return null;
    }

    /**
     * Where to put the block for the path node at {@code cell}, or null when there is nothing to cover or no room. On the world only.
     * <ul>
     *   <li>fire (a tag block that can be replaced) <b>in the cell</b>: the block replaces it;</li>
     *   <li>a tag block with a collision shape (magma) <b>as the floor</b>, with the cell free or replaceable: the block goes in the cell, on top of it;</li>
     *   <li>a tag block that can be replaced (fire) <b>as the floor</b>: the node hangs one level above a fire the mob will step down into (the pathfinding
     *       treats a cell without collision as ground level, measured: after hopping onto a block the next nodes of a strip of fire are one level too high),
     *       so the block replaces that fire.</li>
     * </ul>
     * In every case the two cells above the new block must be free of collision and fluids, so that the mob can stand on it.
     * Anything else that is in the tag (a block that is neither replaceable nor a floor, such as magma in the cell itself) is left alone.
     */
    @Nullable
    public static BlockPos target(Level level, BlockPos cell) {
        BlockState feet = level.getBlockState(cell);
        BlockPos below = cell.below();
        BlockState floor = level.getBlockState(below);
        BlockPos target = null;
        if (feet.is(DANGER) && feet.canBeReplaced()) {
            target = cell;
        } else if (floor.is(DANGER)) {
            if (!floor.getCollisionShape(level, below).isEmpty()) {
                if (feet.isAir() || feet.canBeReplaced()) {
                    target = cell;
                }
            } else if (floor.canBeReplaced()) {
                target = below;
            }
        }
        if (target == null) {
            return null;
        }
        BlockPos top = target.above();
        return BlockBuilding.isFree(level, top) && BlockBuilding.isFree(level, top.above()) ? target : null;
    }

    private void debug(String what) {
        if (BlockBreaking.state().debugLog()) {
            LOGGER.info("[blockBuilding] {} #{}: {}", mob.getType().getDescriptionId(), mob.getId(), what);
        }
    }
}
