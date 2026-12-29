#!/usr/bin/env python3
"""Generates the loot tables of module E (zombie_extras/overworld.json, nether.json, the_end.json) from the vanilla data.

A plain zombie gives the drops of the mobs module B removed, at the rate those mobs would have spawned. For every
"area" (a group of biomes that share one monster spawn list, or a structure with its own list) and every mob of that
list that has drops, the script writes one pool per item pool of the mob's vanilla loot table:
  1. the area condition (a `location_check` on the biome list; the default group of a dimension also covers biomes
     the vanilla data does not know, for example another mod's, by excluding the other groups' biomes),
  2. the mod's `drop_source` condition (module switch, `dropSources`, `dropDimensions`, module B replacing the mob; also
     the structure rule below),
  3. a `random_chance` equal to the mob's weight divided by the total weight of the area's list,
  4. the vanilla conditions of the pool (for example `killed_by_player`).
Each pool is independent, so switching one source off never changes the others.

Structures with their own list (fortress, monument, pillager outpost, swamp hut): inside them the vanilla game uses the
structure's list instead of the biome's, so their pools carry an `inside` rule (same piece or whole-box test as vanilla)
and every biome pool carries the matching `outside` rules.

What is left out, on purpose (design choice):
  - the zombie's own drops (rotten flesh, iron ingot, carrot, potato): the zombie table already gives them;
  - skeleton: only the bone; creeper: only gunpowder (no music discs);
  - guardian fish, froglights (frog kills), pillager ominous bottle (captains only);
  - mobs without a spawn list (cave spider, silverfish, evoker, vindicator, ravager, vex, piglin brute, shulker, breeze,
    endermite), phantom (module B denies it) and elder guardian.
Slime and magma cube are rebuilt (their vanilla drops depend on the size and the split): see slime_pools/magma_pools.
The script stops with an error if a copied pool has a condition on the dying mob itself (other than being on fire), because
that would silently never be true for a zombie.

Usage (vanilla data comes from the game's server resource jar; extract it once):
  unzip -qo <server resourcesOutput jar> 'data/minecraft/loot_table/entities/*' 'data/minecraft/worldgen/biome/*' \
        'data/minecraft/worldgen/structure/*' -d /path/to/vanilla
  python3 -I tools/gen_zombie_extras.py /path/to/vanilla
Writes src/main/resources/data/zombieapocalypseutilities/loot_table/zombie_extras/{overworld,nether,the_end}.json
"""
import collections
import copy
import glob
import json
import os
import sys

NETHER = {"nether_wastes", "soul_sand_valley", "crimson_forest", "warped_forest", "basalt_deltas"}
END = {"the_end", "end_highlands", "end_midlands", "end_barrens", "small_end_islands"}
DIMENSIONS = {"overworld": "minecraft:overworld", "nether": "minecraft:the_nether", "the_end": "minecraft:the_end"}
# structures with their own monster list: (dimension, id, box type of the spawn override)
STRUCTURES = [("nether", "fortress"), ("overworld", "monument"), ("overworld", "pillager_outpost"), ("overworld", "swamp_hut")]

ZOMBIES_OWN = {"minecraft:rotten_flesh", "minecraft:iron_ingot", "minecraft:carrot", "minecraft:potato"}
NOT_WANTED = {"minecraft:cod"}  # guardian fish
ONLY = {"skeleton": {"minecraft:bone"}, "creeper": {"minecraft:gunpowder"}}
FIRST = ["skeleton", "creeper", "spider", "enderman"]  # keeps the pool order of the first release (same random draws)


def uniform(lo, hi):
    return {"type": "minecraft:uniform", "min": lo, "max": hi}


def load(vanilla, path):
    with open(os.path.join(vanilla, path)) as f:
        return json.load(f)


def biome_lists(vanilla):
    """{biome id: {mob: total weight}} for every biome that has a monster list (the others are not listed)."""
    result = {}
    for path in sorted(glob.glob(os.path.join(vanilla, "data/minecraft/worldgen/biome/*.json"))):
        name = os.path.basename(path)[:-5]
        weights = collections.Counter()
        for entry in json.load(open(path)).get("spawners", {}).get("monster", []):
            weights[entry["type"].split(":")[1]] += entry["weight"]
        result[name] = dict(weights)
    return result


