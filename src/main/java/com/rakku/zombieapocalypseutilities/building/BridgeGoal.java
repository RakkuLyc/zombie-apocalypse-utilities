package com.rakku.zombieapocalypseutilities.building;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.breaking.AimMemory;
import com.rakku.zombieapocalypseutilities.breaking.BlockBreaking;
import com.rakku.zombieapocalypseutilities.core.DayClock;
import com.rakku.zombieapocalypseutilities.core.StandingCell;
import com.rakku.zombieapocalypseutilities.core.StandingStill;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Bridge: a mob stuck at the edge of a gap that the pathfinding refuses to cross places a block on the floor cell in front of
 * it, walks onto it and does it again, until the floor ahead is firm or the bridge is {@code maxBridgeLength} blocks long.
 *
 * <p>It acts when all of this is true: the module and {@code bridge} are on, the mob is in {@code breakers}, the world has reached
 * {@code buildStartDay}, the mob has placed fewer than {@code maxBlocksPerMob} blocks, it has a target (or remembers one), the
 * target's feet are within 1.25 blocks above or below the mob's and more than 2 blocks away sideways, the mob has stayed within half
 * a block of one spot for {@code stuckTicks}, stands on the ground and not in water, and in front of it, along the longer horizontal
 * axis towards the target, the two cells at its feet and head level are free of blocks and fluids and the column below holds no
 * water and no solid floor within 2 blocks of drop (lava anywhere in it counts as no floor). Standing still at the edge is what shows that
 * the pathfinding did not take the mob down; see {@link #decide}.
 *
 * <p>While it runs the goal drives the mob: it stops the navigation and holds the move control on the mob's own spot, and after a
 * block is placed it walks the mob onto it (the attack goal would otherwise steer it off a one-block-wide bridge). A block that the
 * mob does not step onto within 2 seconds counts as a failure; three failures in a row end the goal for 5 seconds.
 * All timing uses the level's game time; nothing here loads a chunk.
 */
public final class BridgeGoal extends Goal {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double MAX_RISE = 1.25;
    private static final double MAX_DROP = -1.25;
    /** Squared horizontal distance to the target beyond which a bridge is worth building (and below which the mob is nearly there). */
    private static final double MIN_HORIZONTAL_SQR = 2.0 * 2.0;
    /** How far down the column ahead is read for water and lava. */
    private static final int SCAN_DEPTH = 16;
    /**
     * A solid block this many cells down or less, counting the floor level itself as 1, means no bridge: a drop of up to 2 blocks,
     * which a mob always jumps. A drop of 3 is bridged by a mob that stands stuck at it: measured, zombies go down some of those
     * and stay at the edge of others (a pit one block wide, or two with the target close behind).
     */
    private static final int SAFE_DROP = 3;
    private static final int WALK_LIMIT = 40;
    private static final int MAX_FAILURES = 3;
    private static final int RETRY_DELAY = 100;

    private final PathfinderMob mob;
    private final Budget budget;
    private final AimMemory memory = new AimMemory();
    private final StandingStill still = new StandingStill();
    private int failures;
    private long retryAt;
    private long nextPlaceAt;
    private int length;
    @Nullable private BlockPos walkTo;
    private long walkDeadline;

    public BridgeGoal(PathfinderMob mob, Budget budget) {
        this.mob = mob;
        this.budget = budget;
    }

    /** The goal installed on a mob, or null. */
    @Nullable
    public static BridgeGoal of(PathfinderMob mob) {
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof BridgeGoal goal) {
                return goal;
            }
        }
        return null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    private boolean allowed(BlockBuilding.State b, BlockBreaking.State s, Level level) {
        return b.enabled() && b.bridge() && s.breakers().contains(mob.getType()) && budget.placed() < b.maxPerMob()
            && DayClock.currentDay(level) >= b.startDay();
    }

    /** The target is roughly level with the mob and not yet close: the case a bridge is for. */
    private boolean targetAcross(Vec3 aim) {
        double rise = memory.lastFeetY() - mob.getY();
        double dx = aim.x - mob.getX();
        double dz = aim.z - mob.getZ();
        return rise <= MAX_RISE && rise >= MAX_DROP && dx * dx + dz * dz > MIN_HORIZONTAL_SQR;
    }

    @Override
    public boolean canUse() {
        BlockBuilding.State b = BlockBuilding.state();
        BlockBreaking.State s = BlockBreaking.state();
        Level level = mob.level();
        if (!allowed(b, s, level)) {
            return false;
        }
        long now = level.getGameTime();
        if (now < retryAt) {
            return false;
        }
        Vec3 aim = memory.aim(mob, now, s.memoryTicks());
        if (aim == null || !targetAcross(aim)) {
            still.clear();
            return false;
        }
        Vec3 pos = mob.position();
        if (still.restartIfMoved(pos.x, pos.z, now)) {
            return false;
        }
        if (still.ticks(now) < s.stuckTicks() || !mob.onGround() || mob.isInWater()) {
            return false;
        }
        if (isPlacedFloorBelow() && length >= b.maxBridgeLength()) {
            return false; // at the end of a bridge that has reached its length
        }
        return b.blockFor(level) != null && floorToBridge(level, aim) != null;
    }

    @Override
    public boolean canContinueToUse() {
        BlockBuilding.State b = BlockBuilding.state();
        BlockBreaking.State s = BlockBreaking.state();
        Level level = mob.level();
        if (!mob.isAlive() || failures >= MAX_FAILURES || !allowed(b, s, level) || length >= b.maxBridgeLength()) {
            return false;
        }
        Vec3 aim = memory.aim(mob, level.getGameTime(), s.memoryTicks());
        if (aim == null || !targetAcross(aim)) {
            return false;
        }
        return walkTo != null || floorToBridge(level, aim) != null;
    }

    @Override
    public void start() {
        debug("starts at " + mob.blockPosition() + ", placed " + budget.placed());
        failures = 0;
        walkTo = null;
        nextPlaceAt = 0;
        length = isPlacedFloorBelow() ? length : 0;
    }

    @Override
    public void stop() {
        debug("stops, bridge " + length + " blocks, failures " + failures);
        if (failures >= MAX_FAILURES) {
            retryAt = mob.level().getGameTime() + RETRY_DELAY;
        }
        failures = 0;
        walkTo = null;
        still.clear();
    }

    @Override
    public void tick() {
        Level level = mob.level();
        long now = level.getGameTime();
        BlockBuilding.State b = BlockBuilding.state();
        mob.getNavigation().stop();
        if (walkTo != null) {
            if (mob.onGround() && StandingCell.of(mob).below().equals(walkTo)) {
                walkTo = null;
            } else if (now > walkDeadline) {
                failures++;
                debug("did not get onto the new block at " + walkTo);
                walkTo = null;
                return;
            } else {
                mob.getMoveControl().setWantedPosition(walkTo.getX() + 0.5, walkTo.getY() + 1.0, walkTo.getZ() + 0.5, 1.0);
                return;
            }
        }
        // the attack goal would steer the mob off the bridge: hold it on its spot until the next block is due
        mob.getMoveControl().setWantedPosition(mob.getX(), mob.getY(), mob.getZ(), 0.0);
        if (!mob.onGround() || now < nextPlaceAt) {
            return;
        }
        if (!isPlacedFloorBelow()) {
            length = 0; // standing on ground that was not placed by a mob: a new bridge
        }
        Vec3 aim = memory.lastPos();
        BlockPos floor = aim == null ? null : floorToBridge(level, aim);
        if (floor == null) {
            return;
        }
        nextPlaceAt = now + b.bridgeIntervalTicks();
        String refused = BlockBuilding.place(mob, level, floor);
        if (refused == null) {
            budget.spend();
            length++;
            failures = 0;
            walkTo = floor;
            walkDeadline = now + WALK_LIMIT;
        } else {
            failures++;
        }
        debug("bridge at " + floor + ": " + (refused == null ? "placed (" + length + " in this bridge, " + budget.placed() + " by this mob)" : "refused: " + refused));
    }

    /** Whether the block that holds the mob up was placed by a mob and is still there. */
    private boolean isPlacedFloorBelow() {
        BlockPos below = StandingCell.of(mob).below();
        return BlockBuilding.isStillPlaced(mob.level(), below, mob.level().getBlockState(below));
    }

    /**
     * The floor cell in front of the mob (one step along the longer horizontal axis towards {@code aim}) where a block should go, or
     * null when no bridge is needed or possible (see {@link #decide}). Public for the tests.
     */
    @Nullable
    public BlockPos floorToBridge(Level level, Vec3 aim) {
        double dx = aim.x - mob.getX();
        double dz = aim.z - mob.getZ();
        int stepX = 0;
        int stepZ = 0;
        if (Math.abs(dx) >= Math.abs(dz)) {
            stepX = dx > 0.0 ? 1 : -1;
        } else {
            stepZ = dz > 0.0 ? 1 : -1;
        }
        return decide(level, StandingCell.of(mob), stepX, stepZ);
    }

    /**
     * The decision itself, on the world only: {@code feet} is the cell the mob stands in, the cell ahead is one step away. The two cells
     * at the feet and head level there must be free of blocks and fluids. Then the column under the cell ahead is read, up to
     * {@link #SCAN_DEPTH} cells: <b>water</b> anywhere means no bridge (a pool to land in); <b>lava</b> anywhere means a bridge, whatever
     * lies below it (the pathfinding never steps into lava); a solid block within {@link #SAFE_DROP} cells means no bridge (see
     * there); nothing in that range, or a floor farther down, means a bridge. Returns the floor cell.
     *
     * <p>The floor farther down than {@link #SAFE_DROP} is accepted because the mob is only asked after it has stood still at the edge
     * for {@code stuckTicks}: that is the evidence that the pathfinding did not take it down. Measured (stage 6b, Normal, target across a
     * gap of 3, 5 blocks away): a floor 3 below is dived into; a floor 6, 9 or 12 below, all within what {@code getMaxFallDistance()}
     * accepts, leaves the zombie at the edge, because the path ends at the node closest to the target and the bottom of a deep hole is
     * farther from it than the edge. So the fall distance cannot decide this.
     */
    @Nullable
    public static BlockPos decide(Level level, BlockPos feet, int stepX, int stepZ) {
        BlockPos ahead = feet.offset(stepX, 0, stepZ);
        BlockPos.MutableBlockPos cell = ahead.mutable();
        if (!level.hasChunkAt(cell) || !BlockBuilding.isFree(level, cell) || !BlockBuilding.isFree(level, cell.move(0, 1, 0))) {
            return null;
        }
        for (int k = 1; k <= SCAN_DEPTH; k++) {
            cell.set(ahead.getX(), ahead.getY() - k, ahead.getZ());
            if (level.isOutsideBuildHeight(cell)) {
                break; // nothing below
            }
            if (!level.hasChunkAt(cell)) {
                return null;
            }
            BlockState state = level.getBlockState(cell);
            if (state.getFluidState().is(FluidTags.WATER)) {
                return null; // a pool to land in
            }
            if (state.getFluidState().is(FluidTags.LAVA)) {
                break; // no floor, whatever is below
            }
            if (!state.getCollisionShape(level, cell).isEmpty()) {
                return k <= SAFE_DROP ? null : ahead.below(); // a drop vanilla jumps, or a floor too far down for the mob to have gone
            }
        }
        return ahead.below();
    }

    private void debug(String what) {
        if (BlockBreaking.state().debugLog()) {
            LOGGER.info("[blockBuilding] {} #{}: {}", mob.getType().getDescriptionId(), mob.getId(), what);
        }
    }
}
