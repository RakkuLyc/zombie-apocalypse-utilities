# Zombie Apocalypse Utilities

<img src="src/main/resources/icon.png" alt="Zombie Apocalypse Utilities logo" width="420">

The core of a zombie apocalypse for **Minecraft 1.21.1 (NeoForge)**, by Rakku. One mod, six modules, each one switched on
or off in the config.

| Module | What it does |
|---|---|
| Daytime zombies | Zombies also spawn during the day |
| Zombies-only spawns | Hostile mobs of every mod become zombies (the Wither and the Ender Dragon stay) |
| Sun immunity | Zombies, drowned and skeletons no longer burn in sunlight |
| Breaking and building | Stuck zombies break blocks, then learn to climb, bridge gaps and cover fire |
| Zombie drops | Zombies drop what the missing monsters would have dropped |
| Zombie horde | A steady trickle of zombies appears around the players |

## Install

1. You need Minecraft **1.21.1**, **NeoForge 21.1.265** or newer (21.1.x) and Java 21.
2. Download the jar from the [latest release](../../releases/latest) and put it in the `mods` folder.
3. Remove **Mob Sunscreen**, **Only Zombies Spawn** and **Zombies Break & Build** if you have them. This mod replaces them,
   and the game refuses to start while one of them is installed.

## Good to know before you play

- **Zombies break blocks from day 7 and build from day 14.** It is the "Day" number on the F3 screen. `/time set 14d`
  jumps to day 14; `/time set day` and `/time set night` go back to day 0.
- **Building has limits:** 24 blocks per zombie, and 64 placed blocks close together. The `mobGriefing` game rule, when
  off, stops breaking and building.
- **Monsters disappear, and so do some items.** Mob farms and piglin bartering stop working, and there are no Totems of
  Undying from mansions, no guardians in ocean monuments, and no Ominous Bottles from patrols. You can let any mob keep
  spawning with `allowedMobs`.
- **Blaze rods, ender pearls, gunpowder, bones and wither skeleton skulls** now come from zombies (blaze rods and skulls
  only inside a Nether fortress).
- **InControl users:** remove its `loot.json` rules for those drops and its `ic_horda` horde rule, or both mods act and
  the amounts double.

## Configuration

Edit `config/zombieapocalypseutilities-common.toml` (created on first launch). Every module has an `enabled` switch.
In game, `/zau info` shows the version and which modules are on.

All settings, limits and special cases are in **[docs/CONFIGURATION.md](docs/CONFIGURATION.md)**.

## Building from source

With Java 21: `./gradlew build` (the jar is written to `build/libs/`). More in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## License

MIT, see [LICENSE](LICENSE).
