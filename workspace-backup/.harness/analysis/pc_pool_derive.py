#!/usr/bin/env python3
"""Derive a GC door-area pool from the PC Build B DoorRandomizerData + restrictions.

For each PC pool room we map PC door event numbers to USA GameCube door areas by
matching destination stage/room (and arrival part where needed) between the PC room
template and gc_survey.json, then translate the PC restriction allowlists into GC
areas. Output feeds the Java PcDoorPool table.
"""
import collections
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
PC = ROOT / "Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData"
SURVEY = ROOT / ".harness/analysis/gc_survey.json"

# PC restriction dictionaries, transcribed from
# CE4-fork/port/docs/pc-build-b-door-restriction-data.md (PC event numbers).
KEY_SOURCE = {
    0x101: [25], 0x118: [4], 0x201: [33], 0x211: [0], 0x306: [4, 5],
    0x208: [1], 0x20D: [16], 0x31B: [1], 0x31C: [0], 0x30D: [1], 0x316: [1],
}
IGNORED_SOURCE = {
    0x10E: [4, 5], 0x206: [0, 1, 2], 0x214: [8], 0x217: [7],
    0x210: [3, 4], 0x219: [2, 3],
}
REGULAR_ALLOW = {
    0x10A: [0, 1], 0x11A: [0, 1], 0x20C: [0, 1, 2], 0x20F: [0, 2],
    0x30B: [0, 1], 0x30E: [0, 1], 0x31D: [4, 5, 8], 0x103: [0, 1],
    0x107: [0, 1], 0x109: [0, 1, 3], 0x111: [2, 20], 0x119: [0, 1, 6],
    0x205: [0, 1], 0x207: [0, 1], 0x219: [0, 1], 0x303: [0, 1],
    0x304: [0, 1], 0x309: [0, 1], 0x317: [0, 1], 0x318: [0, 16],
    0x321: [0, 1], 0x325: [0, 1], 0x326: [7, 1], 0x330: [0, 1, 2],
}
ONE_WAY = {
    0x11D: dict(dst=[0], src=[1]), 0x11E: dict(dst=[0], src=[1]),
    0x101: dict(dst=[0], src=[2, 25]), 0x118: dict(dst=[3], src=[1, 4]),
    0x201: dict(dst=[6], src=[7, 33]), 0x203: dict(dst=[0], src=[1]),
    0x209: dict(dst=[1], src=[0]), 0x211: dict(dst=[1], src=[0, 2, 3, 11]),
    0x21A: dict(dst=[0], src=[14]), 0x223: dict(dst=[0], src=[15]),
    0x306: dict(dst=[1, 3], src=[4, 5]), 0x225: dict(dst=[0], src=[6, 18]),
    0x10B: dict(dst=[0], src=[8]), 0x10C: dict(dst=[0], src=[2]),
    0x11C: dict(dst=[0], src=[1, 2]), 0x20A: dict(dst=[1], src=[0, 4]),
    0x20B: dict(dst=[1], src=[0]), 0x20D: dict(dst=[27], src=[10, 16]),
    0x21D: dict(dst=[11], src=[12]),
}


def parse_pc_room(path):
    """Return dict event_number -> (type, dst_stage, dst_room, index)."""
    txt = path.read_text(errors="replace").replace("\r", "")
    out = {}
    for block in txt.split("# Event ")[1:]:
        head = block.splitlines()[0].strip()
        try:
            ev = int(head)
        except ValueError:
            continue
        typ = re.search(r"\n# ([^\n]+)\n", block)
        name = typ.group(1) if typ else ""
        if "Room Change" not in name:
            continue
        dst = re.search(r"DestinationRoom = (0x[0-9a-fA-F]+)", block)
        stg = re.search(r"DestinationStage = (0x[0-9a-fA-F]+)", block)
        idx = re.search(r"\nIndex = (0x[0-9a-fA-F]+)", block)
        out[ev] = dict(dst_stage=int(stg.group(1), 16) if stg else 0,
                       dst_room=int(dst.group(1), 16) if dst else None,
                       index=int(idx.group(1), 16) if idx else None)
    return out


def main():
    gc = collections.defaultdict(list)
    for key, info in json.loads(SURVEY.read_text()).items():
        if "error" in info:
            continue
        st, room = key.split("/")
        r = int(room[1:], 16)
        for d in info.get("event", {}).get("doors", []):
            gc[r].append(d)

    path_of = {}
    cats = collections.defaultdict(set)
    for p in sorted(PC.rglob("r*_015.txt")):
        m = re.match(r"r([0-9a-f]{3})_", p.name)
        if not m:
            continue
        rel = p.relative_to(PC)
        if rel.parts[0] in ("AllFiles", "ShuffledRooms"):
            continue
        r = int(m.group(1), 16)
        path_of.setdefault(r, p)
        cats[r].add("/".join(rel.parts[:-1]))

    for room in sorted(path_of):
        pc = parse_pc_room(path_of[room])
        gdoors = gc.get(room, [])
        # map (dst_stage, dst_room) -> GC areas in order
        by_dest = collections.defaultdict(list)
        for d in gdoors:
            by_dest[(d["stage"], d["room"])].append(d["area"])
        ev_to_area = {}
        for ev, info in sorted(pc.items()):
            key = (info["dst_stage"], info["dst_room"])
            areas = by_dest.get(key)
            if not areas:
                ev_to_area[ev] = None
                continue
            if len(areas) == 1:
                ev_to_area[ev] = areas[0]
            else:
                # tie: pick by order among unused
                pick = next((a for a in areas if a not in ev_to_area.values()), areas[0])
                ev_to_area[ev] = pick
        print("r%03x  cats=%s" % (room, sorted(cats[room])))
        print("   ev->area %s" % {e: ev_to_area.get(e) for e in sorted(pc)})
        print("   gc doors %s" % [(d["area"], d["stage"], d["room"], d["part"]) for d in gdoors])
        if room in REGULAR_ALLOW:
            print("   REGULAR allow %s -> %s" % (
                REGULAR_ALLOW[room],
                [ev_to_area.get(e) for e in REGULAR_ALLOW[room]]))
        if room in ONE_WAY:
            print("   ONEWAY dst %s->%s src %s->%s" % (
                ONE_WAY[room]["dst"],
                [ev_to_area.get(e) for e in ONE_WAY[room]["dst"]],
                ONE_WAY[room]["src"],
                [ev_to_area.get(e) for e in ONE_WAY[room]["src"]]))
        if room in KEY_SOURCE:
            print("   KEY src %s -> %s" % (
                KEY_SOURCE[room], [ev_to_area.get(e) for e in KEY_SOURCE[room]]))
        if room in IGNORED_SOURCE:
            print("   IGNORED %s -> %s" % (
                IGNORED_SOURCE[room], [ev_to_area.get(e) for e in IGNORED_SOURCE[room]]))


if __name__ == "__main__":
    main()
