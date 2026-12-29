# Configuration and details

Every setting of [Zombie Apocalypse Utilities](../README.md), module by module.

File `config/zombieapocalypseutilities-common.toml` (created on first launch). One table per module, each with an
`enabled` switch (all `true` by default); the other keys of each module are described under it below. Changes to the file are meant to
be picked up while the world is open (the loader watches the file; not yet tried in a real game).

```toml
[blockBreakingAndBuilding]
	enabled = true   # switches the breaking and the building on or off
```

## Module A - daytime zombies

```toml
[daytimeZombies]
	enabled = true
	chance = 30            # 0-100: chance that each natural zombie spawn attempt in daylight is accepted; 0 = off
	allowInLitAreas = false  # false: no daytime zombies near torches and other lights (block light above 7)
	debugLog = false       # logs each accepted check, to see it working
```

If another mod has already refused (or forced) a spawn, its answer is kept. Only plain zombies, only natural spawns, and only outside Peaceful difficulty. Spawners, structures and other mobs are
not changed. Zombies that spawn in daylight burn unless **module C** protects them (it does by default), so keep both on.
By day a zombie can appear in any spot with block light 0 to 7, while at night vanilla needs full darkness (0): a dim room that is
safe at night may not be safe by day. Set `chance` and `allowInLitAreas` to tune it. How many zombies appear depends on the world's monster limit; `chance` is the knob.

## Module B - zombies-only spawns

```toml
[zombiesOnlySpawns]
	enabled = true
	replacedMobs = ["*"]     # which mobs become zombies: "*" = every mod; "minecraft:*" = vanilla only
	allowedMobs = []         # whitelist, mobs that keep spawning as themselves: ["iceandfire:*"] frees a whole mod, ["minecraft:piglin"] keeps bartering
	disabledDimensions = []  # e.g. ["minecraft:the_nether"]
	replaceSpawnTypes = ["SPAWNER", "PATROL", "JOCKEY", "REINFORCEMENT", "STRUCTURE", "CHUNK_GENERATION"]
	debugLog = false
```

Every hostile mob in `replacedMobs` (by default every mob of **every mod**, vanilla included) becomes a plain zombie when it would spawn naturally, from a
dungeon spawner, in a patrol, as a jockey, in a structure or at chunk generation. Zombie, ender dragon and wither are never
replaced, and only hostile mobs (the monster category) are ever replaced. To let a mod keep its own mobs, put it in `allowedMobs`
(for example `"iceandfire:*"`); that list is empty by default. Mobs of other mods that are replaced give no drops (module E only knows vanilla mobs). Both lists use the same entry syntax as module C (`minecraft:creeper`, `ns:*`, `@monster`, `#tag`,
`!minecraft:husk`); `allowedMobs` takes mobs out of `replacedMobs`. `TRIAL_SPAWNER` in `replaceSpawnTypes` is ignored (see below). Phantoms stop spawning. A replacement zombie appears only where a zombie fits (not in the air,
not in water and not inside blocks, so a spawner in a one-block-high space gives nothing), and a replaced dungeon spawner keeps at most 6 zombies within 4 blocks, like the vanilla spawner.

What changes in the game, so you can decide before turning it on:
- Mob farms stop working, piglin bartering disappears, ocean monuments have no guardians or elder guardians (no mining fatigue and no
  wet sponge drop; the sponge rooms still have their sponges), and zombified piglins from nether portals become zombies. A strider that would have had a piglin rider spawns saddled
  with nobody on it.
- **Woodland mansions** get zombies instead of evokers and vindicators, so they give no Totems of Undying: totems then come only from
  evokers in raids. Patrol and outpost pillagers are replaced too, and only they drop the Ominous Bottle that starts a raid, so the
  bottle comes only from trial chamber rewards. To keep these, add `minecraft:evoker` and `minecraft:pillager` to `allowedMobs`.
