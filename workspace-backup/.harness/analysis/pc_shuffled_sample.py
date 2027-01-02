#!/usr/bin/env python3
"""Evidence from the PC Build B package's own ShuffledRooms sample.

The April 11 Build B package ships `Tools/DoorRandomizerData/ShuffledRooms/` with one
`rXXX_015/rXXX_015.txt` per pool room (80 rooms) plus `.AEV` copies. It is the only
real PC output we have, so this script compares it with the pool templates, the
`Return/` files and the PC event allowlists (parsed from
`CE4-fork/port/docs/pc-build-b-door-restriction-data.md`, PC event numbers).

Read-only. Run from the workspace root: python3 .harness/analysis/pc_shuffled_sample.py
"""
import collections
import pathlib
import re

PC = pathlib.Path("Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData")
DOC = pathlib.Path("CE4-fork/port/docs/pc-build-b-door-restriction-data.md")


def parse_tables():
    txt = DOC.read_text()

    def section(name):
        m = re.search(r"(?ms)^## %s\n(.*?)(?=^## |\Z)" % re.escape(name), txt)
        return m.group(1) if m else ""

    t = dict(key_required={}, ignored={}, regular={}, oneway_dst={}, oneway_src={}, single={})
    for pat, key in ((r"(?m)^- `[0-9a-f]+` `r([0-9a-f]{3})`: \[([^\]]*)\]", "key_required"),):
        for m in re.finditer(pat, section("KeyItemRequiredSourceDoors")):
            t[key][int(m.group(1), 16)] = [int(x) for x in m.group(2).split(",") if x.strip()]
    for m in re.finditer(r"(?m)^- `[0-9a-f]+` `r([0-9a-f]{3})`: \[([^\]]*)\]", section("IgnoredSourceEvents")):
        t["ignored"][int(m.group(1), 16)] = [int(x) for x in m.group(2).split(",") if x.strip()]
    for m in re.finditer(r"(?m)^- `[0-9a-f]+` `r([0-9a-f]{3})`: \[([^\]]*)\]", section("RegularRoomRestrictions")):
        t["regular"][int(m.group(1), 16)] = [int(x) for x in m.group(2).split(",") if x.strip()]
    one = r"(?m)^- `[0-9a-f]+` `r([0-9a-f]{3})`: EligibleDestinationEvents=\[([^\]]*)\]; EligibleSourceEvents=\[([^\]]*)\]"
    for m in re.finditer(one, section("OneWayRoomRestrictions")):
        room = int(m.group(1), 16)
        t["oneway_dst"][room] = [int(x) for x in m.group(2).split(",") if x.strip()]
        t["oneway_src"][room] = [int(x) for x in m.group(3).split(",") if x.strip()]
    for m in re.finditer(one, section("SingleDoorRestrictions")):
        t["single"][int(m.group(1), 16)] = [int(x) for x in m.group(2).split(",") if x.strip()]
    return t


def blocks(path):
    txt = path.read_text(errors="replace")
    parts = re.split(r"(?m)^# Event (\d+)\s*$", txt)
    out = {}
    for i in range(1, len(parts), 2):
        ev = int(parts[i])
        body = parts[i + 1]

        def g(name, pat=r"(0x[0-9a-fA-F]+)"):
            m = re.search(r"(?m)^%s = %s" % (name, pat), body)
            return m.group(1) if m else None
        out[ev] = dict(type=g("Type"), dsts=g("DestinationStage"), dstr=g("DestinationRoom"),
                       x=g("DestinationPoint_X", r"(-?[0-9.]+)"),
                       y=g("DestinationPoint_Y", r"(-?[0-9.]+)"),
                       z=g("DestinationPoint_Z", r"(-?[0-9.]+)"))
    return out


