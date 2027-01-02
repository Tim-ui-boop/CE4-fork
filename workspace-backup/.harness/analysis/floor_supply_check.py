#!/usr/bin/env python3
"""Check floorSupplies lists in ItemShuffle against the GC survey item records."""
import json
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parents[2]
ITEM = ROOT / "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java"
survey = json.loads((ROOT / ".harness/analysis/gc_survey.json").read_text())
by_room = {}
for key, info in survey.items():
    if "error" in info:
        continue
    room = int(key.split("/r")[1], 16)
    by_room[room] = info.get("items", [])

src = ITEM.read_text()
block = src[src.index("private static int[] floorSupplies"):]
block = block[:block.index("\n  }")]
for m in re.finditer(r"case (0x[0-9a-fA-F]+): return new int\[\]\s*\{([^}]*)\}", block):
    room = int(m.group(1), 16)
    slots = [int(x.strip(), 16) for x in m.group(2).split(",") if x.strip()]
    items = {it["no"]: it for it in by_room.get(room, [])}
    print("r%03x slots=%d" % (room, len(slots)))
    for s in slots:
        it = items.get(s)
        print("   slot 0x%02x -> %s" % (s, it))
