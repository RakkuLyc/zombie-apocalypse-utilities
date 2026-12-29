package com.rakku.zombieapocalypseutilities.core;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/**
 * The cell a mob stands in: the first cell above the block that holds it up. On a full block it is the same as
 * {@code blockPosition()}; on a floor a little lower than a full block (dirt path, farmland, soul sand, mud) the mob's feet are
 * inside the floor block's own cell, and {@code blockPosition()} would name the floor. Lower floors than those (slabs, carpet) are
 * left as they are: from them a jump does not clear the cell above.
 */
public final class StandingCell {
    /** Feet at least this high inside a block (0.8 and up) count as standing on top of it. */
    private static final double ON_TOP = 0.2;

    public static BlockPos of(Entity entity) {
        return BlockPos.containing(entity.getX(), entity.getY() + ON_TOP, entity.getZ());
    }

    private StandingCell() {}
}
