#!/usr/bin/env python3
"""Compare the active CE4 Campaign role table with the PC Build B room pool."""
import collections
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parents[2]
DOOR = ROOT / "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/DoorShuffle.java"
PC = ROOT / "Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData"

src = DOOR.read_text()
block = src[src.index("Campaign(long seed, Options o)"):src.index("void build()")]

roles = {}


def add(kind, room, rest):
    roles.setdefault(room, []).append((kind, [int(x, 16) for x in re.findall(r"0x[0-9a-fA-F]+", rest)]))


# for (int id : new int[]{...}) ... regular(id, ...) / forward(id,...)
for m in re.finditer(r"for \(int id : new int\[\]\{([^}]*)\}\)\s*\n?\s*candidates\.add\((\w+)\(id([^)]*)\)\)", block):
    for tok in re.findall(r"0x[0-9a-fA-F]+", m.group(1)):
        add(m.group(2), int(tok, 16), m.group(3))
for m in re.finditer(r"\b(regular|forward|secondary|single|story)\((0x[0-9a-fA-F]+)([^)]*)\)", block):
    add(m.group(1), int(m.group(2), 16), m.group(3))

pool = collections.defaultdict(set)
for p in PC.rglob("r*_015.txt"):
    m = re.match(r"r([0-9a-f]{3})_", p.name)
    if not m:
        continue
    rel = p.relative_to(PC)
    if rel.parts[0] in ("AllFiles", "ShuffledRooms"):
        continue
    pool[int(m.group(1), 16)].add("/".join(rel.parts[:2]))

print("campaign roles:", len(roles))
print("\nPC pool rooms missing from the active Campaign roles:")
for r in sorted(pool):
    if r not in roles:
        print("  r%03x  %s" % (r, sorted(pool[r])))
print("\nCampaign roles not in the PC pool (US seams / script anchors):")
for r in sorted(roles):
    if r not in pool:
        print("  r%03x  %s" % (r, roles[r]))
print("\nIn both:")
for r in sorted(pool):
    if r in roles:
        print("  r%03x  ce4=%s pc=%s" % (r, roles[r], sorted(pool[r])))
