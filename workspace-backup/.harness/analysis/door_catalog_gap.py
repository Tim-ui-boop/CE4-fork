#!/usr/bin/env python3
"""List the GameCube door sockets missing from DoorCatalog, paired from the PC templates.

DoorCatalog is the table the door randomizer uses for every door position it writes.
It covers 178 of the 265 door records on the US discs. A permuted room whose door is
absent from the table cannot be shuffled safely, because the generator has no arrival
point to write for it. This script finds those missing sockets and resolves them from the
PC Build B room templates, which agree with the GameCube survey on 246 of 247 sockets.

Usage:
  python3 .harness/analysis/door_catalog_gap.py            report only
  python3 .harness/analysis/door_catalog_gap.py --pairs    emit Pair lines, two per pair
"""
import collections
import json
import pathlib
import re
import sys

SURVEY = pathlib.Path(".harness/analysis/gc_survey.json")
PC_ROOT = pathlib.Path("Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData")
CATALOG = pathlib.Path(
    "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/DoorCatalog.java")

# The PC template disagrees with the US disc for exactly this socket; trust the disc.
KNOWN_MISMATCH = {(0x215, 2)}


def catalog_sockets():
    text = CATALOG.read_text()
    sockets = collections.defaultdict(set)
    for row in re.findall(r"new Pair\((.*?)\),\n", text):
        field = [x.strip() for x in row.split(",")]
        sockets[int(field[0], 16)].add(int(field[1], 16))
        sockets[int(field[7], 16)].add(int(field[8], 16))
    return sockets


def pc_templates():
    index = {}
    for path in PC_ROOT.rglob("r*_015.txt"):
        match = re.match(r"r([0-9a-f]{3})_", path.name)
        if match:
            index.setdefault(int(match.group(1), 16), path)
    doors = {}
    for room, path in index.items():
        text = path.read_text(errors="replace")
        blocks = re.split(r"# Event (\d+)\r?\n", text)
        out = {}
        for i in range(1, len(blocks), 2):
            body = blocks[i + 1]
            kind = re.search(r"^Type = (0x[0-9a-fA-F]+)", body, re.M)
            if not kind or int(kind.group(1), 16) != 1:
                continue
            index_field = re.search(r"^Index = (0x[0-9a-fA-F]+)", body, re.M)
            if not index_field:
                continue
            area = int(index_field.group(1), 16)
            if (room, area) in KNOWN_MISMATCH:
                continue
            out[area] = {
                "x": float(re.search(r"^DestinationPoint_X = (\S+)", body, re.M).group(1)),
                "y": float(re.search(r"^DestinationPoint_Y = (\S+)", body, re.M).group(1)),
                "z": float(re.search(r"^DestinationPoint_Z = (\S+)", body, re.M).group(1)),
                "ang": float(re.search(r"^DestinationFacingAngle = (\S+)", body, re.M).group(1)),
                "stage": int(re.search(r"^DestinationStage = (\S+)", body, re.M).group(1), 16),
                "room": int(re.search(r"^DestinationRoom = (\S+)", body, re.M).group(1), 16),
            }
        doors[room] = out
    return doors


def to_gamecube(pc):
    """Documented GC axis transform: gc_x=pc_x, gc_y=pc_z, gc_z=-pc_y, ang=rad(pc_deg)."""
    import math
    return (pc["x"], pc["z"], -pc["y"], math.radians(pc["ang"]))


def main():
    emit = "--pairs" in sys.argv
    survey = {}
    for key, info in json.loads(SURVEY.read_text()).items():
        if "error" not in info:
            survey[int(key.split("/r")[1], 16)] = info
    by_area = {}
    for room, info in survey.items():
        by_area[room] = {d["area"]: d for d in (info["event"].get("doors") or [])}
    have = catalog_sockets()
    templates = pc_templates()

    missing = set()
    for room, doors in by_area.items():
        for area in doors:
            if area not in have[room]:
                missing.add((room, area))

    pairs = []
    seen = set()
    unresolved = []
    pairs_skipped = []
    for room, area in sorted(missing):
        if (room, area) in seen:
            continue
        door = by_area[room][area]
        target = door["stage"] * 256 + door["room"]
        back = [a for a, o in by_area.get(target, {}).items()
                if o["stage"] * 256 + o["room"] == room]
        if not back:
            unresolved.append((room, area, "one-way / scripted"))
            continue
        other = back[0]
        if (target, other) in seen:
            continue
        a = templates.get(room, {}).get(area)
        b = templates.get(target, {}).get(other)
        if a is None or b is None:
            unresolved.append((room, area, "no PC template for one side"))
            continue
        seen.add((room, area))
        seen.add((target, other))
        # A door that arrives back in its own room is a scripted self-loop, not a
        # passage between two rooms, and an all-zero destination point would drop the
        # player at the origin. Neither can be shuffled safely.
        if target == room:
            pairs_skipped.append((room, area, "self-loop"))
            continue
        ax, ay, az, _ = to_gamecube(a)
        bx, by, bz, _ = to_gamecube(b)
        if (ax + ay + az) == 0.0 or (bx + by + bz) == 0.0:
            pairs_skipped.append((room, area, "zero destination point"))
            continue
        pairs.append((room, area, other, target, a, b))

    print("catalog sockets: %d   disc sockets: %d   missing: %d"
          % (sum(len(v) for v in have.values()),
             sum(len(v) for v in by_area.values()), len(missing)))
    print("resolvable reciprocal pairs: %d (%d sockets)"
          % (len(pairs), len(pairs) * 2))
    print("unresolved: %d" % len(unresolved))
    for room, area, why in unresolved[:20]:
        print("  r%03x area %d: %s" % (room, area, why))
    if pairs_skipped:
        print("skipped after pairing: %d" % len(pairs_skipped))
        for room, area, why in pairs_skipped:
            print("  r%03x area %d: %s" % (room, area, why))

    if emit:
        print()
        for room, area, other, target, a, b in pairs:
            ax, ay, az, aang = to_gamecube(a)
            bx, by, bz, bang = to_gamecube(b)
            print("    new Pair(0x%03x, 0x%02x, 0, %.2ff, %.2ff, %.2ff, %.5ff, "
                  "0x%03x, 0x%02x, 0, %.2ff, %.2ff, %.2ff, %.5ff),"
                  % (room, area, ax, ay, az, aang, target, other,
                     bx, by, bz, bang))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