- Drowned are replaced, so tridents come only from trial chamber rewards and nautilus shells only from fishing and the wandering
  trader. With no creepers there are also no charged creepers (mob heads) and no creeper music discs.
- Items that come from other mobs (blaze rods, ender pearls, wither skulls, slimeballs, ...) will have to come from zombie
  drops (module E: skeleton, creeper, spider, enderman, blaze and wither skeleton are on by default; the others you list in `dropSources`). Check your loot configuration so the drops do not double.
- Not replaced: mobs already saved in the world, `/summon`, spawn eggs, raids and sieges, trial spawners (they retry a
  cancelled spawn every tick, so replacing them would create a zombie every tick; the setting is ignored with a log warning), conversions (a zombie turning into a
  drowned), spawns from mods that give no spawn type (for example The Hordes), wardens (summoned by sculk shriekers), the shulkers
  placed in End cities and silverfish coming out of infested blocks.

How many zombies appear is decided by the world's monster limit; with module A on, expect more zombies by day too.

## Module C - sun immunity

`sunImmunity.mobs` lists the mobs that never burn in sunlight. Default: zombie, zombie villager, drowned, skeleton,
stray and bogged. Each entry can be:

| Entry | Meaning |
|---|---|
| `minecraft:zombie` | one entity |
| `iceandfire:*` | every entity of a mod (`*` matches any text; a lone `*` is every mob) |
| `@monster` | a mob category |
| `#minecraft:skeletons` | an entity type tag |
| `!minecraft:husk` | exclusion; always wins over the other entries |

An entry that matches no entity (a typo, or a mod that is not installed) is reported in the log, exclusions included.

Only the sun is blocked: a protected zombie still burns from flint and steel, fire aspect or lava. Because the burning is
skipped, the sun also no longer wears down the helmet of a protected mob. Entries that cannot be understood, or that
match nothing, are reported in the game log and ignored.

Limitation: a mob from another mod that has its own sun logic may not be covered.

## Module D - block breaking and building

```toml
[blockBreakingAndBuilding]
	enabled = true
	breakStartDay = 7
	breakers = ["minecraft:zombie", "minecraft:husk", "minecraft:drowned", "minecraft:zombie_villager"]
	damagePerHit = 2.0
	hardnessExponent = 0.85
	lifeMultiplier = 4.0
	hitIntervalTicks = 20
	stuckTicks = 30
	targetMemorySeconds = 70
	damageExpirySeconds = 5
	maxHardness = 0.0
	respectMobGriefing = true
	dropItems = true
	debugLog = false
```

From day `breakStartDay` on, a zombie that is **stuck on its way to a target** (a player, a villager or anything else it hunts; it cannot hit it and has stood still for 1.5 seconds) breaks the block in its way a little at a time, with cracks growing on the block and its arm swinging, then walks through.
It never digs while it walks freely.

- **The day** is the world's day time divided by 24000, the "Day" number on the F3 screen. `/time set` changes it (setting the time back
  turns the breaking off again) and a world with `doDaylightCycle` off keeps it frozen. The same day counts in the Nether and the End.
- **How long a block takes:** a block's "life" grows with its hardness (dirt 2, stone 6, planks 7, deepslate 10, iron door 16, obsidian 111) and
  a zombie hits once a second for 2 damage, the first hit at once: dirt takes 1 hit, stone 3 (about 2 seconds), planks 4 (about 3), deepslate 5
  (about 4). Obsidian would take almost a minute but is protected by default, see below.
  Several zombies on the same block add their damage, so a crowd breaks a wall faster; damage is forgotten 5 seconds after the last hit (never sooner than the next hit).
  A baby zombie hits for about 35%, and a zombie holding a tool breaks faster (an iron pickaxe on stone about 2.4 times).
