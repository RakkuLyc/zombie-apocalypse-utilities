package com.rakku.zombieapocalypseutilities.breaking;

import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

/**
 * What a mob is after: its target now, or, for {@code memoryTicks} after the target was lost (vanilla's target goals drop it
 * about 3 seconds after losing sight), the place where it was last seen. A target the mob may not attack (a player in
 * creative or spectator mode, or in Peaceful) is forgotten at once. Nothing is traced and nothing is loaded.
 * Shared by the breaking, climbing and bridging goals. Times are the level's game time.
 */
public final class AimMemory {
    @Nullable private LivingEntity lastTarget;
    @Nullable private Vec3 lastPos;
    private double lastFeetY;
    private long lastSeen;

    /** The aim point (the target's middle), or null when there is nothing to go for (the memory is cleared then). */
    @Nullable
    public Vec3 aim(PathfinderMob mob, long now, int memoryTicks) {
        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive() && mob.canAttack(target)) {
            lastTarget = target;
            lastSeen = now;
            lastPos = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            lastFeetY = target.getY();
            return lastPos;
        }
        if (lastTarget != null && memoryTicks > 0 && now - lastSeen <= memoryTicks
            && lastTarget.isAlive() && !lastTarget.isRemoved() && lastTarget.level() == mob.level() && mob.canAttack(lastTarget)) {
            return lastPos;
        }
        lastTarget = null;
        lastPos = null;
        return null;
    }

    /** The last target seen, while it is remembered; null once the memory was cleared. */
    @Nullable
    public LivingEntity lastTarget() {
        return lastTarget;
    }

    /** The height of the target's feet when it was last seen. */
    public double lastFeetY() {
        return lastFeetY;
    }

    /** The place where the target was last seen, or null. */
    @Nullable
    public Vec3 lastPos() {
        return lastPos;
    }
}
