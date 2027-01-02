#!/usr/bin/env python3
"""Generate PcDoorPool.java from the PC Build B door pool, restrictions and USA disc survey.

This is the room table the PC-style planner draws from: category flags, the GameCube door
areas that exist on the USA disc, the mapped restriction allowlists, and the direction lists
for one-way rooms. Run from the workspace root:

    python3 .harness/analysis/gen_pc_door_pool.py
"""
import collections
import json
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parents[2]
PC = ROOT / "Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData"
SURVEY = ROOT / ".harness/analysis/gc_survey.json"
CATALOG = ROOT / "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/DoorCatalog.java"
OUT = ROOT / "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/PcDoorPool.java"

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
    0x21D: dict(dst=[11], src=[24]), 0x105: dict(dst=[0], src=[1]),
    0x202: dict(dst=[0], src=[1]), 0x204: dict(dst=[3], src=[0, 4, 24]),
    0x213: dict(dst=[0], src=[1]), 0x214: dict(dst=[3], src=[1]),
    0x217: dict(dst=[0], src=[1]), 0x218: dict(dst=[0], src=[1]),
    0x220: dict(dst=[1, 4], src=[1, 4]), 0x224: dict(dst=[0], src=[1]),
    0x301: dict(dst=[0], src=[1]), 0x305: dict(dst=[5], src=[0, 1]),
    0x311: dict(dst=[8], src=[0]), 0x31B: dict(dst=[0], src=[1]),
    0x320: dict(dst=[0], src=[1]), 0x331: dict(dst=[0], src=[1]),
    0x113: dict(dst=[0], src=[2]), 0x208: dict(dst=[0], src=[1]),
    0x30D: dict(dst=[0], src=[1, 26]), 0x316: dict(dst=[0], src=[1]),
    0x31C: dict(dst=[1], src=[0]), 0x327: dict(dst=[0], src=[1]),
    0x324: dict(dst=[0], src=[1]),
}