- **Glass panes, iron bars, fences and walls** are broken like any other block, also with the target right behind them: a glass pane falls in one hit, a wooden fence or a cobblestone wall takes 4 hits (about 3 seconds), iron bars 8 (about 7).
- **Never broken:** the blocks in the tag `zombieapocalypseutilities:zombie_unbreakable` (spawners, vaults, bedrock, chests, barrels, ender chests,
  shulker boxes, obsidian, portals, command blocks, structure blocks, beacons, **iron doors and iron trapdoors**; add or remove entries with a
  datapack). Furnaces, hoppers, dispensers and other containers that are not in the tag can be broken, and what they hold spills out. `maxHardness` (0 = no limit) also stops blocks above a hardness, for example 1.5 leaves stone as the hardest thing zombies break.
- **Drops:** with `dropItems = true` (default) a broken block drops what its loot table gives with no tool, so stone drops cobblestone and ores drop their item (a player with an empty hand would get nothing). `false` drops nothing.
- **mobGriefing:** with `respectMobGriefing = true` (default) the `mobGriefing` game rule off stops the breaking, and so does a protection mod that
  vetoes mob griefing. Set it to `false` to break blocks even with the rule off.
- **Climbing out of pits:** when the target is higher than the zombie (for example the zombie fell into a hole with walls two or three blocks high), it does not dig a tunnel: it keeps the block at its feet as a step and breaks only the blocks that stop it from stepping up (the ones above the step and the one over its own head, if there is a roof), then repeats on the next column, which makes a staircase out of the wall. A fence or a wall is too tall to be a step, so it is broken. On level ground, or with the target lower, it breaks the blocks at its feet and head and walks through. With the target almost straight above (2.6 blocks or more) or below, it digs straight up or down (digging down has no automated test).
- **Lost targets:** a vanilla zombie forgets its target about 3 seconds after losing sight of it. With `targetMemorySeconds` (70) the zombie remembers the last
  place it saw the target and keeps digging towards it for that long (0 = vanilla). The memory sees nothing through walls and loads no chunk. A player who switches to creative or spectator is forgotten at once.
- **Who breaks:** only the mobs in `breakers` (same entry syntax as `sunImmunity.mobs`). A mob added to the list while the game runs only breaks after it next
  joins the world; a mob removed stops at once.
- Broken blocks are not restored. A block makes its usual sound when it breaks; the single hits are silent.

### Building: climbing

```toml
[blockBreakingAndBuilding]
	buildStartDay = 14
	placedBlocks = ["minecraft:overworld=minecraft:dirt", "minecraft:the_nether=minecraft:netherrack", "minecraft:the_end=minecraft:end_stone", "*=minecraft:dirt"]
	placedBlockLifetimeSeconds = 0
	climb = true
	maxBlocksPerMob = 24
	maxBlocksPerArea = 64
	areaRadius = 8
	bridge = true
	bridgeIntervalTicks = 20
	maxBridgeLength = 10
	cover = true
	coverIntervalTicks = 10
```

From day `buildStartDay` (the same F3 day as above) a zombie that is **stuck below a target that is higher than it** (more than a block higher, and less than a block and a half away sideways: a player on a tower, on a roof, in a tree) jumps and puts a block under itself at the top of the jump, over and over, making a pillar until it can step up to the target. It does not build while it walks freely, and it builds only if there is room above its head.

