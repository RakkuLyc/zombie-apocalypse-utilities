package com.rakku.zombieapocalypseutilities.building;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the {@code placedBlocks} config list: entries {@code dimension=block}, for example
 * {@code minecraft:the_nether=minecraft:netherrack}. The dimension {@code *} is the fallback for any dimension not listed
 * (another mod's dimensions). Pure text work: the block ids are resolved to blocks by {@code BlockBuilding}.
 */
public final class PlacedBlockChoice {
    public static final String FALLBACK = "*";

    /** The parsed list: dimension id (or {@code *}) to block id, plus the entries that could not be understood. */
    public record Parsed(Map<String, String> blocks, List<String> invalid) {}

    public static Parsed parse(List<? extends String> entries) {
        Map<String, String> blocks = new HashMap<>();
        List<String> invalid = new java.util.ArrayList<>();
        for (String raw : entries) {
            if (raw == null) {
                continue;
            }
            int eq = raw.indexOf('=');
            String dimension = eq < 0 ? "" : raw.substring(0, eq).strip();
            String block = eq < 0 ? "" : raw.substring(eq + 1).strip();
            if (!validId(dimension, true) || !validId(block, false)) {
                invalid.add(raw);
                continue;
            }
            blocks.put(dimension, block); // a later entry for the same dimension wins
        }
        return new Parsed(Map.copyOf(blocks), List.copyOf(invalid));
    }

    /** The block chosen for a dimension: its own entry, else the {@code *} entry, else null. */
    public static <T> T blockFor(Map<String, T> blocks, String dimensionId) {
        T own = blocks.get(dimensionId);
        return own != null ? own : blocks.get(FALLBACK);
    }

    private static boolean validId(String text, boolean allowWildcard) {
        if (allowWildcard && text.equals(FALLBACK)) {
            return true;
        }
        int colon = text.indexOf(':');
        if (colon <= 0 || colon == text.length() - 1 || text.indexOf(':', colon + 1) >= 0) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.' || c == ':' || c == '/';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private PlacedBlockChoice() {}
}