def parse_pc_room(path):
    txt = path.read_text(errors="replace").replace("\r", "")
    out = {}
    for block in txt.split("# Event ")[1:]:
        try:
            ev = int(block.splitlines()[0].strip())
        except ValueError:
            continue
        typ = re.search(r"\n# ([^\n]+)\n", block)
        if not typ or "Room Change" not in typ.group(1):
            continue
        dst = re.search(r"DestinationRoom = (0x[0-9a-fA-F]+)", block)
        stg = re.search(r"DestinationStage = (0x[0-9a-fA-F]+)", block)
        idx = re.search(r"\nIndex = (0x[0-9a-fA-F]+)", block)
        if not idx:
            continue
        # The PC template Index field is the GameCube door area number directly.
        out[ev] = int(idx.group(1), 16)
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

    catalog = collections.defaultdict(set)
    for body in re.findall(r"new Pair\(([^)]*)\)", CATALOG.read_text(), re.S):
        f = [x.strip() for x in body.split(",")]
        if len(f) < 14:
            continue
        catalog[int(f[0], 16)].add(int(f[1], 16))
        catalog[int(f[7], 16)].add(int(f[8], 16))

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

    rows = []
    for room in sorted(path_of):
        pc = parse_pc_room(path_of[room])
        gdoors = gc.get(room, [])
        areas = sorted(d["area"] for d in gdoors)
        by_dest = collections.defaultdict(list)
        for d in gdoors:
            by_dest[(d["stage"], d["room"])].append(d["area"])

        def ev_to_area(ev):
            area = pc.get(ev)
            return area if area in areas else None

        # only doors present in the Java catalog (writable arrival transform)
        areas = [a for a in areas if a in catalog.get(room, set())]
        catset = cats[room]
        if any(c.startswith("RegularRooms") for c in catset):
            kind = "REGULAR"
        elif any(c.startswith("SingleDoorRooms") for c in catset):
            kind = "SINGLE"
        elif any(c.startswith("TwoDoorOneWayRooms") for c in catset):
            kind = "TWOWAY"
        else:
            kind = "SECONDARY"
        need_key = any("NeedKey" in c for c in catset)
        need_ashley = any("NeedAshley" in c for c in catset)
        allow = None
        if room in REGULAR_ALLOW:
            allow = sorted({ev_to_area(e) for e in REGULAR_ALLOW[room]} & set(areas))
        dst = src = None
        if room in ONE_WAY:
            dst = sorted(({ev_to_area(e) for e in ONE_WAY[room]["dst"]} - {None}) & set(areas))
            src = sorted(({ev_to_area(e) for e in ONE_WAY[room]["src"]} - {None}) & set(areas))
        key_src = sorted(({ev_to_area(e) for e in KEY_SOURCE.get(room, [])} - {None}) & set(areas))
        ign = sorted(({ev_to_area(e) for e in IGNORED_SOURCE.get(room, [])} - {None}) & set(areas))
        rows.append(dict(room=room, kind=kind, need_key=need_key, need_ashley=need_ashley,
                         areas=areas, allow=allow, dst=dst, src=src, key_src=key_src,
                         ignored=ign))

    lines = [
        "package com.ast.re4decomp;",
        "",
        "/**",
        " * PC Build B door pool adapted to the USA GameCube disc.",
        " *",
        " * Generated by .harness/analysis/gen_pc_door_pool.py from",
        " * Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData (categories, regular and",
        " * one-way allowlists, KeyItemRequiredSourceDoors), .harness/analysis/gc_survey.json",
        " * (disc door areas) and DoorCatalog (writable arrival transforms). PC event numbers are",
        " * mapped to GameCube areas by destination stage/room before the allowlists are applied.",
        " *",
        " * kind: R = regular room, S = single door destination, T = two-door one-way room,",
        " *       E = secondary-only one-way room.",
        " * allow: usable door areas for R. src/dst: usable outgoing/incoming areas for T/E.",
        " * keySrc: door areas that wait for a key item (KeyItemRequiredSourceDoors).",
        " */",
        "final class PcDoorPool {",
        "  static final int R = 0, S = 1, T = 2, E = 3;",
        "",
        "  static final class Row {",
        "    final int room, kind;",
        "    final boolean needKey, needAshley;",
        "    final int[] areas, allow, src, dst, keySrc, ignored;",
        "    Row(int room, int kind, boolean needKey, boolean needAshley,",
        "        int[] areas, int[] allow, int[] src, int[] dst, int[] keySrc, int[] ignored) {",
        "      this.room = room; this.kind = kind; this.needKey = needKey; this.needAshley = needAshley;",
        "      this.areas = areas; this.allow = allow; this.src = src; this.dst = dst;",
        "      this.keySrc = keySrc; this.ignored = ignored;",
        "    }",
        "  }",
        "",
        "  private static int[] a(int... v) { return v.clone(); }",
        "",
        "  static final Row[] ROWS = {",
    ]
    for row in rows:
        def arr(values):
            if values is None:
                return "null"
            return "a(" + ", ".join("0x%02x" % v for v in values) + ")"
        lines.append("    new Row(0x%03x, %s, %s, %s, %s, %s, %s, %s, %s, %s),"
                     % (row["room"], row["kind"], str(row["need_key"]).lower(),
                        str(row["need_ashley"]).lower(), arr(row["areas"]),
                        arr(row["allow"]), arr(row["src"]), arr(row["dst"]),
                        arr(row["key_src"]), arr(row["ignored"])))
    lines += ["  };", "}", ""]
    OUT.write_text("\n".join(lines))
    print("wrote %s: %d rooms" % (OUT, len(rows)))
    for row in rows:
        k = {"REGULAR": "R", "SINGLE": "S", "TWOWAY": "T", "SECONDARY": "E"}[row["kind"]]
        print("r%03x %s key=%s ash=%s areas=%s allow=%s src=%s dst=%s keySrc=%s ign=%s"
              % (row["room"], k, row["need_key"], row["need_ashley"],
                 row["areas"], row["allow"], row["src"], row["dst"], row["key_src"],
                 row["ignored"]))


if __name__ == "__main__":
    main()