- **The block** is chosen per dimension: dirt in the Overworld, netherrack in the Nether, end stone in the End, and `*` for any other dimension (another mod's). Edit the list to change it; a dimension with neither its own entry nor `*` gets no building. Blocks that fall (sand, gravel, also the suspicious ones) or are not full cubes (slabs, soul sand) are ignored, with a warning in the log.
- **Flowers, torches and the like do not stop it:** a climbing zombie breaks what is small and has no solid body in the cell where its block must go (flowers, saplings, crops, torches, rails, redstone dust, buttons, pressure plates), with the usual drop. Signs, cobwebs, carpets and protected blocks stay. It climbs from dirt path, farmland, soul sand and mud too; from a slab or a carpet it cannot (a jump from there is too low).
- **Zombies do not break blocks that mobs placed:** a pillar, a bridge block or a cover block is left alone by every zombie, so zombies do not chew each other's pillars. You can break them as usual. The protection lasts while the server runs and the block is still in the list of placed blocks (at most 4096, the oldest is forgotten first): after the world is closed and opened again, old blocks are ordinary blocks again. A pillar left in a one-block-wide corridor can block other zombies for good. The blocks stay in the world, unless `placedBlockLifetimeSeconds` is above 0: then each one disappears that many seconds after it was placed. The list of placed blocks lives in memory only: blocks placed before the server was last started never disappear.
- **Limit, a platform over the zombie's head:** when the target stands on a floating platform, the zombie pillars up until its head touches the platform and then has to break a block of it. That takes several seconds, because the climb gives up for 5 seconds when there is no room to jump and the breaking works slowly on stone. In a test with platforms 5 to 12 blocks up, five of six zombies reached the target in 15 to 25 seconds; the sixth was still climbing when the test was last checked.
- **Limits against piles:** because zombies never chew placed blocks, they keep counting for `maxBlocksPerArea` until you break them, so several zombies building next to each other can reach the area limit. If you raise `maxBlocksPerMob` to reach a tall platform, raise `maxBlocksPerArea` too. A zombie stops after `maxBlocksPerMob` blocks, climbing, bridging and covering together (it counts again when the zombie is loaded again) and no block is placed while `maxBlocksPerArea` placed blocks are within `areaRadius` blocks of the spot.
- **Respect:** `respectMobGriefing` (above) also stops the building, and protection mods can veto each placement (the NeoForge `EntityPlaceEvent`).
- **Who builds:** the same mobs as break blocks (`breakers`). The target memory (`targetMemorySeconds`) is used too, so a zombie keeps climbing after the player ducks behind a parapet.
- **Climbing and the staircase:** when the zombie is in a pit and the target is higher, the staircase (breaking) acts from 0.75 blocks away and the climb from less than 1.5, so close to the target both can act.
- **A known stall:** in about 2% of the test climbs the zombie walks off its own pillar and then stays at the foot of the tower.

### Building: bridging

A zombie that is **stuck at the edge of a chasm** with its target across, at about its own height (within a block and a quarter up or down) and more than 2 blocks away, places a block on the floor in front of itself, walks onto it, and repeats, one block per second (`bridgeIntervalTicks`), until there is firm floor ahead or it has added `maxBridgeLength` blocks. The limit is **per zombie**: another one that reaches the end can add as many again, so a group crosses wider gaps than one zombie. It builds the same block as climbing, from the same day (`buildStartDay`), with the same respect for `mobGriefing`, protection mods and the limits above.

- **Only where the zombie is stuck.** The bridge is built when the zombie has stood still at the edge for 1.5 seconds (`stuckTicks`) with its target across. A hole **2 blocks deep or less** is jumped into as in vanilla (nothing is built). Deeper ones can stop the zombie at the edge, because the bottom is farther from its target than the edge is (measured: floors 6, 9 and 12 below leave a zombie at the edge on Normal; a 3-block pit does when it is narrow), and a zombie stuck there bridges them, as it does a chasm without a floor.
- **Lava is always bridged**, however shallow (a one-block puddle too): the pathfinding never walks into lava. **Water is never bridged:** zombies swim.
- **A bridge goes straight** along the longer horizontal direction to the target, one cell ahead at a time. It does not start if there is a block (that is the breaking's job) or a fluid at the zombie's feet or head level ahead.
- **Turn it off** with `bridge = false`; climbing and covering keep working. All three share `maxBlocksPerMob`.
- Not supported: bridges to a target more than about a block higher or lower (at a deep edge the zombie just waits) and diagonal bridges.

### Building: covering dangers

A zombie that chases a target looks at the **next 3 steps of the path the game already computed for it**. If one of them is a danger, it places the block of its dimension there before stepping on it, and hops onto the block: it takes no damage, and the fire is gone. One block per `coverIntervalTicks` (10 = half a second) at most, so a strip of fire or magma is covered cell by cell as the zombie goes, from day `buildStartDay`, with the same respect for `mobGriefing`, protection mods and the block limits as climbing and bridging (the three share `maxBlocksPerMob`).

- **Which dangers:** the block tag `zombieapocalypseutilities:zombie_danger` (a datapack can add to or replace it). By default: **fire, soul fire and the magma block.** Fire is replaced by the block; a magma floor gets the block on top of it, one step up.
- **Why fire and magma, not cactus or lava:** a vanilla zombie walks straight through fire, magma and campfires, so there is something to cover; but it **stops** in front of cactus, sweet berry bushes, powder snow and lava. The breaking can get it through a cactus, not through the other three. A campfire and a cobweb are not covered (a campfire stands in its own cell and cannot be replaced; a cobweb only slows).
- **Only with a target and room above:** a zombie that wanders does not build, and a cell with a low ceiling is left alone (the zombie could not stand on the block).
- **Turn it off** with `cover = false`.
- Not supported: lava at the feet level and powder snow in the way are not covered; the zombie just waits.

## Module E - zombie drops

```toml
[zombieDrops]
	enabled = true
	dropSources = ["minecraft:skeleton", "minecraft:creeper", "minecraft:spider", "minecraft:enderman", "minecraft:blaze", "minecraft:wither_skeleton"]
	dropDimensions = ["minecraft:overworld", "minecraft:the_nether"]
	debugLog = false
```

A zombie also drops what the mobs removed by module B would have dropped, at the rate those mobs would have spawned in that biome
(or structure): in a common Overworld biome about 19 bones, 19 gunpowder and 19 string per 100 zombie kills, 6 spider eyes per 100 kills
by a player and 1 ender pearl per 100 kills (measured in a 20 000-kill simulation). Where only endermen spawn (the warped
forest, and the End once you list it) it is about 50 pearls per 100 kills. Looting works, and rare drops need
a kill by a player, as in vanilla. Skeletons give only bones (no arrows) and creepers only gunpowder (no music discs).

- **On by default**: skeleton, creeper, spider, enderman, blaze and wither skeleton, in the Overworld and the Nether, so blaze rods (brewing, eyes of ender) and wither skeleton skulls can still be obtained (both only inside a Nether fortress). Everything else is off until you list it.
- **Turning on more:** add the mob to `dropSources` (for example `minecraft:ghast`, `minecraft:witch`, `minecraft:slime`) and,
  for the End, add `minecraft:the_end` to `dropDimensions`. A mob's drops need **both**.
- **Mobs with drops:** skeleton, creeper, spider, enderman, witch, slime, magma cube, ghast, blaze, wither skeleton, zombified piglin,
  hoglin, drowned, stray, bogged and guardian. There are drops only for the three vanilla dimensions.
- **Blaze rods, wither skeleton skulls and prismarine** only drop **inside** the matching structure (Nether fortress, ocean monument), like
  the mobs only spawn there; inside a structure with its own mob list the biome's drops are off, as in vanilla. Zombies do not spawn in water, so prismarine only drops if a
  zombie is brought into a monument. Once their mobs are in `dropSources`, ghast tears, magma cream and gold drop by Nether biome
  (basalt deltas, crimson forest, nether wastes...), and the drops of stray, bogged and drowned in their own biomes.
- **Slime and magma cube** count the whole family (slimes split): 4.3 slimeballs per replaced slime and 0.42 magma cream per replaced magma cube
  (vanilla gives a bit more on high difficulty). With slime listed, every zombie in a common Overworld biome can give slimeballs, on the
  surface too (about 0.8 per zombie).
- A mob's drops are used only while module B replaces it. With module B off, or a mob listed in its `allowedMobs`, zombies give
  nothing extra for that mob, so a real creeper's gunpowder is not doubled.
- No drops at all for: phantom (module B denies phantoms: no membrane), elder guardian (no sponge), cave spider, silverfish, evoker, vindicator,
  ravager, vex, piglin brute, shulker, breeze and endermite (no spawn list to base a rate on). Husks and zombie villagers add nothing because
  the zombie already drops what they drop.
- Every plain zombie gives the extras, daytime, horde and spawner zombies included (farming pearls and gunpowder at spawner houses works). A fortress blaze spawner makes zombies,
  which drop by the fortress list (about 36% blaze), not 100% blaze.
- **If you use InControl's `loot.json` for these drops, remove those rules** (keep a backup) or the drops double.

## Module F - zombie horde

A steady trickle of zombies around the players. It is **not** a wave that walks to the player (that is what the mod The Hordes does,
and it can stay installed). Once a second, in each listed dimension, with the chance `chancePerSecond`, it tries to place
`minAmount` to `maxAmount` zombies. Each attempt picks one player at random and a random spot `minDistance` to `maxDistance`
blocks away from them (straight line, height included). Zombies are plain `minecraft:zombie`, scattered (not in packs), and follow the normal
despawn rules (one that stays far from every player disappears after a while).

| Key (`[zombieHorde]`) | Default | Meaning |
|---|---|---|
| `enabled` | `true` | switches the module on or off |
| `chancePerSecond` | `0.8` | chance (0 to 1) that the horde acts in a given second |
| `attempts` | `20` | places tried each time it acts, at most |
| `minAmount`, `maxAmount` | `2`, `8` | zombies wanted each time, drawn from `minAmount` to `maxAmount`, **both included** |
| `minDistance`, `maxDistance` | `26`, `80` | distance from the player, in blocks; no zombie appears nearer than `minDistance` to **any** player |
| `maxZombies` | `40` | the horde stops while this many `minecraft:zombie` are loaded in the dimension, whatever their origin (0 = no limit) |
| `startDay` | `0` | works from this day (the "Day" of the F3 screen); 0 = from the start |
| `dimensions` | `["minecraft:overworld"]` | dimensions where it works |
| `debugLog` | `false` | logs every round that spawned zombies |

What to know:
- Zombies appear **day and night, on the surface and in caves**, with no light or biome rule, and in lit places. In
  daylight they burn unless module C protects them (it does by default). The place is drawn like this: a random column,
  then a random height from the world bottom up to the surface, then down to the first cell where a zombie can stand.
  So a cave floor is chosen far more often than the open surface (a floor under 40 solid cells is 40 times as likely as
  the surface; interiors under a roof are favoured too, so the horde mostly shows up in caves and buildings); nothing is placed below y = 1 or above y = 256 (fixed for now), so there is no horde
  in deepslate caves below y = 0 and none on a default superflat world. Over deep ocean it almost never spawns one (the places it
  draws there are under water).
- `maxZombies` counts **every** `minecraft:zombie` in the dimension, shared by all players, including the ones module B
  makes from other mobs. With module B on, ordinary spawns can fill the limit by themselves and stop the horde: raise it
  if you see that. A round also never goes past the limit.
- Only chunks that are loaded and ticking are used (no chunk is ever loaded for this), so a `maxDistance` beyond the
  server's simulation distance only lowers the chances. Nothing spawns on Peaceful, with the `doMobSpawning` game rule off, while the game is frozen (`/tick freeze`), outside the world border, or with no player in the dimension.
- The module spawns for non-spectator players that are alive; with several players one round can be spread among them and the
  limit is shared.
- **Migrating from InControl:** remove the `ic_horda` rule from `config/incontrol/spawner.json`, or both run and the amount
  doubles.
