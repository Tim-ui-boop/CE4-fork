#!/usr/bin/env python3
"""Map PC door event IDs to USA GameCube door areas for every PC pool room.

PC room templates list door events with an ID (PC event number) and a destination
point/stage/room. The GC survey lists doors with area numbers and destination
room/part. Match each PC door event to the GC door with the same destination room,
using the destination coordinates to disambiguate multiple doors to one room.
"""
import collections
import json
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parents[2]
SURVEY = ROOT / ".harness/analysis/gc_survey.json"
PC = ROOT / "Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData"

gc = collections.defaultdict(list)
stage_of = {}
for key, info in json.loads(SURVEY.read_text()).items():
    if "error" in info:
        continue
    st, room = key.split("/")
    r = int(room[1:], 16)
    stage_of[r] = int(st[-1])
    for d in info.get("event", {}).get("doors", []):
        gc[r].append(d)

# The official Return/*.txt files carry both sides of each vanilla link with PC
# coordinates, converted to GC axes by DoorCatalog. Build a destination map from the
# PC templates themselves instead.
def parse_pc_room(path):
    txt = path.read_text(errors="replace")
    events = []
    cur = None
    for line in txt.splitlines():
        line = line.strip()
        if line.startswith("# Event "):
            cur = {"id": None, "type": None, "dst_room": None, "dst_stage": None,
                   "x": None, "y": None, "z": None}
            events.append(cur)
            continue
        if cur is None or "=" not in line:
            continue
        k, v = [x.strip() for x in line.split("=", 1)]
        try:
            if k == "ID":
                cur["id"] = int(v, 16)
            elif k == "Type":
                cur["type"] = int(v, 16)
            elif k == "DestinationRoom":
                cur["dst_room"] = int(v, 16)
            elif k == "DestinationStage":
                cur["dst_stage"] = int(v, 16)
            elif k == "DestinationPoint_X":
                cur["x"] = float(v)
            elif k == "DestinationPoint_Y":
                cur["y"] = float(v)
            elif k == "DestinationPoint_Z":
                cur["z"] = float(v)
        except ValueError:
            pass
    return [e for e in events if e["type"] == 1 and e["id"] is not None]

pool = {}
for p in sorted(PC.rglob("r*_015.txt")):
    m = re.match(r"r([0-9a-f]{3})_", p.name)
    if not m:
        continue
    rel = p.relative_to(PC)
    if rel.parts[0] in ("AllFiles", "ShuffledRooms"):
        continue
    pool.setdefault(int(m.group(1), 16), p)

for room in sorted(pool):
    pe = parse_pc_room(pool[room])
    gd = gc.get(room, [])
    print("r%03x pc=%s" % (room, [(e["id"], e["dst_room"], e["dst_stage"]) for e in pe]))
    print("      gc=%s" % ([(d["area"], d["room"], d["stage"], d["part"]) for d in gd],))
