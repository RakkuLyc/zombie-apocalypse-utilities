#!/usr/bin/env python3
"""Writes the empty structure templates used by GameTests: empty (3x3x3 of air) and arena (9x6x9 of air, for the
block-breaking tests that need room for a wall and a target).
Usage: python3 tools/make_empty_structure.py
Output: src/main/resources/data/zombieapocalypseutilities/structure/empty.nbt and arena.nbt
Pure standard library; NBT is written by hand (big-endian, gzip)."""
import gzip, struct, pathlib

def s(v):  b = v.encode(); return struct.pack(">H", len(b)) + b
def tag(t, name, payload): return bytes([t]) + s(name) + payload
def i32(v): return struct.pack(">i", v)

def int_list(vals): return bytes([3]) + i32(len(vals)) + b"".join(i32(v) for v in vals)
def comp_list(items): return bytes([10]) + i32(len(items)) + b"".join(items)

END = b"\x00"
palette_entry = tag(8, "Name", s("minecraft:air")) + END
block_entry = tag(9, "pos", int_list([0, 0, 0])) + tag(3, "state", i32(0)) + END

def write(name, size):
    root = (tag(3, "DataVersion", i32(3955))                      # Minecraft 1.21.1
            + tag(9, "size", int_list(list(size)))
            + tag(9, "palette", comp_list([palette_entry]))
            + tag(9, "blocks", comp_list([block_entry]))
            + tag(9, "entities", comp_list([]))
            + END)
    data = bytes([10]) + s("") + root
    base = pathlib.Path(__file__).resolve().parent.parent
    out = base / f"src/main/resources/data/zombieapocalypseutilities/structure/{name}.nbt"
    out.write_bytes(gzip.compress(data, mtime=0))
    print("wrote", out.relative_to(base), len(data), "bytes before gzip")

write("empty", (3, 3, 3))
write("arena", (9, 6, 9))
