#!/usr/bin/env python3
"""Classify the PC shipped sample's changed destination rooms (single-door vs not)."""
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import pc_shuffled_sample as S

PC = pathlib.Path("Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData")
single = set()
for p in (PC / "SingleDoorRooms").glob("**/*.txt"):
    m = re.match(r"r([0-9a-f]{3})_", p.name)
    if m:
        single.add(int(m.group(1), 16))
pool = {}
for d, rec in (("RegularRooms", False), ("SingleDoorRooms", True),
               ("SecondaryOnlyOneWayRooms", True), ("TwoDoorOneWayRooms", True)):
    pat = "**/r*_01[56].txt" if rec else "r*_01[56].txt"
    for p in sorted((PC / d).glob(pat)):
        room = int(re.match(r"r([0-9a-f]{3})_", p.name).group(1), 16)
        pool.setdefault(room, p)
changed = {}
for sd in sorted(p for p in (PC / "ShuffledRooms").iterdir() if p.is_dir() and p.name.startswith("r")):
    f = sd / (sd.name + ".txt")
    room = int(re.match(r"r([0-9a-f]{3})_", sd.name).group(1), 16)
    tpl = pool.get(room) or (PC / "AllFiles" / (sd.name + ".txt"))
    a, b = S.blocks(tpl), S.blocks(f)
    for ev in sorted(set(a) | set(b)):
        ba, bb = a.get(ev, {}), b.get(ev, {})
        if (ba.get("type") or "").lower() != "0x1" and (bb.get("type") or "").lower() != "0x1":
            continue
        if (ba.get("dsts"), ba.get("dstr"), ba.get("x")) == (bb.get("dsts"), bb.get("dstr"), bb.get("x")):
            continue
        changed[(room, ev)] = (int(bb["dstr"], 16), int(bb["dsts"], 16))
dest_single = 0
non = []
for k, (dr, ds) in changed.items():
    d = (ds << 8) | dr
    if d in single:
        dest_single += 1
    else:
        non.append((k, d))
print("changed:", len(changed), "dest in single-door rooms:", dest_single, "non-single:", len(non))
for k, d in non[:80]:
    print("  r%03x:%d -> r%03x" % (k[0], k[1], d))
