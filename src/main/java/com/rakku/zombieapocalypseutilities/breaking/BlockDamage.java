package com.rakku.zombieapocalypseutilities.breaking;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Damage done to blocks by breaking mobs, shared by every mob hitting the same block. It lives only in memory,
 * holds at most {@link #CAPACITY} blocks and forgets a block's damage {@code expiryTicks} after its last hit.
 *
 * <p>All times are the level's game time (it does not move with {@code /time set}). The stored {@code BlockState} is
 * compared on every read, so a block that was replaced meanwhile starts again from zero: no hook on block changes
 * (no Mixin on the chunk) is needed. Old entries are purged lazily, inside {@link #add}, once per
 * {@link #PURGE_INTERVAL} ticks, so no tick event is used. Only the server thread touches it.
 */
public final class BlockDamage {
    public static final int CAPACITY = 4096;
    public static final long PURGE_INTERVAL = 200;

    private record Key(Object level, long pos) {}

    private static final class Entry {
        Object state;
        double damage;
        long lastHit;
    }

    private static final Map<Key, Entry> DAMAGE = new HashMap<>();
    private static final long NEVER = Long.MIN_VALUE; // compared first: subtracting it from a time would overflow
    private static long lastPurge = NEVER;

    /** Adds damage to a block and returns the total now. {@code level} is any key that tells the dimensions apart. */
    public static double add(Object level, long pos, Object state, double amount, long now, long expiryTicks) {
        if (lastPurge == NEVER || now < lastPurge || now - lastPurge >= PURGE_INTERVAL) {
            purge(now, expiryTicks);
            lastPurge = now;
        }
        Key key = new Key(level, pos);
        Entry entry = DAMAGE.get(key);
        if (entry != null && (!entry.state.equals(state) || isOld(entry, now, expiryTicks))) {
            entry = null;
            DAMAGE.remove(key);
        }
        if (entry == null) {
            if (DAMAGE.size() >= CAPACITY) {
                purge(now, expiryTicks);
                if (DAMAGE.size() >= CAPACITY) {
                    removeOldest();
                }
            }
            entry = new Entry();
            entry.state = state;
            DAMAGE.put(key, entry);
        }
        entry.damage += amount;
        entry.lastHit = now;
        return entry.damage;
    }

    public static void clear(Object level, long pos) {
        DAMAGE.remove(new Key(level, pos));
    }

    /** Forgets everything (the server stopped: the positions belong to a world that is gone). */
    public static void clearAll() {
        DAMAGE.clear();
        lastPurge = NEVER;
    }

    public static int size() {
        return DAMAGE.size();
    }

    private static boolean isOld(Entry entry, long now, long expiryTicks) {
        // now < lastHit: the clock went backwards (another world), so the entry is not from this one
        return now < entry.lastHit || now - entry.lastHit > expiryTicks;
    }

    private static void purge(long now, long expiryTicks) {
        for (Iterator<Entry> it = DAMAGE.values().iterator(); it.hasNext(); ) {
            if (isOld(it.next(), now, expiryTicks)) {
                it.remove();
            }
        }
    }

    private static void removeOldest() {
        Key oldest = null;
        long oldestHit = Long.MAX_VALUE;
        for (Map.Entry<Key, Entry> e : DAMAGE.entrySet()) {
            if (e.getValue().lastHit < oldestHit) {
                oldestHit = e.getValue().lastHit;
                oldest = e.getKey();
            }
        }
        if (oldest != null) {
            DAMAGE.remove(oldest);
        }
    }

    private BlockDamage() {}
}