def dimension_of(biome):
    return "nether" if biome in NETHER else "the_end" if biome in END else "overworld"


def conditions_on_this(node, out):
    """Collects the conditions that look at the dying mob itself, other than being on fire."""
    if isinstance(node, dict):
        if node.get("condition") == "minecraft:entity_properties" and node.get("entity") == "this":
            if node.get("predicate") != {"flags": {"is_on_fire": True}}:
                out.append(node)
        for value in node.values():
            conditions_on_this(value, out)
    elif isinstance(node, list):
        for value in node:
            conditions_on_this(value, out)


def plain_pools(vanilla, mob):
    """The pools of the mob's vanilla table that a zombie should add (see the module docstring)."""
    table = load(vanilla, f"data/minecraft/loot_table/entities/{mob}.json")
    if "pools" not in table:
        return []
    keep = ONLY.get(mob)
    pools = []
    for pool in table["pools"]:
        pool = copy.deepcopy(pool)
        entries = []
        for entry in pool["entries"]:
            name = entry.get("name")
            if entry["type"] == "minecraft:loot_table":
                continue  # the guardian fish pool
            if entry["type"] == "minecraft:tag" or (name in ZOMBIES_OWN) or (keep is not None and name not in keep and entry["type"] == "minecraft:item"):
                entries.append(None)
            elif name in NOT_WANTED:
                entries.append(None)
            else:
                entries.append(entry)
        if keep is not None and any(e is None for e in entries) and all(e is None for e in entries):
            continue
        if all(e is None for e in entries):
            continue
        # a skipped entry of a weighted pool becomes an empty entry of the same weight, so the others keep their odds
        pool["entries"] = [e if e is not None else {"type": "minecraft:empty", "weight": src.get("weight", 1)}
                           for e, src in zip(entries, [x for x in pool["entries"] if x["type"] != "minecraft:loot_table"])]
        if not any(e["type"] != "minecraft:empty" for e in pool["entries"]):
            continue
        if keep is not None and not any(e.get("name") in keep for e in pool["entries"]):
            continue
        bad = []
        conditions_on_this(pool, bad)
        if bad:
            sys.exit(f"{mob}: a pool has a condition on the dying mob itself: {json.dumps(bad)[:200]}")
        pools.append(pool)
    return pools


def slime_pools(vanilla):
    """One slime spawn: size 1, 2 or 4 with equal odds (no difficulty bonus). Only size 1 drops, and a
    dying slime splits into 2 to 4 of half the size, so the family drops 1, 2-4 or 2-4 x 2-4 size-1 drops."""
    table = load(vanilla, "data/minecraft/loot_table/entities/slime.json")
    leaf = next(e for e in table["pools"][0]["entries"] if e["conditions"][0]["condition"] == "minecraft:inverted")  # not killed by a frog
    def times(count, entry):
        return {"type": "minecraft:loot_table", "value": {"type": "minecraft:entity", "pools": [{"rolls": count, "entries": [entry]}]}}
    entries = [leaf, times(uniform(2, 4), copy.deepcopy(leaf)), times(uniform(2, 4), times(uniform(2, 4), copy.deepcopy(leaf)))]
    return [{"rolls": 1, "bonus_rolls": 0.0, "entries": entries}]


def magma_pools(vanilla):
    """One magma cube spawn: size 1 (nothing), 2 (one cream roll) or 4 (itself and 2 to 4 size-2 children: 3 to 5 rolls)."""
    table = load(vanilla, "data/minecraft/loot_table/entities/magma_cube.json")
    leaf = copy.deepcopy(next(e for e in table["pools"][0]["entries"] if e["name"] == "minecraft:magma_cream"))
    leaf["conditions"] = [c for c in leaf["conditions"] if c["condition"] == "minecraft:inverted"]  # keep "not killed by a frog" only
    size4 = {"type": "minecraft:loot_table", "value": {"type": "minecraft:entity", "pools": [{"rolls": uniform(3, 5), "entries": [copy.deepcopy(leaf)]}]}}
    return [{"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:empty"}, leaf, size4]}]


def pools_of(vanilla, mob):
    if mob == "slime":
        return slime_pools(vanilla)
    if mob == "magma_cube":
        return magma_pools(vanilla)
    if mob == "pillager":
        return []
    return plain_pools(vanilla, mob)


