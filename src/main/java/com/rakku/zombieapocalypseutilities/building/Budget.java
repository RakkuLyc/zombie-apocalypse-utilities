package com.rakku.zombieapocalypseutilities.building;

/** How many blocks one mob has placed, whatever the tactic: climbing, bridging and covering draw on the same {@code maxBlocksPerMob}. */
public final class Budget {
    private int placed;

    public int placed() {
        return placed;
    }

    public void spend() {
        placed++;
    }
}
