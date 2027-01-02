#!/usr/bin/env python3
"""Generate the route key-source tables (keyPickups / keyContainers) for ItemShuffle.

With Doors & Rooms on, a key item may be placed in ANY obtainable item source inside its
allowed rooms (owner requirement 2026-12-27): loose floor pickups, script-triggered
pickups, shoot-down/sparkling items, dropped items and breakable containers. This script
derives those tables from the USA disc survey (gc_survey.json, built by gc_rooms.py) and
the decomp room scripts (SceAtItemModelPtr literal areas).

Rules (see docs/superpowers/handoffs/2026-12-27-item-sources-and-stage5-handoff.md):
- main campaign rooms only (0x100..0x33F);
- keyPickups:   ITA records with waiting_type/held == 0 (loose pickups);
- keyContainers: ITA records with waiting_type/held == 2 (breakable containers);
- exclude records whose item id is 0 (empty record);
- exclude areas a room script dereferences via SceAtItemModelPtr(0x..) (literal calls);
- exclude reserved areas owned by key originals, alternate replacements and the fixed
  paired rewards;
- exclude progression item ids and the script-checked treasure ids 0x89/0x8A/0xA2.

Usage:
  python3 .harness/analysis/gen_key_sources.py            # print both Java tables
  python3 .harness/analysis/gen_key_sources.py --write    # rewrite ItemShuffle.java
"""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
REPO = ROOT / "CE4-fork"
SURVEY = ROOT / ".harness/analysis/gc_survey.json"
ITEM = REPO / "port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java"

# Key originals, alternate replacements and fixed paired placements (never key sources).
RESERVED = {
    0x100: {0x81},
    0x104: {0x8F, 0x90},
    0x105: {0x8E},
    0x10C: {0x80},
    0x10F: {0x81, 0x84, 0x89},
    0x11D: {0x80},
    0x11E: {0x8F},
    0x11F: {0x80},
    0x201: {0x80},
    0x203: {0x8A},
    0x206: {0x82},
    0x209: {0x82, 0x8B},
    0x20B: {0x80, 0x81},
    0x20D: {0x80, 0x82, 0x8B},
    0x20E: {0x80, 0x85, 0x89},
    0x212: {0x81},
    0x216: {0x80},
    0x219: {0x84},
    0x21A: {0x80},
    0x21B: {0x80},
    0x222: {0x80},
    0x223: {0x80},
    0x305: {0x84, 0x85},
    0x307: {0x80},
    0x309: {0x80, 0x83},
    0x31C: {0x80, 0x81},
    0x327: {0x8E},
}

# Progression ids (12 keys, paired pieces, fixed rewards) plus script-checked treasures.
EXCLUDED_IDS = {
    0x3B, 0x3C, 0x8B, 0xA7, 0xA3, 0x6F, 0x6E, 0x7B, 0x82, 0x8D, 0x83, 0x74,
    0xA4, 0xA5, 0x69, 0x3A, 0x1D, 0x0F, 0x39, 0x1E, 0x1F,
    0xC3, 0x84, 0x85, 0x86, 0x87, 0x88, 0x8C, 0x3D, 0xC4, 0x80,
    0x89, 0x8A, 0xA2, 0x92,
}

SCRIPTED_LITERAL = re.compile(r"SceAtItemModelPtr\(\s*(0[xX][0-9a-fA-F]+|\d+)\s*\)")


def scripted_areas():
    """Literal SceAtItemModelPtr areas per room, read from the decomp room scripts."""
    out = {}
    for path in sorted((REPO / "src").glob("st*/r*.cpp")):
        room = int(path.stem[1:], 16)
        for m in SCRIPTED_LITERAL.finditer(path.read_text(errors="ignore")):
            out.setdefault(room, set()).add(int(m.group(1), 0))
    return out


def survey_rooms():
    """room id -> ITA item records from gc_survey.json (keys are stN/rXXX, stage = room>>8)."""
    data = json.loads(SURVEY.read_text())
    rooms = {}
    for key, info in data.items():
        if "error" in info:
            continue
        stage, rn = key.split("/")
        room = (int(stage[2:]) << 8) | int(rn[1:], 16)
        rooms[room] = info.get("items", [])
    return rooms


def build_tables():
    scripted = scripted_areas()
    rooms = survey_rooms()
    pickups = {}
    containers = {}
    for room, items in rooms.items():
        if not 0x100 <= room <= 0x33F:
            continue
        banned_area = RESERVED.get(room, set()) | scripted.get(room, set())
        for it in items:
            area = 0x80 | it["no"]
            if area in banned_area:
                continue
            if it["id"] == 0 or it["id"] in EXCLUDED_IDS:
                continue
            if it["held"] == 0:
                pickups.setdefault(room, set()).add(area)
            elif it["held"] == 2:
                containers.setdefault(room, set()).add(area)
    return ({r: sorted(v) for r, v in sorted(pickups.items())},
            {r: sorted(v) for r, v in sorted(containers.items())})


def java_table(name, table, comment):
    lines = [f"  // {comment}", f"  static int[] {name}(int room) {{", "    switch (room) {"]
    for room, areas in table.items():
        body = ", ".join(f"0x{a:02x}" for a in areas)
        lines.append(f"      case 0x{room:03X}: return new int[] {{{body}}};")
    lines.append("      default: return new int[0];")
    lines.append("    }")
    lines.append("  }")
    return "\n".join(lines)


def java_tables():
    pickups, containers = build_tables()
    return (java_table("keyPickups", pickups,
                       "Loose pickups (waiting_type 0) in a room: floor, script-triggered, shoot-down,\n"
                       "  // dropped. Generated from gc_survey.json by .harness/analysis/gen_key_sources.py;\n"
                       "  // reserved, script-referenced and progression records are excluded.")
            + "\n\n"
            + java_table("keyContainers", containers,
                         "Breakable containers (waiting_type 2) in a room, dynamic and fixed-item alike.\n"
                         "  // Same generator and exclusions as keyPickups."))


def update_java():
    text = ITEM.read_text()
    begin = "  // BEGIN KEY SOURCES (gen_key_sources.py)\n"
    end = "  // END KEY SOURCES\n"
    if begin not in text or end not in text:
        raise SystemExit("ItemShuffle.java is missing the KEY SOURCES markers")
    head, rest = text.split(begin, 1)
    _, tail = rest.split(end, 1)
    ITEM.write_text(head + begin + java_tables() + "\n" + end + tail)


if __name__ == "__main__":
    if "--write" in sys.argv:
        update_java()
        p, c = build_tables()
        print(f"updated {ITEM.name}: {len(p)} pickup rooms, {len(c)} container rooms")
    else:
        print(java_tables())
