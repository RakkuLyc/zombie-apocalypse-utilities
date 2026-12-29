package com.rakku.zombieapocalypseutilities.core;

/** The six modules of the mod. {@code configSection} is the table name in the TOML file. */
public enum ZauModule {
    DAYTIME_ZOMBIES("A", "Daytime zombies", "daytimeZombies"),
    ZOMBIES_ONLY_SPAWNS("B", "Zombies-only spawns", "zombiesOnlySpawns"),
    SUN_IMMUNITY("C", "Sun immunity", "sunImmunity"),
    BLOCK_BREAKING_AND_BUILDING("D", "Block breaking and building", "blockBreakingAndBuilding"),
    ZOMBIE_DROPS("E", "Zombie drops", "zombieDrops"),
    ZOMBIE_HORDE("F", "Zombie horde", "zombieHorde");

    public final String letter;
    public final String displayName;
    public final String configSection;

    ZauModule(String letter, String displayName, String configSection) {
        this.letter = letter;
        this.displayName = displayName;
        this.configSection = configSection;
    }
}
