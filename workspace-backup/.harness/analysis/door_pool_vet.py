#!/usr/bin/env python3
"""Vet the PC Build B door-randomizer room pool against the GameCube disc.

The PC tool (April 11 Build B) does not shuffle every room on disk. A room reaches the
shuffle pool only when it sits in a category directory *and* its ID exists in the matching
restriction dictionary, and a room file is only accepted while every door it contains is
inside the event allowlist for that room. This script reproduces that gate against our own
data instead of hand-picking rooms, so a widened CE4 door set can be re-derived at any time.

Inputs (workspace-relative):
  .harness/analysis/gc_survey.json                       GameCube room/event survey
  Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData   PC pool + templates
  CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java
  CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/DoorShuffle.java

Output: a vetting table and the candidate sets pushed to stdout. Read-only: it never edits
a source file.
"""
import collections
import json
import pathlib
import re

SURVEY = pathlib.Path(".harness/analysis/gc_survey.json")
PC_ROOT = pathlib.Path("Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData")
ITEM_JAVA = pathlib.Path(
    "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
DOOR_JAVA = pathlib.Path(
    "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/DoorShuffle.java")

# RegularRoomRestrictions / OneWayRoomRestrictions, transcribed from
# CE4-fork/port/docs/pc-build-b-door-restriction-data.md. These are PC *event numbers*
# ("ID = 0x1" in Room.Parse), not GameCube door area numbers.
ALLOWLIST = {
    0x10a: [0, 1], 0x11a: [0, 1], 0x20c: [0, 1, 2], 0x20f: [0, 2], 0x30b: [0, 1],
    0x30e: [0, 1], 0x31d: [4, 5, 8], 0x103: [0, 1], 0x107: [0, 1], 0x109: [0, 1, 3],
    0x111: [2, 20], 0x119: [0, 1, 6], 0x205: [0, 1], 0x207: [0, 1], 0x219: [0, 1],
    0x303: [0, 1], 0x304: [0, 1], 0x309: [0, 1], 0x317: [0, 1], 0x318: [0, 16],
    0x321: [0, 1], 0x325: [0, 1], 0x326: [7, 1], 0x330: [0, 1, 2],
}

# Rooms a full-game CE4 door shuffle must never permute, each for a recorded reason.
EXCLUDED = {
    0x212: "shutter switches need Ashley",
    0x216: "shutter switches need Ashley",
    0x317: "Krauser knife QTE arena",
    0x321: "sets SCF_R321_HERI_DOWN helicopter flag",
}

# Event types the nine rooms CE4 has shipped and playtested already contain.
TOLERATED_KINDS = {0, 1, 2, 4, 5, 8, 11, 14, 16}


def survey_rooms():
    data = json.loads(SURVEY.read_text())
    out = {}
    for key, info in data.items():
        if "error" in info:
            continue
        out[int(key.split("/r")[1], 16)] = info
    return out


def pc_pool():
    """Rooms that survive the PC category + restriction-dictionary load gate."""
    pool = {}
    for category in ("RegularRooms", "TwoDoorOneWayRooms"):
        for path in sorted((PC_ROOT / category).rglob("r*_015.txt")):
            m = re.match(r"r([0-9a-f]{3})_", path.name)
            if m:
                room = int(m.group(1), 16)
                if category == "RegularRooms" and room not in ALLOWLIST:
                    continue
                pool.setdefault(room, category)
    return pool


def pc_events(room):
    """(type, event-number) for every block in the room's PC template."""
    for path in PC_ROOT.rglob("r%03x_015.txt" % room):
        text = path.read_text(errors="replace")
        blocks = re.split(r"# Event (\d+)\r?\n", text)
        out = []
        for i in range(1, len(blocks), 2):
            body = blocks[i + 1]
            ty = re.search(r"^Type = (0x[0-9a-fA-F]+)", body, re.M)
            if ty:
                out.append((int(ty.group(1), 16), int(blocks[i])))
        return out
    return []


def door_sockets(room, gc, catalog):
    """Every door area must be paired both ways and present in DoorCatalog."""
    doors = gc["event"].get("doors") or []
    areas = sorted(d["area"] for d in doors)
    if areas != sorted(catalog.get(room, [])):
        return False, "catalog covers %s, disc has %s" % (
            sorted(catalog.get(room, [])), areas)
    return True, ""


def mutual_pairs(by_room):
    def linked(room):
        for d in by_room.get(room, []):
            target = d["stage"] * 256 + d["room"]
            if not [o for o in by_room.get(target, [])
                    if o["stage"] * 256 + o["room"] == room]:
                return False
        return bool(by_room.get(room))
    return linked


def key_destination_rooms():
    text = ITEM_JAVA.read_text()
    block = text[text.index("KEY_SPECS = {"):text.index("KEY_REPLACEMENT_SUPPLIES")]
    rooms = set()
    for m in re.finditer(r"\{(0x[0-9A-Fa-f]+), (0x[0-9A-Fa-f]+)\}", block):
        rooms.add(int(m.group(1), 16))
    for m in re.finditer(
            r'KeySpec\(0x[0-9A-Fa-f]+, "[^"]+", (0x[0-9A-Fa-f]+),', block):
        rooms.add(int(m.group(1), 16))
    return rooms


def catalog_sockets():
    text = DOOR_JAVA.parent.joinpath("DoorCatalog.java").read_text()
    sockets = collections.defaultdict(list)
    for row in re.findall(r"new Pair\((.*?)\),\n", text):
        p = [x.strip() for x in row.split(",")]
        sockets[int(p[0], 16)].append(int(p[1], 16))
        sockets[int(p[7], 16)].append(int(p[8], 16))
    return sockets


def current_permuted():
    text = DOOR_JAVA.read_text()
    out = set()
    for name in ("SAFE_DEG2_ROOMS", "SAFE_DEG3_ROOMS"):
        m = re.search(name + r" = \{(.*?)\};", text, re.S)
        if m:
            out |= {int(x, 16) for x in re.findall(r"0x[0-9A-Fa-f]+", m.group(1))}
    return out


def main():
    gc = survey_rooms()
    pool = pc_pool()
    catalog = catalog_sockets()
    key_rooms = key_destination_rooms()
    by_room = collections.defaultdict(list)
    for room, info in gc.items():
        for d in (info["event"].get("doors") or []):
            by_room[room].append(d)
    linked = mutual_pairs(by_room)

    print("PC pool after category + allowlist-dictionary gate: %d rooms" % len(pool))
    print("  not present on the GameCube disc: %s"
          % (sorted("r%03x" % r for r in pool if r not in gc) or "none"))
    print()

    candidates = []
    print("%-6s %-5s %-5s %-4s %-5s %-7s %s"
          % ("room", "doors", "mut", "key", "types", "catalog", "verdict"))
    for room in sorted(pool):
        info = gc.get(room)
        if info is None:
            continue
        doors = info["event"].get("doors") or []
        keydoor = any((d.get("key_id") or 0) != 0 or (d.get("key_flg") or 0) != 0
                      for d in doors)
        uses = info["event"].get("uses") or []
        kinds = {int(k) for k in (info["event"].get("kinds") or {})}
        cat_ok, cat_note = door_sockets(room, info, catalog)
        reasons = []
        if not doors:
            reasons.append("no door")
        if keydoor:
            reasons.append("key door")
        if uses:
            reasons.append("script uses")
        if doors and not linked(room):
            reasons.append("one-way")
        if kinds - TOLERATED_KINDS:
            reasons.append("event types %s" % sorted(kinds - TOLERATED_KINDS))
        if not cat_ok:
            reasons.append(cat_note)
        if room in EXCLUDED:
            reasons.append("excluded: " + EXCLUDED[room])
        if room in key_rooms:
            reasons.append("key destination room")
        verdict = "candidate" if not reasons else "; ".join(reasons)
        print("%-6s %-5d %-5s %-4s %-5s %-7s %s"
              % ("r%03x" % room, len(doors), linked(room), "yes" if keydoor else "no",
                 "ok" if not (kinds - TOLERATED_KINDS) else "new",
                 "ok" if cat_ok else "SHORT", verdict))
        if not reasons:
            candidates.append((room, len(doors)))

    cur = current_permuted()
    by_degree = collections.defaultdict(list)
    for room, degree in candidates:
        by_degree[degree].append(room)

    print()
    print("Current shipped permuted set: %d rooms" % len(cur))
    print("Vetted candidates: %d rooms" % len(candidates))
    for degree in sorted(by_degree):
        rooms = sorted(by_degree[degree])
        keep = [r for r in rooms if r not in cur]
        print("  degree %d: %d total, %d new -> %s"
              % (degree, len(rooms), len(keep),
                 " ".join("r%03x" % r for r in rooms)))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
