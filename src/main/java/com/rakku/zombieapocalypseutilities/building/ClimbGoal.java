package com.rakku.zombieapocalypseutilities.building;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.breaking.AimMemory;
import com.rakku.zombieapocalypseutilities.breaking.BlockBreaking;
import com.rakku.zombieapocalypseutilities.core.DayClock;
import com.rakku.zombieapocalypseutilities.core.StandingCell;
import com.rakku.zombieapocalypseutilities.core.StandingStill;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Climb: a mob stuck below a target that is above it jumps and, at the top of the jump, places a block in the cell it jumped from,
 * then lands on it and does it again: a pillar, as a player does.
 *
 * <p>It acts when all of this is true: the module and {@code climb} are on, the mob is in {@code breakers}, the world has reached
 * {@code buildStartDay}, the mob has a target (or remembers one, as the breaking goal does), the target's feet are more than one block above
 * its feet and less than 1.5 blocks away horizontally (so it does not overlap the breaking goal's staircase, which works from 0.75
 * blocks away and does not need the target to be right above), it has stayed within half a block of one spot for {@code stuckTicks},
 * it stands on the ground, and there is room: the cell above its head is free. Something fragile standing in the cell (a flower, a
 * torch) is broken to make way ({@link BlockBuilding#isFragile}). It stops when it has
 * placed {@code maxBlocksPerMob} blocks (all tactics together; the count restarts when the mob is loaded again), when the target's feet are no longer more than a block
 * above it (it then steps up by itself), or after three jumps in a row that placed nothing (it waits 5 seconds then).
 *
 * <p>The goal has no flags. It stops the mob's navigation on every tick it runs, so that the attack goal does not carry it
 * sideways during the jump. All timing uses the level's game time; nothing here loads a chunk.
 */
public final class ClimbGoal extends Goal {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The target's feet must be at least this much above the mob's feet: more than one block (a jump takes a mob up 1.25 and onto a 1-block step), so a slab and a block count. */
    private static final double NEEDED_RISE = 1.25;
    private static final double START_HORIZONTAL_SQR = 1.5 * 1.5;
    private static final double KEEP_HORIZONTAL_SQR = 2.0 * 2.0;
    /** The mob's box must be this far above the top of the cell before the block goes in (a hair, for the rounding of the physics). */
    private static final double CLEARANCE = 0.01;
    /** Ticks after which a jump that did not get high enough is given up. */
    private static final int JUMP_LIMIT = 24;
    private static final int MAX_FAILURES = 3;
    private static final int RETRY_DELAY = 100;

    private final PathfinderMob mob;
    private final AimMemory memory = new AimMemory();
    private final Budget budget;
    private final StandingStill still = new StandingStill();
    private int failures;
    private long retryAt;
    private boolean airborne;
    private int cellY;
    private long jumpedAt;

    public ClimbGoal(PathfinderMob mob, Budget budget) {
        this.mob = mob;
        this.budget = budget;
    }

    /** The goal installed on a mob, or null. */
    @Nullable
    public static ClimbGoal of(PathfinderMob mob) {
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof ClimbGoal goal) {
                return goal;
            }
        }
        return null;
    }

    /** How many blocks this mob has placed, by any tactic (for the tests). */
    public int placedCount() {
        return budget.placed();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    private boolean allowed(BlockBuilding.State b, BlockBreaking.State s, Level level) {
        return b.enabled() && b.climb() && s.breakers().contains(mob.getType()) && budget.placed() < b.maxPerMob()
            && DayClock.currentDay(level) >= b.startDay();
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
        if (aim == null) {
            still.clear();
            return false;
        }
        double dx = aim.x - mob.getX();
        double dz = aim.z - mob.getZ();
        if (memory.lastFeetY() - mob.getY() < NEEDED_RISE || dx * dx + dz * dz >= START_HORIZONTAL_SQR) {
            still.clear(); // not below the target: the standing-still count starts again when it is
            return false;
        }
        Vec3 pos = mob.position();
        if (still.restartIfMoved(pos.x, pos.z, now)) {
            return false;
        }
        if (still.ticks(now) < s.stuckTicks() || !mob.onGround() || mob.isInWater()) {
            return false;
        }
        if (memory.lastTarget() != null && mob.isWithinMeleeAttackRange(memory.lastTarget())) {
            return false;
        }
        return roomToJump(level, StandingCell.of(mob)) && b.blockFor(level) != null;
    }

    @Override
    public boolean canContinueToUse() {
        BlockBuilding.State b = BlockBuilding.state();
        BlockBreaking.State s = BlockBreaking.state();
        Level level = mob.level();
        if (!mob.isAlive() || failures >= MAX_FAILURES || !allowed(b, s, level)) {
            return false;
        }
        Vec3 aim = memory.aim(mob, level.getGameTime(), s.memoryTicks());
        if (aim == null) {
            return false;
        }
        double dx = aim.x - mob.getX();
        double dz = aim.z - mob.getZ();
        // in the air the height of the cell jumped from counts, not the height reached by the jump, or the goal would end at the top of each jump
        double base = airborne ? cellY : mob.getY();
        boolean keep = memory.lastFeetY() - base >= NEEDED_RISE && dx * dx + dz * dz < KEEP_HORIZONTAL_SQR;
        if (!keep) {
            debug("ends: rise " + (memory.lastFeetY() - base) + ", horizontal^2 " + (dx * dx + dz * dz) + ", mob " + mob.position());
        }
        return keep;
    }

    @Override
    public void start() {
        debug("starts at " + mob.blockPosition() + ", placed " + budget.placed());
        airborne = false;
        failures = 0;
    }

    @Override
    public void stop() {
        debug("stops, placed " + budget.placed() + ", failures " + failures);
        if (failures >= MAX_FAILURES) {
            retryAt = mob.level().getGameTime() + RETRY_DELAY;
        }
        airborne = false;
        failures = 0;
        still.clear();
    }

    @Override
    public void tick() {
        Level level = mob.level();
        long now = level.getGameTime();
        mob.getNavigation().stop();
        // stopping the navigation does not stop the move control, which keeps walking to the last waypoint: hold the mob in place
        mob.getMoveControl().setWantedPosition(mob.getX(), mob.getY(), mob.getZ(), 0.0);
        Vec3 aim = memory.lastPos();
        if (aim != null) {
            mob.getLookControl().setLookAt(aim);
        }
        if (!airborne) {
            if (mob.onGround()) {
                BlockPos feet = StandingCell.of(mob);
                if (!roomToJump(level, feet)) {
                    failures++;
                    debug("no room above the head at " + feet);
                    return;
                }
                cellY = feet.getY();
                jumpedAt = now;
                airborne = true;
                mob.getJumpControl().jump();
            }
            return;
        }
        if (mob.getBoundingBox().minY >= cellY + 1.0 + CLEARANCE) {
            airborne = false;
            BlockPos cell = new BlockPos(Mth.floor(mob.getX()), cellY, Mth.floor(mob.getZ()));
            String refused = BlockBuilding.place(mob, level, cell, true); // a flower or a torch at the feet gives way
            if (refused == null) {
                budget.spend();
                failures = 0;
            } else {
                failures++;
            }
            if (BlockBreaking.state().debugLog()) {
                LOGGER.info("[blockBuilding] {} climb at {}: {}", mob.getType().getDescriptionId(), cell,
                    refused == null ? "placed (" + budget.placed() + " so far)" : "refused: " + refused);
            }
        } else if (now - jumpedAt >= JUMP_LIMIT || (mob.onGround() && now - jumpedAt >= 3)) {
            airborne = false; // the jump did not get high enough (a low ceiling, a slab, a push)
            failures++;
            debug("the jump from cell y " + cellY + " did not rise above it: y " + mob.getY() + ", on ground " + mob.onGround());
        }
    }

    private void debug(String what) {
        if (BlockBreaking.state().debugLog()) {
            LOGGER.info("[blockBuilding] {} #{}: {}", mob.getType().getDescriptionId(), mob.getId(), what);
        }
    }

    /**
     * The cell above the mob's head must be free: standing on the new block the mob fills the cells one and two above its present
     * feet cell. It only saves jumps that cannot work (a roof two cells above the feet stops the jump by itself, so no test can tell
     * the check from its absence); it does not ask for more, since a mob under a roof three cells up can still climb one block.
     */
    private static boolean roomToJump(Level level, BlockPos feet) {
        BlockPos cell = feet.above(2);
        return level.hasChunkAt(cell) && level.getBlockState(cell).getCollisionShape(level, cell).isEmpty();
    }
}