def struct_spec(vanilla, name):
    data = load(vanilla, f"data/minecraft/worldgen/structure/{name}.json")
    override = data["spawn_overrides"]["monster"]
    box = "piece" if override["bounding_box"] == "piece" else "full"
    weights = collections.Counter()
    for spawn in override["spawns"]:
        weights[spawn["type"].split(":")[1]] += spawn["weight"]
    return {"structure": f"minecraft:{name}", "box": box}, dict(weights)


def location_biomes(biomes):
    return {"condition": "minecraft:location_check", "predicate": {"biomes": [f"minecraft:{b}" for b in sorted(biomes)]}}


def order(mobs):
    return sorted(mobs, key=lambda m: (FIRST.index(m) if m in FIRST else len(FIRST), m))


def build(vanilla):
    biomes = biome_lists(vanilla)
    structures = {dim: [] for dim in DIMENSIONS}
    for dim, name in STRUCTURES:
        structures[dim].append(struct_spec(vanilla, name) + (name,))
    tables = {}
    stats = {}
    for dim in DIMENSIONS:
        groups = collections.OrderedDict()
        for biome, weights in sorted(biomes.items()):
            if dimension_of(biome) == dim:
                groups.setdefault(tuple(sorted(weights.items())), []).append(biome)
        default_signature = max(groups, key=lambda s: len(groups[s]))
        if dim == "nether":
            default_signature = tuple(sorted(biomes["nether_wastes"].items()))
        others = [b for s, bs in groups.items() if s != default_signature for b in bs]
        outside = [spec for spec, _weights, _name in structures[dim]]
        areas = [("default", default_signature, None)] + [(f"group{i}", s, bs) for i, (s, bs) in enumerate(groups.items()) if s != default_signature]
        pools = []
        for label, signature, group_biomes in areas:
            weights = dict(signature)
            total = sum(weights.values())
            if group_biomes is None:
                area = [] if not others else [{"condition": "minecraft:inverted", "term": location_biomes(others)}]
            else:
                area = [location_biomes(group_biomes)]
            for mob in order(weights):
                for pool in pools_of(vanilla, mob):
                    cond = [{"condition": "zombieapocalypseutilities:drop_source", "mob": f"minecraft:{mob}", "dimension": DIMENSIONS[dim], "outside": outside}]
                    cond = [dict(cond[0])] if outside else [{k: v for k, v in cond[0].items() if k != "outside"}]
                    # the cheap biome test goes first, so the structure rules and the debug line only run for the area the zombie is in
                    cond = area + cond + [{"condition": "minecraft:random_chance", "chance": round(weights[mob] / total, 6)}] + pool.get("conditions", [])
                    pools.append({"rolls": pool["rolls"], "bonus_rolls": pool.get("bonus_rolls", 0.0), "conditions": cond, "entries": pool["entries"]})
        for spec, weights, name in structures[dim]:
            total = sum(weights.values())
            for mob in order(weights):
                for pool in pools_of(vanilla, mob):
                    cond = [{"condition": "zombieapocalypseutilities:drop_source", "mob": f"minecraft:{mob}", "dimension": DIMENSIONS[dim], "inside": spec},
                            {"condition": "minecraft:random_chance", "chance": round(weights[mob] / total, 6)}] + pool.get("conditions", [])
                    pools.append({"rolls": pool["rolls"], "bonus_rolls": pool.get("bonus_rolls", 0.0), "conditions": cond, "entries": pool["entries"]})
        tables[dim] = {"type": "minecraft:entity", "pools": pools}
        stats[dim] = (len(pools), len(areas), len(structures[dim]))
    return tables, stats


def main(vanilla, outdir):
    tables, stats = build(vanilla)
    os.makedirs(outdir, exist_ok=True)
    for dim, table in tables.items():
        with open(os.path.join(outdir, f"{dim}.json"), "w") as f:
            json.dump(table, f, indent=2)
            f.write("\n")
        print(f"{dim}: {stats[dim][0]} pools, {stats[dim][1]} biome groups, {stats[dim][2]} structures", file=sys.stderr)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
    main(sys.argv[1], os.path.join(root, "src/main/resources/data/zombieapocalypseutilities/loot_table/zombie_extras"))
