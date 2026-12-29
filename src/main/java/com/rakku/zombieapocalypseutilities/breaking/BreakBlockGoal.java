package com.rakku.zombieapocalypseutilities.breaking;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.building.BlockBuilding;
import com.rakku.zombieapocalypseutilities.core.DayClock;
import com.rakku.zombieapocalypseutilities.core.StandingCell;
import com.rakku.zombieapocalypseutilities.core.StandingStill;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.EventHooks;
import org.slf4j.Logger;

/**
 * Breaks the block in the way of a mob that is stuck on its way to a target, a little at a time.
 *
 * <p>The goal has no movement or look flags, so it never competes with the mob's other goals; it only watches.
 * It acts when all of this is true: the module is on and the mob is in the {@code breakers} list, the world has
 * reached {@code breakStartDay}, the mob has a target (or had one in the last {@code targetMemorySeconds}), it has
 * stayed within half a block of one spot for {@code stuckTicks}, it cannot already hit the target (within reach and in
 * sight), and a breakable solid block touches the mob's hitbox stretched one step towards the target.
 *
 * <p>All timing uses the level's game time, because vanilla runs {@code canUse} only every second tick and runs
 * {@code tick} on the odd ticks only if {@link #requiresUpdateEveryTick()} says so. Nothing here loads a chunk:
 * every block read is preceded by {@code hasChunkAt}.
 */
public final class BreakBlockGoal extends Goal {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Squared distance from the mob to the centre of the block it is breaking; beyond it the mob gave up or was pushed away. */
    private static final double REACH_SQR = 3.0 * 3.0;
    /** The target is this much higher (or lower) than the mob when the block above (below) is the one in the way. */
    private static final double DIG_UP_DY = 2.6;
    private static final double DIG_DOWN_DY = -1.0;
    private static final double VERTICAL_RANGE_SQR = 1.5 * 1.5;
    /** The target is at least this much higher than the mob (aim point against the mob's feet): the mob builds a staircase instead of a tunnel. */
    private static final double STAIR_DY = 1.5;
    /** Closer than this (squared, horizontally) to a target above it, the mob digs straight up instead. */
    private static final double STAIR_MIN_HORIZONTAL_SQR = 0.75 * 0.75;
    private static final double STEP = 0.7;
    /** A thin block (pane, bars, fence) in the next cell may be out of the first look's reach: a second look goes this far. */
    private static final double THIN_STEP = 1.2;

    private final PathfinderMob mob;

    // what the mob is after: the live target, or the last one seen
    private final AimMemory memory = new AimMemory();
    // standing still
    private final StandingStill still = new StandingStill();
    // the block being broken
    @Nullable private BlockPos digPos;
    @Nullable private BlockState digState;
    private long nextHitTime;
    @Nullable private BlockPos crackPos;
    private int crackStage = -1;

    public BreakBlockGoal(PathfinderMob mob) {
        this.mob = mob;
    }

