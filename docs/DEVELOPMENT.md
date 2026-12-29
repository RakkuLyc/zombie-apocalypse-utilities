# Development

## Overview

NeoForge 1.21.1 mod, Java 21, Gradle with the `net.neoforged.moddev` plugin (2.0.140). Mod id
`zombieapocalypseutilities`, Java package `com.rakku.zombieapocalypseutilities`. What each module does, and every
setting, is in [CONFIGURATION.md](CONFIGURATION.md).

## Build and test (one command)

Gradle must run on Java 21 (point `JAVA_HOME` at it if your default Java is another version):

```
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew build runGameTestServer
```

- `build` compiles, runs the JUnit tests (`src/test`) and writes the jar to `build/libs/`.
- `runGameTestServer` starts a headless server, runs the GameTests of this mod and exits. The command exits with a
  non-zero status when any test fails.
- `runClient` opens a development client (the only way to test with a player; Gradle does not forward stdin to
  `runServer`).

## Architecture

| Package | Content |
|---|---|
| `ZombieApocalypseUtilities` | `@Mod` entry point; registers the COMMON config |
| `core` | `ZauModule` (the six modules), `ZauConfig` (`ModConfigSpec`, `enabled` per module), `InfoText` (pure text builder) |
| `core` (also) | `MobFilter`: pure text-pattern matcher shared by the modules that take mob lists (syntax in [CONFIGURATION.md](CONFIGURATION.md), module C) |
| `core` (also) | `MobLists`: turns a config list in `MobFilter` syntax into entity types and logs the unusable entries (modules B, C, D and E); `ConfigReload`: the reload listener of the seven settings classes, which rebuilds on the server thread |
| `core` (also) | `StandingStill` (pure, JUnit-tested): the "stuck" count of `BreakBlockGoal`, `ClimbGoal` and `BridgeGoal`, one instance each |
| `spawn` | module A: `DaytimeZombies` (the two spawn checks, cached settings); module B: `ZombiesOnlySpawns` (list rewrite, finalize-spawn replacement, cancelled riders, phantoms) |
| `sun` | module C: `SunImmunity` (cached state, rebuild triggers) |
| `drops` | module E: `ZombieDrops` (cached switches, registers the loot condition type), `DropSourceCondition` (the loot condition `zombieapocalypseutilities:drop_source`) |
| `breaking` | module D1: `BlockBreaking` (cached settings, rebuild triggers, join and leave events, the protected-block tag), `BreakBlockGoal` (the goal), `BreakMath` and `BlockDamage` (pure, JUnit-tested) |
| `building` | module D2: `BlockBuilding` (cached settings, rebuild triggers, the join hook, `place` with all the placing rules, the lifetime removal), `ClimbGoal`, `BridgeGoal` and `CoverGoal` (the goals), `Budget` (the blocks one mob has placed, shared by the three goals), `PlacedBlocks` and `PlacedBlockChoice` (pure, JUnit-tested: the bounded record of placed blocks and the `dimension=block` list) |
| `breaking` (also) | `AimMemory`: the target now or the place it was last seen, shared by `BreakBlockGoal`, `ClimbGoal` and `BridgeGoal` |
| link D1 to D2 | `BreakBlockGoal#mayBreak` calls `BlockBuilding.isStillPlaced`, which asks `PlacedBlocks` (module D2's store of placed blocks): zombies do not break blocks that mobs placed. The store stays free of Minecraft classes (state and level are plain objects) |
| `core` (also) | `DayClock`: the day number (`dayTime / 24000`), shared by D1, D2 and F |
| `core` (also) | `StandingCell`: the cell a mob stands in, also on floors a little lower than a full block (used by `BreakBlockGoal`, `ClimbGoal`, `BridgeGoal` and `CoverGoal`) |
| `horde` | module F: `ZombieHorde` (cached settings, the tick hook, `second`/`round`/`findSpot`/`spawnAt`), `HordeMath` (pure: amount, ring, the column draw, `shouldRun`; JUnit-tested) |
| `mixin` | `MobMixin`, the only Mixin |
| `command` | `/zau info` (`RegisterCommandsEvent`) |
| `gametest` | GameTests. Lives in `src/main` because the mod source set is `main`; they only run when the namespace is enabled in the `gameTestServer` run. The `jar` task leaves this package and the test structures out of the mod file and puts `LICENSE` in |

## Module E: loot by data (no Mixin)

- `src/main/resources/data/neoforge/loot_modifiers/global_loot_modifiers.json` lists the three modifiers;
  `data/zombieapocalypseutilities/loot_modifiers/zombie_extras_{overworld,nether,the_end}.json` are `neoforge:add_table` modifiers restricted to the table
  `minecraft:entities/zombie` by `neoforge:loot_table_id`; `data/zombieapocalypseutilities/loot_table/zombie_extras/{overworld,nether,the_end}.json` are the
  generated tables. Regenerate it with `tools/gen_zombie_extras.py` (the extraction command is in the script's docstring); the output is committed.
- Read on 21.1.265: `LootTable.getRandomItems` calls `CommonHooks.modifyLoot(this.getLootTableId(), ...)`, and `AddTableLootModifier` rolls
  the sub-table with the same `LootContext` through `getRandomItemsRaw` (modifiers are not run for sub-tables). The id condition only matches a
  table that carries its id, so the tests fetch the table through `server.reloadableRegistries()`.
- Structures (read on 21.1.265): `ChunkGenerator#getMobsAt` uses a structure's `spawn_overrides` list **instead of** the biome's when the position is
  in the structure, tested by piece (`structureHasPieceAt`; fortress, swamp hut) or by the whole bounding box (`isInside`; monument, pillager outpost).
  The vanilla `location_check` `structures` predicate only tests pieces, so `DropSourceCondition` repeats the vanilla test itself (`inside` / `outside`).
- Test setup facts (found by trying): `/place structure` places blocks but does not register the structure start, so the GameTests call the same
  `Structure#generate` and register the start and its chunk references themselves (the monument could not be generated in the test level; the other three can);
  `/fillbiome` refuses chunks that are not loaded, so the tests load every chunk of the box first; the GameTest server has the Nether and the End loaded.
- Vanilla facts used by the generator, read from the 1.21.1 data: the Overworld monster list is spider 100, skeleton 100, creeper 100, slime 100,
  zombie 95, enderman 10, witch 5, zombie villager 5 (515) in 31 biomes; the End list is enderman only.

## Module D1: breaking by a goal (no Mixin)

- `BlockBreaking.register` hooks `EntityJoinLevelEvent` (adds `BreakBlockGoal` to the `PathfinderMob`s of the `breakers` set that do not have one),
  `EntityLeaveLevelEvent` (clears the crack), `ServerAboutToStartEvent` and `ServerStoppedEvent` (clear `BlockDamage`) and the same rebuild triggers as module C.
- The goal has no flags. It reads the level's game time for every timing: `Mob#serverAiStep` runs `goalSelector.tick()` (which calls `canUse`) only when
  `(tickCount + id) % 2 == 0` and otherwise only `tickRunningGoals(false)`, which ticks the goals that return true from `requiresUpdateEveryTick()`; this goal does.
- Read on 21.1.265: `TargetGoal#canContinueToUse` drops the target after `reducedTickDelay(unseenMemoryTicks = 60)` ticks without line of sight when `mustSee` is set (the
  zombie's player and iron golem goals use it); `CommonHooks.canEntityDestroy` is `EventHooks.canEntityGrief && BlockState#canEntityDestroy && EventHooks.onEntityDestroyBlock`,
  so the goal calls the three itself to keep `respectMobGriefing` separate; `Level#destroyBlock(pos, drop, entity)` does not fire `BlockEvent.BreakEvent`, only the
  `LivingDestroyBlockEvent` through `onEntityDestroyBlock`; `DerivedLevelData#getDayTime` delegates to the Overworld; the F3 "Day" is `level.getDayTime() / 24000`
  (`DebugScreenOverlay`); `ServerLevel#destroyBlockProgress` sends the crack to players within 32 blocks, except the one whose entity id is the mob's.
- Tests use a 9 x 6 x 9 `arena` template (`tools/make_empty_structure.py` writes it with `empty`), a stone floor ringed with bedrock so that zombies cannot walk around a
  wall, and an iron golem without AI as the target (the framework's mock player is in creative mode, which zombies do not target).

## Module D2: building by a goal (no Mixin)

- `BlockBuilding.register` hooks `EntityJoinLevelEvent` (adds `ClimbGoal`, `BridgeGoal` and `CoverGoal`, sharing one `Budget`, to the breakers that do not have them), `ServerTickEvent.Post` (the lifetime check, once a second),
  `ServerAboutToStartEvent` and `ServerStoppedEvent` (clear `PlacedBlocks`) and the config reload. The mobs that build are `BlockBreaking.state().breakers()`.
- `PlacedBlocks` and `PlacedBlockChoice` import no Minecraft class, so the JUnit tests (whose classpath has none) can run them. `PlacedBlocks.pack/x/y/z` repeat the `BlockPos#asLong` layout; a GameTest
  (`aBrokenPlacedBlockNoLongerCountsForTheAreaLimit`) checks that they agree with `BlockPos`.
- Read on 21.1.265: `EventHooks.onBlockPlace(entity, snapshot, direction)` builds the `EntityPlaceEvent`; for a non-player the event's `placedBlock` is the snapshot's state, so the snapshot has to be taken
  before `setBlock` to match the only vanilla caller that is not a player (`EnderMan`'s place-block goal: `BlockSnapshot.create` inside the call, then `setBlock`). `BlockItem#canPlace` uses
  `Level#isUnobstructed(state, pos, context)`, which counts every entity with `blocksBuilding` (set for every `LivingEntity`) inside the block's shape, so a mob standing in the cell stops the placement.
  `JumpControl#jump` only sets a flag for one tick; `Mob#serverAiStep` ticks the goals first and the jump control last. `PathNavigation#stop` only clears the path: `MoveControl` keeps walking to its last
  wanted position, so the goal sets the wanted position to the mob's own, which makes the move control stop.
- Cover, read on 21.1.265: `PathNavigation#getPath()` gives the `Path` the mob follows; `Path#getNextNodeIndex()`, `getNodeCount()` and `getNode(i)` (a `Node` with the block coordinates of the cell the mob's feet will be in) are public.
  `NodeEvaluator#isBurningBlock` (fire tag, lava, magma block, a lit campfire, a lava cauldron) gives `DAMAGE_FIRE` (cost 16, not vetoed); lava is `LAVA`, a cactus and a sweet berry bush `DAMAGE_OTHER`, powder snow `POWDER_SNOW` (all -1, vetoed);
  a cobweb has no special type. `CoverGoal` reads the path in `canUse` only, so no new pathfinding is done, and places in `start`. A path cannot be built for a mob that is not on the ground (the test marks its no-AI zombie as on the ground). Measured: after a zombie hops onto a covering block, the nodes of the rest of a strip of fire are one level above the fire (the pathfinding takes a cell without collision for ground level), which `CoverGoal.target` handles.
- Bridge, read on 21.1.265: `Mob#getMaxFallDistance()` is 3 with no target and, with a target, `floor(max(0, (int)(health - maxHealth * 0.33) - (3 - difficultyId) * 4) + 3)`: for a full-health zombie **8 on Easy, 12 on Normal, 16 on Hard**.
  `WalkNodeEvaluator#tryFindFirstGroundNodeBelow` blocks a node when the fall is longer; lava has a negative pathfinding malus (blocked), water a positive one (walkable and swum). `PathFinder#findPath` ends a partial path at the node with the
  smallest distance to the target (`getBestH`). **The first version of the bridge used the fall distance as the threshold; the diagnostic (bridge off, Normal) showed that floors 6, 9 and 12 below leave the zombie at the edge, so the fall
  distance does not decide where a zombie goes.** `BridgeGoal.decide` therefore reads the column for water, lava and a floor within 3 cells (the safe fall), and relies on the zombie having stood still for `stuckTicks`.
- Tests of the bridge: the chasm scenes are built 20 blocks above the natural ground (`DEEP`); the held-back tests have their own batches because a control changes a setting that every test of a
  batch shares (the game rule, the day, the veto flag) and would release the climbing test running beside it; the decision `decide` is tested directly because a zombie that dives or wades never stands still at the edge to ask it.
- Tests: the target is a villager without AI on a 4-block stone tower (an iron golem is 1.4 blocks wide and pushes the zombie off its pillar), breaking is switched off in the climbing tests, and the
  count of placed blocks is taken over the whole free part of the arena because a zombie that is held back drifts a cell or two. Waiting for the light engine in module A's shaft tests is polled, not a fixed delay.

## Module F: the horde by a tick handler (no Mixin)

- `ZombieHorde.register` hooks `LevelTickEvent.Post` (one handler call per level per tick; it leaves unless `HordeMath.shouldRun`, which is also false during `/tick freeze`), `ServerAboutToStartEvent` and the config reload (`rebuild`, hopped to the server thread), like module A.
- `second(level, state, random, centres)` is the whole decision and `round` the spawning; both are public so the GameTests call them with their own state and spot (a mock player in the level would also start the real tick hook and spawn next to every other arena). `centres == null` means the level's players.
- Chunk rule: only `getChunkSource().getChunkNow` at FULL status and `isPositionEntityTicking`; heights and blocks are read from that `LevelChunk`, never through `Level#getHeight` or `Level#getBlockState`, which would load a missing chunk. The zombie is placed in the middle of its block so the collision checks stay in the column already held.
- `HordeMath.columnSpot` reproduces the behaviour of InControl's spawner draw (evenly from the world bottom to the surface, then down to the first standing cell); `HordeMathTest` counts every possible draw exactly.
- The `debugLog` line of a round lists the spot of each zombie and the centre, so a real log shows where the zombies landed (caves or surface).
- GameTest batches run one after another, but the mobs of finished tests stay in the level, so the horde tests never clear the level's zombies and read the real count; the horde batches publish a disabled state while they run, and `rebuild()` afterwards restores the config state. With it on, the real hook spawns nothing in the test server: `doMobSpawning` is off there (the horde tests turn it on around their own calls and off again in the same tick), and the superflat floor is below the fixed minimum height of 1.
- The defaults follow the behaviour of the InControl horde rule this module replaces.

## The one Mixin (module C)

`MobMixin` injects at the head of `Mob#isSunBurnTick` and returns `false` for protected types. Why a Mixin: NeoForge has
no event for the sun-burn decision (on 21.1.265 the only mentions of `isSunBurnTick` are its definition in `Mob` and
calls in `Zombie`, `AbstractSkeleton` and `Phantom`; nothing overrides it). It is declared in
`zombieapocalypseutilities.mixins.json` (`required`, `defaultRequire: 1`, so a missing target stops the game instead of
silently doing nothing) and in `neoforge.mods.toml` (`[[mixins]]`). No refmap is needed (NeoForge 1.21 runs with
Mojang names). A Mixin cannot be unloaded, so the module switch is a flag read inside `SunImmunity.isProtected`.

`SunImmunity` keeps one immutable `State(enabled, types)` in a `volatile` field. It is rebuilt on
`ServerAboutToStartEvent`, `TagsUpdatedEvent` (cause `SERVER_DATA_LOAD` only; the client also fires the event) and
`ModConfigEvent.Reloading` (posted from the file watcher thread, so it hops to the server thread; the watcher and the event were confirmed in the FML 4.0.45 bytecode, not in a running game). It is not built while
the config first loads, because entity types of other mods and datapack tags may not exist yet.

`ModConfigSpec` gotcha: if one element of a list fails its validator, NeoForge replaces the whole list with the default
and rewrites the file. The `mobs` validator therefore accepts any String; `MobFilter` collects the bad entries and `core/MobLists` reports them in the log.
A non-text value (a number in the TOML list) still fails the validator, so the list falls back to its default.

`src/main/resources/icon.png` is the mod's logo (512 x 341, opaque black background), declared with `logoFile` and `logoBlur=false` in `neoforge.mods.toml`; only the `.toml` is expanded by `processResources`, so the PNG is copied untouched.

GameTests need a structure template. `src/main/resources/data/zombieapocalypseutilities/structure/empty.nbt` is a 3x3x3
block of air generated by `tools/make_empty_structure.py` (standard library only).

## Hooks verified against NeoForge 21.1.265 (2026-12-08)

Read in `build/moddev/artifacts/neoforge-21.1.265-sources.jar` (Minecraft + NeoForge sources, generated by the build).

| Need | Hook | Result on 21.1.265 |
|---|---|---|
| Daytime spawn | `MobSpawnEvent.SpawnPlacementCheck`, `MobSpawnEvent.PositionCheck` | present |
| Rewrite spawn list | `LevelEvent.PotentialSpawns` (cancellable, `addSpawnerData`/`removeSpawnerData`) | present |
| Cancel a spawn | `FinalizeSpawnEvent#setSpawnCancelled`, `#getSpawnType` | present |
| Keep a cancelled rider off its mount | `EntityMountEvent` (cancellable, posted by `Entity#startRiding` even when forced, before the vehicle is set) | present |
| Spawn type of a mob | `Mob` stores it as `neoforge:spawn_type` in the NBT | present |
| Identity comparison of spawn entries | `MobSpawnSettings.SpawnerData` has no `equals`/`hashCode`; `NaturalSpawner` revalidates with `unwrap().contains(...)` | confirmed (no `equals`/`hashCode` in the file) |
| Phantoms | `PlayerSpawnPhantomsEvent` with `Result.ALLOW/DEFAULT/DENY`; `PhantomSpawner` calls `finalizeSpawn(..., NATURAL, ...)` | present |
| Build veto | `BlockEvent.EntityPlaceEvent` (cancellable, entity may be null or not a player) | present |
| `mobGriefing` | `EventHooks.canEntityGrief(Level, Entity)` | present |
| Goals without Mixin | `Mob.goalSelector` and `Mob.targetSelector` are `public final` | confirmed |
| Sun burn | `Mob#isSunBurnTick` is `protected`; searching the sources for "SunBurn" finds only it and its 3 callers (`Zombie`, `AbstractSkeleton`, `Phantom`); no event | no event, so one Mixin is justified |
| Drops | `AddTableLootModifier`, `LootTableIdCondition` | present |

No hook changed from 21.1.219, so the plan of the later stages stands.

Module A, read on 21.1.265: `SpawnPlacements.checkSpawnRules` is the single call site of `SpawnPlacementCheck`
(`EventHooks.checkSpawnPlacements`); `NaturalSpawner.isValidPositionForMob` calls `EventHooks.checkSpawnPosition`, which
fires `PositionCheck` and otherwise runs `mob.checkSpawnRules && mob.checkSpawnObstruction`. For a zombie,
`PathfinderMob.checkSpawnRules` is `getWalkTargetValue(pos) >= 0`, and `Monster.getWalkTargetValue` is minus the
light-based pathfinding cost, so it fails in daylight: that is why check 2 must be opened as well as check 1.

Module B, read on 21.1.265:
- `BaseSpawner.serverTick` counts nearby entities with `EntityTypeTest.forExactClass(entity.getClass())` (limit `MaxNearbyEntities` 6 in
  range `SpawnRange` 4), so replacement zombies never count as the spawner's skeletons; module B applies the same limit to zombies.
  When `tryAddFreshEntityWithPassengers` fails (the cancelled mob), it calls `delay` and returns: one attempt per cycle.
- `TrialSpawner.spawnMob` returns `Optional.empty()` on a failed add, and `TrialSpawnerState` only advances `nextMobSpawnsAt` and
  the counters inside `ifPresent`, so a failed spawn is retried every tick. This is why `TRIAL_SPAWNER` is never replaced (ignored with a warning if listed).
- `Mob.isSpawnCancelled` is enforced in `EntityType` (`spawn`), `WorldGenRegion.addFreshEntity` and a NeoForge entity-join handler.
- `Strider#finalizeSpawn` and `Spider#finalizeSpawn` call `startRiding` on the rider after finalizing it, whatever the event did: the
  rider is not in the level yet, so dismounting inside the spawn handler cannot work and the mount itself has to be cancelled.
- `Mob#checkSpawnObstruction` tests liquid and entities only; blocks need `Level#noCollision`. A vanilla spawner checks the room with
  the size of its own mob, which may be far smaller than a zombie.
- `NetherPortalBlock#randomTick` calls `setPortalCooldown` on the entity `EntityType#spawn` returns, which is `null` when the spawn
  was cancelled, so the replacement zombie sets its own cooldown.
- `FinalizeSpawnEvent#getSpawner()` is `Either<BlockEntity, Entity>` (nullable); `spawnType` can be null for mods such as The Hordes.
- Callers with `MobSpawnType.STRUCTURE`: structure templates, swamp hut witches, ocean ruin drowned, mansion mobs, ocean monument elder
  guardians and the nether portal zombified piglin. `CONVERSION` is used by zombie-to-drowned and villager conversions, so it is not on
  the default list.
- `NaturalSpawner.mobsAt` calls `EventHooks.getPotentialSpawns` (public, used by the GameTests); `PlayerSpawnPhantomsEvent` has a public
  constructor, and `GameTestHelper.makeMockServerPlayerInLevel` exists (deprecated for removal).
- A horde that spawns plain `minecraft:zombie` (InControl's, for example) is never replaced by module B.

GameTest note (2026-12-08): `ReportGameListener` places a beacon for each test (`spawnBeacon`), and a diagnostic run found
beacons at fixed offsets below the neighbouring structures, giving block light 8 at the test spot. So the light at a spot
depends on the neighbouring tests and may change when batches are added or reordered. Light tests therefore create
their own conditions (a glowstone, or a stone shaft that keeps light out) and assert the light value first
(see `DaytimeZombiesGameTests`). The beacons also matter for monster spawning: the overworld allows monsters only where block light
is 0 (`monsterSpawnBlockLightLimit`), so the natural-spawner test of module B builds a stone platform 80 blocks above the test grid.

## Compatibility declarations

`neoforge.mods.toml` marks `mobsunscreen`, `onlyzombiesspawn` and `zbb` as `incompatible`: this mod replaces them.
