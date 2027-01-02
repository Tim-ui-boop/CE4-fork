"""Fact sheet from .harness/analysis/gc_survey.json (both GC discs, all stages).

Read-only summary: door graph shape, dead ends, chapter-end doors, locks, gates.
"""
import collections
import json
import sys

SURVEY = ".harness/analysis/gc_survey.json"

# Chapter endings found in src/st*/*.cpp: SceSetChapterEnd(chapter, door_area) — door_area >= 0 means
# the chapter switch hands over to that AEV door area in the same room.
CHAPTER_ENDS = [
    ("r105", 1, None), ("r106", 2, 3), ("r10b", 3, 6), ("r117", 4, None),
    ("r11c", 5, None), ("r200", 6, 9), ("r204", 7, None), ("r20b", 8, None),
    ("r206", 9, None), ("r206", 10, None), ("r21d", 11, 0xC), ("r225", 12, 1),
    ("r22a", 13, 1), ("r22b", 14, 0), ("r30c", 15, None), ("r316", 16, None),
    ("r31c", 17, 0), ("r330", 18, None),
]


def key(stage, room):
    return "st%d/r%d%02x" % (stage, stage, room)


def main():
    data = json.load(open(SURVEY))
    graph = {}
    rooms = collections.Counter()
    dead, single = collections.Counter(), collections.Counter()
    locks = []
    gates = []
    selfloop = []
    bad = []
    n_items = collections.Counter()
    n_held = collections.Counter()
    n_doors = collections.Counter()

    for rk, rec in data.items():
        st = int(rk.split("/")[0][2:])
        rooms[st] += 1
        ev = rec.get("event") or {}
        ds = ev.get("doors") or []
        n_doors[st] += len(ds)
        if not ds:
            dead[st] += 1
        elif len(ds) == 1:
            single[st] += 1
        for it in rec.get("items") or []:
            n_items[st] += 1
            if it.get("held"):
                n_held[st] += 1
        for u in ev.get("uses") or []:
            gates.append((rk, u.get("item"), u.get("area")))
        out = []
        for d in ds:
            dst = key(d["stage"], d["room"])
            if dst not in data:
                bad.append((rk, d))
                continue
            out.append(dst)
            if d.get("key_id") or d.get("key_flg"):
                locks.append((rk, dst, d.get("key_id"), d.get("key_flg"), d.get("part")))
        graph[rk] = (st if ds else None, sorted(set(out)))

    print("rooms: ", dict(rooms), "total", sum(rooms.values()))
    print("door areas:", dict(n_doors), "total", sum(n_doors.values()))
    print("rooms with no door:", dict(dead), "| exactly one door:", dict(single))
    print("items:", dict(n_items), "held(crate/enemy):", dict(n_held))
    print("doors pointing nowhere in the survey:", len(bad), bad[:4])
    print("locked doors:", len(locks))
    for row in locks:
        print("   %s -> %s key_id=%s key_flg=%s part=%s" % row)
    print("gates (room, required item, area):", len(gates))
    for row in gates:
        print("   %s item=%s area=%s" % row)

    # undirected components over door links only
    seen, comps = set(), []
    for rk in sorted(graph):
        if rk in seen:
            continue
        todo, comp = [rk], set()
        while todo:
            n = todo.pop()
            if n in comp:
                continue
            comp.add(n)
            for o in graph[n][1]:
                todo.append(o)
        seen |= comp
        comps.append(sorted(comp))
    comps.sort(key=len, reverse=True)
    print("door-only components:", [len(c) for c in comps])
    print("  largest starts:", [c[0] for c in comps[:3]])
    for c in comps[1:]:
        stages = sorted({x.split("/")[0] for x in c})
        print("  island (%d, %s): %s" % (len(c), ",".join(stages), " ".join(x.split("/")[1] for x in c)))

    print("chapter-end doors (room, chapter index, AEV area, destination):")
    for room, chap, area in CHAPTER_ENDS:
        rk = next((k for k in data if k.split("/")[1] == room), None)
        if not rk:
            print("   %s chapter %d area %s -> room not in survey" % (room, chap, area))
            continue
        if area is None:
            print("   %s chapter %d: no door area (-1 in place)" % (rk, chap))
            continue
        rec = data[rk]["event"]["doors"]
        hit = [d for d in rec if d.get("area") == area]
        for d in hit:
            print("   %s chapter %d area %s -> %s part=%s" % (rk, chap, area, key(d["stage"], d["room"]), d.get("part")))
        if not hit:
            print("   %s chapter %d area %s -> NOT a door record" % (rk, chap, area))


if __name__ == "__main__":
    sys.exit(main())