    /** The goal installed on a mob, or null. */
    @Nullable
    public static BreakBlockGoal of(PathfinderMob mob) {
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof BreakBlockGoal goal) {
                return goal;
            }
        }
        return null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        BlockBreaking.State s = BlockBreaking.state();
        if (!s.enabled() || !s.breakers().contains(mob.getType())) {
            return false;
        }
        Level level = mob.level();
        long now = level.getGameTime();
        Vec3 aim = aimPoint(now, s);
        if (aim == null) {
            return false;
        }
        Vec3 pos = mob.position();
        if (still.restartIfMoved(pos.x, pos.z, now)) {
            return false;
        }
        if (DayClock.currentDay(level) < s.startDay()) {
            return false;
        }
        LivingEntity target = memory.lastTarget();
        // in reach and in sight is fighting, not being stuck (a target in reach behind a pane or a wall cannot be hit)
        if (target != null && mob.isWithinMeleeAttackRange(target) && mob.getSensing().hasLineOfSight(target)) {
            still.restart(pos.x, pos.z, now);
            return false;
        }
        if (still.ticks(now) < s.stuckTicks()) {
            // Still counting. A mob that has already lost its target would stroll away from the wall before the count
            // ends (the random stroll goal starts about once in 120 checks), so it is held in place while a block is in its way.
            if (mob.getTarget() == null && !mob.getNavigation().isDone() && findBlock(level, aim, s, false) != null) {
                mob.getNavigation().stop();
            }
            return false;
        }
        BlockPos choice = findBlock(level, aim, s, true);
        if (choice == null) {
            return false;
        }
        digPos = choice;
        digState = level.getBlockState(choice);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        BlockBreaking.State s = BlockBreaking.state();
        if (!s.enabled() || !s.breakers().contains(mob.getType()) || !mob.isAlive() || digPos == null || digState == null) {
            return false;
        }
        Level level = mob.level();
        long now = level.getGameTime();
        return aimPoint(now, s) != null
            && DayClock.currentDay(level) >= s.startDay()
            && level.hasChunkAt(digPos)
            && level.getBlockState(digPos) == digState
            && mob.distanceToSqr(Vec3.atCenterOf(digPos)) <= REACH_SQR;
    }

    @Override
    public void start() {
        nextHitTime = mob.level().getGameTime();
        if (BlockBreaking.state().debugLog() && digPos != null) {
            LOGGER.info("[blockBreaking] {} starts breaking {} at {}", mob.getType().getDescriptionId(), digState, digPos);
        }
    }

    @Override
    public void stop() {
        clearCrack();
        digPos = null;
        digState = null;
    }

    @Override
    public void tick() {
        BlockPos pos = digPos;
        BlockState block = digState;
        if (pos == null || block == null) {
            return;
        }
        Level level = mob.level();
        long now = level.getGameTime();
        if (mob.getTarget() == null) {
            // digging towards a remembered target: keep still, so a random stroll does not walk the mob away from the block
            mob.getNavigation().stop();
        }
        if (now < nextHitTime) {
            return;
        }
        BlockBreaking.State s = BlockBreaking.state();
        nextHitTime = now + s.hitIntervalTicks();
        if (!mayBreak(s, level, pos, block, true)) {
            digPos = null; // canContinueToUse ends the goal on this tick
            return;
        }
        mob.getLookControl().setLookAt(Vec3.atCenterOf(pos));
        mob.swing(InteractionHand.MAIN_HAND);
        double amount = BreakMath.damage(s.damagePerHit(), BreakMath.volumeRatio(mob.getBbWidth(), mob.getBbHeight()),
            mob.getMainHandItem().getDestroySpeed(block));
        int life = BreakMath.life(block.getDestroySpeed(level, pos), s.hardnessExponent(), s.lifeMultiplier());
        double total = BlockDamage.add(level.dimension(), pos.asLong(), block, amount, now,
            BreakMath.expiry(s.expiryTicks(), s.hitIntervalTicks()));
        if (total >= life) {
            clearCrack();
            BlockDamage.clear(level.dimension(), pos.asLong());
            boolean broken = level.destroyBlock(pos, s.dropItems(), mob);
            if (s.debugLog()) {
                LOGGER.info("[blockBreaking] {} broke {} at {} (life {}, broken={})", mob.getType().getDescriptionId(), block, pos, life, broken);
            }
            digPos = null;
            Vec3 seen = memory.lastPos();
            if (broken && mob.getTarget() == null && seen != null) {
                // the target is out of sight: walk towards where it was seen, through the hole
                mob.getNavigation().moveTo(seen.x, seen.y, seen.z, 1.0);
            }
        } else {
            int stage = BreakMath.stage(total, life);
            if (stage != crackStage || !pos.equals(crackPos)) {
                level.destroyBlockProgress(mob.getId(), pos, stage);
                crackPos = pos;
                crackStage = stage;
            }
        }
    }

    /** Removes the crack this mob drew, if any. Also called when the mob leaves the level. */
    public void clearCrack() {
        if (crackPos != null) {
            mob.level().destroyBlockProgress(mob.getId(), crackPos, -1);
            crackPos = null;
            crackStage = -1;
        }
    }

    /** The place the mob is trying to reach: its target now, or where the target was last seen (for the memory time). */
    @Nullable
    private Vec3 aimPoint(long now, BlockBreaking.State s) {
        Vec3 aim = memory.aim(mob, now, s.memoryTicks());
        if (aim == null) {
            still.clear(); // no target: the standing-still count starts again when there is one
        }
        return aim;
    }

    /** Vanilla's door and grief rules, applied to this mob. mobGriefing is only asked when the config says so. */
    private boolean mayBreak(BlockBreaking.State s, Level level, BlockPos pos, BlockState block, boolean askEvents) {
        pos = pos.immutable(); // the callers walk a mutable cursor, and the events hand the position to other mods
        if (BlockBreaking.isProtected(s, block, level, pos)) {
            return false;
        }
        if (BlockBuilding.isStillPlaced(level, pos, block)) {
            return false; // a block a mob placed (a pillar, a bridge, a cover): zombies do not chew each other's work
        }
        if (!askEvents) {
            return true; // the cheap check: used only to decide whether a block is in the mob's way, not to break it
        }
        if (s.respectMobGriefing() && !EventHooks.canEntityGrief(level, mob)) {
            return false;
        }
        return block.canEntityDestroy(level, pos, mob) && EventHooks.onEntityDestroyBlock(mob, pos, block);
    }

    /**
     * The solid block that blocks the mob on the way to {@code aim}: the nearest breakable block that touches the mob's
     * hitbox stretched one step sideways towards the aim (along the longer axis), or moved one block up or down when the aim
     * is above or below and close. When a sideways look touches nothing solid, a longer one counts thin blocks only.
     * A look that touches only blocks it may not break ends there, and a block behind one of those (in the same row) is
     * never chosen, so nothing behind a protected block is broken.
     * Only loaded chunks are read. {@code askEvents} false skips the grief and veto events (a cheap look).
     */
    @Nullable
    private BlockPos findBlock(Level level, Vec3 aim, BlockBreaking.State s, boolean askEvents) {
        double dx = aim.x - mob.getX();
        double dz = aim.z - mob.getZ();
        double dy = aim.y - mob.getY();
        double horizontalSqr = dx * dx + dz * dz;
        if (dy >= STAIR_DY && horizontalSqr >= STAIR_MIN_HORIZONTAL_SQR) {
            return findStairBlock(level, dx, dz, s, askEvents);
        }
        Vec3 shift;
        if (dy >= DIG_UP_DY) { // that high and not the staircase above: almost straight overhead
            shift = new Vec3(0.0, 1.0, 0.0);
        } else if (dy <= DIG_DOWN_DY && horizontalSqr < VERTICAL_RANGE_SQR) {
            shift = new Vec3(0.0, -1.0, 0.0);
        } else if (Math.abs(dx) >= Math.abs(dz) && dx != 0.0) {
            shift = new Vec3(Math.signum(dx) * STEP, 0.0, 0.0);
        } else if (dz != 0.0) {
            shift = new Vec3(0.0, 0.0, Math.signum(dz) * STEP);
        } else {
            return null;
        }
        AABB box = standingBox();
        BlockPos found;
        if (shift.y != 0.0) {
            found = look(level, box.move(shift), null, s, askEvents, false);
        } else {
            // stretched, not moved: a narrow mob (a baby) would have a gap in front of it that a pane fits into
            Direction ahead = Direction.getNearest(shift.x, 0.0, shift.z);
            found = look(level, box.expandTowards(shift), ahead, s, askEvents, false);
            if (found == null) {
                found = look(level, box.expandTowards(shift.scale(THIN_STEP / STEP)), ahead, s, askEvents, true);
            }
        }
        return found == NOTHING ? null : found;
    }

    /** The hitbox, from the standing cell up: on a low floor (dirt path, soul sand, mud) it reaches below the neighbouring floor. */
    private AABB standingBox() {
        AABB box = mob.getBoundingBox();
        return box.setMinY(Math.max(box.minY, StandingCell.of(mob).getY()));
    }

    /**
     * The nearest breakable block that touches {@code probe}; null when the probe touches nothing solid, {@link #NOTHING}
     * when it touches only blocks that may not be broken. With {@code thinOnly} full blocks do not count at all.
     */
    @Nullable
    private BlockPos look(Level level, AABB probe, @Nullable Direction ahead, BlockBreaking.State s, boolean askEvents, boolean thinOnly) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        boolean touched = false;
        double bestDistance = Double.MAX_VALUE;
        int minX = BlockPos.containing(probe.minX, 0, 0).getX();
        int maxX = BlockPos.containing(probe.maxX - 1.0E-7, 0, 0).getX();
        int minY = BlockPos.containing(0, probe.minY, 0).getY();
        int maxY = BlockPos.containing(0, probe.maxY - 1.0E-7, 0).getY();
        int minZ = BlockPos.containing(0, 0, probe.minZ).getZ();
        int maxZ = BlockPos.containing(0, 0, probe.maxZ - 1.0E-7).getZ();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.set(x, y, z);
                    if (!level.hasChunkAt(cursor)) {
                        continue;
                    }
                    BlockState block = level.getBlockState(cursor);
                    if (!touches(block.getCollisionShape(level, cursor), cursor, probe)
                        || thinOnly && block.isCollisionShapeFullBlock(level, cursor)) {
                        continue;
                    }
                    touched = true;
                    if (ahead != null && isBehindKeptBlock(level, cursor, ahead, probe, s)) {
                        continue;
                    }
                    double distance = Vec3.atCenterOf(cursor).distanceToSqr(mob.position());
                    if (distance < bestDistance && mayBreak(s, level, cursor, block, askEvents)) {
                        bestDistance = distance;
                        best = cursor.immutable();
                    }
                }
            }
        }
        return best == null && touched ? NOTHING : best;
    }

    /** Whether a block that may not be broken stands between the mob and this cell, in the same row of the probe. */
    private boolean isBehindKeptBlock(Level level, BlockPos cell, Direction ahead, AABB probe, BlockBreaking.State s) {
        Direction back = ahead.getOpposite();
        BlockPos.MutableBlockPos before = cell.mutable().move(back);
        while (probe.intersects(new AABB(before))) {
            if (level.hasChunkAt(before)) {
                BlockState block = level.getBlockState(before);
                if (touches(block.getCollisionShape(level, before), before, probe) && !mayBreak(s, level, before, block, false)) {
                    return true;
                }
            }
            before.move(back);
        }
        return false;
    }

    /**
     * The target is higher: a mob that digs through the blocks at its feet and head only makes a tunnel, and a zombie in a pit
     * whose walls are two blocks high never gets out. So it looks at the column of blocks one step towards the target and keeps
     * the block at its feet level as a step (a mob jumps one block); the two cells above the step must be free, and the solid
     * ones are what it breaks. A two-high wall costs one block (the upper one), a three-high wall two, and the next column is
     * handled the same way once the mob stands on the step, which makes a staircase. With a step, the cell above the mob's own head is
     * cleared too (a jump needs room), so a zombie in a roofed pit also gets out. If one of the two cells is protected nothing
     * is broken. If the block at the feet level of that column is air, or is taller than a block (a fence, a wall), there is no
     * step and the two cells are those at the feet and the head, as in a flat tunnel.
     *
     * <p>Before the next column, the mob's own cells: pressed against a fence or a pane it already stands in the barrier's cell.
     */
    @Nullable
    private BlockPos findStairBlock(Level level, double dx, double dz, BlockBreaking.State s, boolean askEvents) {
        Direction ahead = Math.abs(dx) >= Math.abs(dz) ? (dx > 0.0 ? Direction.EAST : Direction.WEST)
            : (dz > 0.0 ? Direction.SOUTH : Direction.NORTH);
        BlockPos feet = StandingCell.of(mob);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        AABB probe = standingBox().expandTowards(ahead.getStepX() * STEP, 0.0, ahead.getStepZ() * STEP);
        BlockPos own = null;
        for (int y = feet.getY(); y <= feet.getY() + 1; y++) {
            cursor.set(feet.getX(), y, feet.getZ());
            if (!level.hasChunkAt(cursor) || y == feet.getY() && isStep(level, cursor)
                || !touches(level.getBlockState(cursor).getCollisionShape(level, cursor), cursor, probe)) {
                continue;
            }
            own = consider(level, cursor, s, askEvents, own);
            if (own == NOTHING) {
                return null;
            }
        }
        if (own != null) {
            return own;
        }
        cursor.set(feet.getX() + ahead.getStepX(), feet.getY(), feet.getZ() + ahead.getStepZ());
        if (!level.hasChunkAt(cursor)) {
            return null;
        }
        boolean step = isStep(level, cursor);
        int lowest = step ? feet.getY() + 1 : feet.getY();
        BlockPos found = null;
        for (int y = lowest; y <= lowest + 1; y++) {
            cursor.setY(y);
            found = consider(level, cursor, s, askEvents, found);
            if (found == NOTHING) {
                return null; // a protected block holds the stair up: do not dig a hole that leads nowhere
            }
        }
        if (step) {
            // a jump takes the hitbox up into the mob's own column, so the cell above its head must be free as well (a roof)
            cursor.set(feet.getX(), feet.getY() + 2, feet.getZ());
            if (level.hasChunkAt(cursor)) {
                found = consider(level, cursor, s, askEvents, found);
                if (found == NOTHING) {
                    return null;
                }
            }
        }
        return found;
    }

    /** Marks a protected block in the way: nothing at all is broken then. */
    private static final BlockPos NOTHING = new BlockPos(0, -1000, 0);

    /** Keeps {@code found} (the first block to break), skips a free cell, returns {@link #NOTHING} for a protected one. */
    private BlockPos consider(Level level, BlockPos.MutableBlockPos cell, BlockBreaking.State s, boolean askEvents, @Nullable BlockPos found) {
        BlockState block = level.getBlockState(cell);
        if (block.getCollisionShape(level, cell).isEmpty()) {
            return found;
        }
        if (!mayBreak(s, level, cell, block, askEvents)) {
            return NOTHING;
        }
        return found == null ? cell.immutable() : found;
    }

    /** A block a mob can jump onto: it has a collision shape no taller than a block. */
    private static boolean isStep(Level level, BlockPos pos) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) <= 1.0;
    }

    private static boolean touches(VoxelShape shape, BlockPos pos, AABB probe) {
        if (shape.isEmpty()) {
            return false;
        }
        for (AABB box : shape.toAabbs()) {
            if (box.move(pos).intersects(probe)) {
                return true;
            }
        }
        return false;
    }
}