def return_sections(path):
    txt = path.read_text(errors="replace")
    o = txt.find("# Original Door Trigger Destination Data")
    r = txt.find("# Return Door Trigger Destination Data")
    if o < 0 or r < 0:
        return None, None

    def parse(body):
        d = {}
        for k in ("DestinationPoint_X", "DestinationPoint_Y", "DestinationPoint_Z",
                  "DestinationStage", "DestinationRoom"):
            m = re.search(r"(?m)^%s = ([-0-9.xa-fA-F]+)" % k, body)
            d[k] = m.group(1) if m else None
        return d
    return parse(txt[o:r]), parse(txt[r:])


def main():
    tables = parse_tables()
    pool = {}
    for d, rec in (("RegularRooms", False), ("SingleDoorRooms", True),
                   ("SecondaryOnlyOneWayRooms", True), ("TwoDoorOneWayRooms", True)):
        for p in sorted((PC / d).glob("**/r*_01[56].txt" if rec else "r*_01[56].txt")):
            room = int(re.match(r"r([0-9a-f]{3})_", p.name).group(1), 16)
            pool.setdefault(room, p)
    print("PC pool files loaded by the category gate:", len(pool))

    returns = {}
    ret_index = {}
    for p in sorted((PC / "Return").glob("*_return.txt")):
        m = re.match(r"r([0-9a-f]{3})_(\d+)_return\.txt", p.name)
        if not m:
            continue
        key = (int(m.group(1), 16), int(m.group(2)))
        returns[key] = p
        orig, ret = return_sections(p)
        if ret and ret["DestinationRoom"]:
            k = (int(ret["DestinationStage"], 16), int(ret["DestinationRoom"], 16),
                 round(float(ret["DestinationPoint_X"])), round(float(ret["DestinationPoint_Y"])),
                 round(float(ret["DestinationPoint_Z"])))
            ret_index.setdefault(k, []).append(key)

    # 1. pool door events without a Return file (CreateTwoWayLink refuses them)
    print("\nPool door events without a Return file (never linkable by PC):")
    noret = []
    pooldoors = set()
    for room, p in sorted(pool.items()):
        for ev, b in blocks(p).items():
            if (b["type"] or "").lower() == "0x1":
                pooldoors.add((room, ev))
                if (room, ev) not in returns:
                    noret.append((room, ev))
    for room, ev in sorted(noret):
        print("  r%03x:%d" % (room, ev))
    print("  (%d of %d pool door events)" % (len(noret), len(pooldoors)))

    # 2. compare the shipped shuffled sample with the templates
    changed, unchanged, roomchanged = {}, [], collections.Counter()
    for sd in sorted(p for p in (PC / "ShuffledRooms").iterdir() if p.is_dir() and p.name.startswith("r")):
        f = sd / (sd.name + ".txt")
        room = int(re.match(r"r([0-9a-f]{3})_", sd.name).group(1), 16)
        tpl = pool.get(room) or (PC / "AllFiles" / (sd.name + ".txt"))
        a, b = blocks(tpl), blocks(f)
        for ev in sorted(set(a) | set(b)):
            ba, bb = a.get(ev, {}), b.get(ev, {})
            if (ba.get("type") or "").lower() != "0x1" and (bb.get("type") or "").lower() != "0x1":
                continue
            if (ba.get("dsts"), ba.get("dstr"), ba.get("x")) == (bb.get("dsts"), bb.get("dstr"), bb.get("x")):
                unchanged.append((room, ev))
            else:
                changed[(room, ev)] = (int(bb["dstr"], 16), int(bb["dsts"], 16),
                                       round(float(bb["x"])), round(float(bb["y"])), round(float(bb["z"])))
                roomchanged[room] += 1
    print("\nshuffled sample: %d changed door events, %d unchanged" % (len(changed), len(unchanged)))

    # 3. resolve each changed door to its destination event through Return coordinates
    resolved = {}
    for k, (dr, ds, x, y, z) in changed.items():
        hits = ret_index.get((ds, dr, x, y, z), [])
        if len(hits) == 1:
            resolved[k] = hits[0]
    print("changed events resolved to a destination Return file: %d/%d" % (len(resolved), len(changed)))
    pairs = sorted({tuple(sorted((a, b))) for a, b in resolved.items()})
    two_way = sum(1 for a, b in pairs if resolved.get(b) == a)
    print("pairs: %d, strict two-way: %d" % (len(pairs), two_way))

    # 4. allowlist legality of each pair (PC event numbers, source -> destination)
    def role(room, ev):
        if ev in tables["ignored"].get(room, []):
            return "ignored"
        if room in tables["regular"]:
            return "both" if ev in tables["regular"][room] else "none"
        if room in tables["oneway_dst"]:
            s = ev in tables["oneway_src"][room]
            d = ev in tables["oneway_dst"][room]
            return "both" if s and d else ("src" if s else ("dst" if d else "none"))
        if room in tables["single"]:
            return "both" if ev in tables["single"][room] else "none"
        return "free"
    illegal = []
    for a, b in pairs:
        ra, rb = role(*a), role(*b)
        ok = ((ra in ("src", "both", "free") and rb in ("dst", "both", "free"))
              or (rb in ("src", "both", "free") and ra in ("dst", "both", "free")))
        if not ok:
            illegal.append((a, b, ra, rb))
    print("\npairs that are NOT a source -> destination allowlist match: %d" % len(illegal))
    for a, b, ra, rb in illegal:
        print("  r%03x:%d (%s) <-> r%03x:%d (%s)" % (a[0], a[1], ra, b[0], b[1], rb))

    # 5. reserved key-source doors that were linked anyway
    print("\nKeyItemRequiredSourceDoors events in the sample:")
    for room, evs in sorted(tables["key_required"].items()):
        for ev in evs:
            state = "changed" if (room, ev) in changed else ("unchanged" if (room, ev) in unchanged else "absent")
            partner = resolved.get((room, ev))
            print("  r%03x:%-2d %-9s %s" % (room, ev, state,
                  ("paired with r%03x:%d" % partner) if partner else ""))

    # 6. pool rooms the sample did not touch
    untouched = [r for r in sorted(pool) if roomchanged.get(r, 0) == 0]
    print("\npool rooms with no rewired door in the sample (%d):" % len(untouched))
    print("  " + " ".join("r%03x" % r for r in untouched))

    # 7. room-level reachability of the sampled graph (with scripted jumps)
    jumps = {0x106: [0x104], 0x108: [0x117], 0x10B: [0x11B], 0x215: [0x229], 0x225: [0x226],
             0x226: [0x227], 0x22A: [0x300], 0x22B: [0x220], 0x221: [0x22B], 0x30B: [0x310],
             0x30A: [0x316], 0x316: [0x30A], 0x30F: [0x315], 0x312: [0x311, 0x30F],
             0x331: [0x332, 0x333], 0x120: [0x100]}
    graph = {}
    files = {}
    for room, p in pool.items():
        f = PC / "ShuffledRooms" / ("r%03x_%s" % (room, p.stem.split("_")[1])) / p.name
        files[room] = f if f.is_file() else p
    for p in sorted((PC / "AllFiles").glob("r*_01[56].txt")):
        m = re.match(r"r([0-9a-f]{3})_", p.name)
        if m:
            files.setdefault(int(m.group(1), 16), p)
    for room, f in sorted(files.items()):
        dests = set()
        for b in blocks(f).values():
            if (b["type"] or "").lower() == "0x1" and b["dstr"]:
                dests.add((int(b["dsts"], 16) << 8) | int(b["dstr"], 16))
        graph.setdefault(room, set()).update(dests)
    for a, bs in jumps.items():
        graph.setdefault(a, set()).update(bs)

    def reach(start, g):
        seen, stack = {start}, [start]
        while stack:
            u = stack.pop()
            for v in g.get(u, ()):
                if v not in seen:
                    seen.add(v)
                    stack.append(v)
        return seen
    from_start = reach(0x100, graph)
    stuck = [r for r in from_start if from_start - reach(r, graph)]
    print("\nshuffled sample reachable from r100: %d rooms" % len(from_start))
    print("rooms that cannot reach the whole set: " + " ".join("r%03x" % r for r in sorted(stuck)))


if __name__ == "__main__":
    main()
