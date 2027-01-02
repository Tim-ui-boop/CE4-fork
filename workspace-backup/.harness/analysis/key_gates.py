#!/usr/bin/env python3
"""Which doors on the US discs actually need a key item, and which item each needs.

The room surveys carry `uses` records, but those are the trigger areas whose script waits on
an item -- not the doors themselves. This script reads the reconstructed room sources to pair
each "wait for item X" task with the door area it re-arms (`SceAtDataReset`), which is what
the player experiences as a locked door.

Cross-checked against the PC Build B `KeyItemRequiredSourceDoors` dictionary
(port/docs/pc-build-b-door-restriction-data.md), which lists the same doors by PC event number
(each PC door event's `Index` equals the GameCube area number).

Run: python3 .harness/analysis/key_gates.py
"""
import collections
import json
import pathlib
import re

ROOT = pathlib.Path(".")
SRC = ROOT / "CE4-fork" / "src"
SURVEY = ROOT / ".harness" / "analysis" / "gc_survey.json"

# PC Build B KeyItemRequiredSourceDoors, by room: [event numbers].
PC_KEY_DOORS = {
    0x101: [25], 0x118: [4], 0x201: [33], 0x211: [0], 0x306: [4, 5], 0x208: [1],
    0x20D: [16], 0x31B: [1], 0x31C: [0], 0x30D: [1], 0x316: [1],
}

# A "waits for item" task: while (ItemMgr.check(ID) != 1) { SceSleep(1); } ...
ITEM_WAIT = re.compile(
    r"while\s*\(\s*(?:used\s*=\s*)?ItemMgr\.check\((0x[0-9A-Fa-f]+)\)\s*[!]=\s*1\s*\)"
    r"|while\s*\(\s*(?:used\s*=\s*)?ItemMgr\.check\((0x[0-9A-Fa-f]+)\)\s*==\s*0\s*\)")
PATTERN = re.compile(r"static\s+void\s+(\w+)\s*\([^)]*\)\s*\{")


def functions(text):
    """Yield (name, body) for every static void function in a room source."""
    starts = [(m.end() - 1, m.group(1)) for m in PATTERN.finditer(text)]
    for index, (open_at, name) in enumerate(starts):
        depth, i = 0, open_at
        while i < len(text):
            if text[i] == "{":
                depth += 1
            elif text[i] == "}":
                depth -= 1
                if depth == 0:
                    break
            i += 1
        end = starts[index + 1][0] if index + 1 < len(starts) else len(text)
        yield name, text[open_at:min(i + 1, end)]


def door_areas(survey_room):
    return sorted(d["area"] for d in (survey_room.get("event", {}).get("doors") or []))


def main():
    survey = {}
    for key, info in json.loads(SURVEY.read_text()).items():
        if "error" not in info:
            survey[int(key.split("/r")[1], 16)] = info

    found = collections.defaultdict(list)     # room -> [(item, area, how)]
    for path in sorted(SRC.glob("st*/r*.cpp")):
        room = int(path.stem[1:], 16)
        text = path.read_text(errors="replace")
        areas = door_areas(survey.get(room, {"event": {"doors": []}}))
        for name, body in functions(text):
            match = ITEM_WAIT.search(body)
            if not match:
                continue
            item = int(match.group(1) or match.group(2), 16)
            reset = re.search(r"SceAtDataReset\((0x[0-9A-Fa-f]+|\d+)\)", body)
            if reset:
                area = int(reset.group(1), 0)
                if area in areas:
                    found[room].append((item, area, name))
                    continue
            # An enable of an area we know is a door counts the same way.
            en = re.search(r"SceAtSetEnable\((0x[0-9A-Fa-f]+|\d+),\s*1\)", body)
            if en:
                area = int(en.group(1), 0)
                if area in areas:
                    found[room].append((item, area, name))

    print("Locked doors recovered from the room scripts: %d" % sum(len(v) for v in found.values()))
    print()
    print("%-8s %-7s %-7s %s" % ("room", "area", "item", "script task"))
    pairs = set()
    for room in sorted(found):
        for item, area, name in sorted(set(found[room])):
            pairs.add((room, area))
            print("r%03x    %-7d 0x%02X    %s" % (room, area, item, name))

    print()
    print("== cross-check against the PC Build B dictionary ==")
    pc_pairs = {(room, area) for room, areas in PC_KEY_DOORS.items() for area in areas}
    both = pairs & pc_pairs
    only_pc = pc_pairs - pairs
    only_script = pairs - pc_pairs
    print("PC table: %d doors   scripts: %d doors   in both: %d"
          % (len(pc_pairs), len(pairs), len(both)))
    if only_pc:
        print("  PC only (script not recognised here): %s"
              % sorted("r%03x:%d" % p for p in only_pc))
    if only_script:
        print("  script only (may be a non-door reset): %s"
              % sorted("r%03x:%d" % p for p in only_script))

    print()
    print("== doors with key_id/key_flg set on the disc ==")
    disc_key = []
    for room, info in survey.items():
        for door in (info["event"].get("doors") or []):
            if (door.get("key_id") or 0) or (door.get("key_flg") or 0):
                disc_key.append((room, door["area"]))
    for room, area in sorted(disc_key):
        print("  r%03x area %d" % (room, area))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
