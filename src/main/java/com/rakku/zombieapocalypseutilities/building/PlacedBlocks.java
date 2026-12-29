package com.rakku.zombieapocalypseutilities.building;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.LongPredicate;

/**
 * The blocks that mobs placed, in memory: it counts them for the per-area limit and finds the ones whose lifetime is over.
 * It holds at most {@link #CAPACITY} blocks (the oldest is forgotten first, and a forgotten block stays in the world for good)
 * and is lost when the server stops, so blocks placed in an earlier session are never removed.
 *
 * <p>The stored state is compared with the world's on every use, so a block that was broken or replaced meanwhile is dropped
 * without a hook on block changes. {@code level} is any key that tells the dimensions apart. Only the server thread touches it.
 */
public final class PlacedBlocks {
    public static final int CAPACITY = 4096;

    private record Key(Object level, long pos) {}

    private record Entry(Object state, long placedAt) {}

    /** Insertion order is placement order, so the first entry is the oldest. */
    private static final LinkedHashMap<Key, Entry> PLACED = new LinkedHashMap<>();

    /** Records a placement. When the store is full the oldest entry is forgotten. */
    public static void add(Object level, long pos, Object state, long now) {
        Key key = new Key(level, pos);
        PLACED.remove(key); // a block placed again on the same spot counts as the newest
        PLACED.put(key, new Entry(state, now));
        while (PLACED.size() > CAPACITY) {
            Iterator<Key> oldest = PLACED.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    /**
     * How many recorded blocks lie within {@code radius} blocks (a cube, centre to centre) of {@code centre} in this level.
     * Entries for which {@code stillThere} says the block is gone are removed on the way.
     */
    public static int countNear(Object level, long centre, int radius, LongPredicate stillThere) {
        int cx = x(centre);
        int cy = y(centre);
        int cz = z(centre);
        int count = 0;
        for (Iterator<Map.Entry<Key, Entry>> it = PLACED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Key, Entry> e = it.next();
            Key key = e.getKey();
            if (!key.level.equals(level)) {
                continue;
            }
            long pos = key.pos;
            if (Math.abs(x(pos) - cx) > radius || Math.abs(y(pos) - cy) > radius
                || Math.abs(z(pos) - cz) > radius) {
                continue;
            }
            if (!stillThere.test(pos)) {
                it.remove();
                continue;
            }
            count++;
        }
        return count;
    }

    /** The positions in this level whose block was placed at least {@code lifetimeTicks} ago (also those of a clock that went back). */
    public static List<Long> expired(Object level, long now, long lifetimeTicks) {
        List<Long> result = new ArrayList<>();
        for (Map.Entry<Key, Entry> e : PLACED.entrySet()) {
            if (e.getKey().level.equals(level) && (now < e.getValue().placedAt || now - e.getValue().placedAt >= lifetimeTicks)) {
                result.add(e.getKey().pos);
            }
        }
        return result;
    }

    // The layout of BlockPos#asLong (x 26 bits, z 26 bits, y 12 bits), repeated here so this class needs no Minecraft code and the unit tests can run.
    // A GameTest checks that the two agree.
    public static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (long) (y & 0xFFF);
    }

    public static int x(long pos) {
        return (int) (pos >> 38);
    }

    public static int y(long pos) {
        return (int) (pos << 52 >> 52);
    }

    public static int z(long pos) {
        return (int) (pos << 26 >> 38);
    }

    /** The state recorded for a position, or null. */
    public static Object stateAt(Object level, long pos) {
        Entry entry = PLACED.get(new Key(level, pos));
        return entry == null ? null : entry.state;
    }

    /**
     * Whether a mob placed this block and it is still there: something is recorded at {@code pos} and {@code stillThat} says that
     * {@code current}, the state the world holds now, is still that block. A block that was broken or replaced is no longer a placed block.
     */
    public static boolean isStillPlaced(Object level, long pos, Object current, BiPredicate<Object, Object> stillThat) {
        Object recorded = stateAt(level, pos);
        return recorded != null && stillThat.test(recorded, current);
    }

    public static void remove(Object level, long pos) {
        PLACED.remove(new Key(level, pos));
    }

    public static boolean isEmpty() {
        return PLACED.isEmpty();
    }

    public static int size() {
        return PLACED.size();
    }

    public static void clearAll() {
        PLACED.clear();
    }

    private PlacedBlocks() {}
}
