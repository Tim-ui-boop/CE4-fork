"""Dry-run the new DoorShuffle rules on the disc survey, without the phone.

Replicates enough of DoorShuffle.java to answer three questions on real data:
  1. does a full cross-stage (any stage) deal keep the 97-room reachable set intact?
  2. do the pinned chapter doors keep their destination?
  3. how many links actually end up crossing a stage, per seed?
"""
import collections
import json
import sys

SURVEY = ".harness/analysis/gc_survey.json"
STORY = ("st1", "st2", "st3")
START = "st1/r100"
CHAPTER_DOORS = {"r106/3", "r10b/6", "r200/9", "r21d/12", "r225/1", "r22a/1", "r22b/0", "r31c/0"}
PIN_ROOMS = {"r22c", "r207", "r211", "r223", "r303", "r31d"}
OPENING_DIST = 2
LATE_DIST = 21


def name_of(stage, room):
    return "st%d/r%d%02x" % (stage, stage, room)


def room_name(key):
    # 'st2/r201' -> 'st2001'-style flat name used as identity here
    st, rm = key.split("/")
    return st + rm[1:].lstrip("0") or st + "0"


class Door:
    __slots__ = ("room", "area", "dest", "pair")

    def __init__(self, room, area, dest):
        self.room, self.area, self.dest, self.pair = room, area, dest, None

    def pin_tag(self):
        return self.room.split("/")[1] + "/%d" % self.area


def load():
    data = json.load(open(SURVEY))
    rooms, gates = {}, {}
    for key, rec in data.items():
        if key.split("/")[0] not in STORY:
            continue
        rooms[key] = []
        gates[key] = set((rec.get("event") or {}).get("uses") and [u["item"] for u in rec["event"]["uses"]] or [])
        for d in (rec.get("event") or {}).get("doors") or []:
            if not d.get("stage"):
                continue
            dest = name_of(d["stage"], d["room"])
            if dest == key:          # a door into its own room is dropped, as the Java scan does
                continue
            rooms[key].append(Door(key, d["area"], dest))
    return rooms, gates


def link(rooms):
    by_edge = collections.defaultdict(list)
    for key, ds in rooms.items():
        for d in ds:
            by_edge[(key, d.dest)].append(d)
    for key, ds in rooms.items():
        for d in ds:
            for c in by_edge.get((d.dest, key), []):
                if c.pair is None and c.room != d.room:
                    d.pair, c.pair = c, d
                    break


def one_way(rooms):
    return {(k, d.dest) for k, ds in rooms.items() for d in ds if d.pair is None and d.dest in rooms}


def graph(rooms):
    adj = collections.defaultdict(set)
    for k, ds in rooms.items():
        for d in ds:
            if d.dest in rooms and d.dest != k:
                adj[k].add(d.dest)
    for a, b in one_way(rooms):
        adj[a].add(b)
        adj[b].add(a)
    return adj


def reach(adj):
    seen, stack = set(), [START]
    while stack:
        r = stack.pop()
        if r in seen or r not in TEST_ROOMS:
            continue
        seen.add(r)
        stack.extend(adj.get(r, ()))
    return seen


def distances(adj):
    dist, queue = {START: 0}, collections.deque([START])
    while queue:
        r = queue.popleft()
        for n in adj.get(r, ()):
            if n not in dist:
                dist[n] = dist[r] + 1
                queue.append(n)
    return dist


def short(room):
    return room.split("/")[1]


def pairs_of(rooms):
    out, pinned = [], 0
    for k, ds in rooms.items():
        for d in ds:
            if d.pair is None or d.pair.room == d.room:
                continue
            if d.room < d.pair.room:      # one entry per link, as the Java side does by name order
                continue
            if d.pin_tag() in CHAPTER_DOORS or d.pair.pin_tag() in CHAPTER_DOORS:
                pinned += 1
                continue
            if short(d.room) in PIN_ROOMS or short(d.pair.room) in PIN_ROOMS:
                pinned += 1
                continue
            out.append((d, d.pair))
    return out, pinned


def deal(rooms, seed, rounds_factor=40):
    """Runs the swap loop with the new rule set and reports what happened."""
    rng = __import__("random").Random(seed)
    adj = graph(rooms)
    universe = reach(adj)
    dist = distances(adj)
    pairs, pinned = pairs_of(rooms)
    chapter_snapshot = {d.pin_tag(): d.dest for ds in rooms.values() for d in ds if d.pin_tag() in CHAPTER_DOORS}
    swaps = rejected = cross = 0
    for _ in range(len(pairs) * rounds_factor):
        one = pairs[rng.randrange(len(pairs))]
        two = pairs[rng.randrange(len(pairs))]
        if one == two:
            continue
        a, b = one
        c, d = two
        if a.room == c.room or b.room == d.room or a.room == d.room or c.room == b.room:
            continue
        if (dist.get(a.room, 99) <= OPENING_DIST and dist.get(d.room, 99) >= LATE_DIST) or \
                (dist.get(c.room, 99) <= OPENING_DIST and dist.get(b.room, 99) >= LATE_DIST):
            rejected += 1
            continue
        da, db, dc, dd = a.dest, b.dest, c.dest, d.dest
        a.dest, c.dest, b.dest, d.dest = dc, da, dd, db
        ok = a.dest == d.room and c.dest == b.room
        after = reach(graph(rooms))
        if not ok or not universe <= after:
            a.dest, c.dest, b.dest, d.dest = da, dc, db, dd
            rejected += 1
            continue
        swaps += 1
        if a.dest != b.room and a.room.split("/")[0] != a.dest.split("/")[0]:
            cross += 1
    moved = [t for t, dst in chapter_snapshot.items() if next(d for ds in rooms.values() for d in ds if d.pin_tag() == t).dest != dst]
    final = reach(graph(rooms))
    xstage = sum(1 for k, ds in rooms.items() for d in ds if k.split("/")[0] != d.dest.split("/")[0])
    return dict(seed=seed, links=len(pairs), pinned=pinned, swaps=swaps, rejected=rejected,
                universe=len(universe), after=len(final), lost=len(universe) - len(final),
                chapter_moved=moved, cross_links=xstage)


TEST_ROOMS = set()


def main():
    rooms, _gates = load()
    TEST_ROOMS.update(rooms)
    link(rooms)
    base_rooms = {k: [Door(d.room, d.area, d.dest) for d in ds] for k, ds in rooms.items()}
    link(base_rooms)                        # fresh pairs, shared state dropped
    pairs, pinned = pairs_of(base_rooms)
    print("rooms:", len(base_rooms), "| links:", len(pairs), "| pinned chapter links:", pinned)
    print("reachable from start:", len(reach(graph(base_rooms))))
    ok = True
    for seed in (1, 7, 42, 1234, 99999, 31337):
        fresh = {k: [Door(d.room, d.area, d.dest) for d in ds] for k, ds in base_rooms.items()}
        link(fresh)
        res = deal(fresh, seed)
        flag = ""
        if res["after"] < res["universe"] or res["chapter_moved"]:
            flag, ok = "  <-- BROKEN", False
        print("seed %-6d links %3d swaps %4d rejected %4d reach %2d/%2d chapter moved %s%s" % (
            res["seed"], res["links"], res["swaps"], res["rejected"], res["after"], res["universe"],
            len(res["chapter_moved"]), flag))
        print("          final links that change stage: %d of %d" % (res["cross_links"], sum(len(v) for v in fresh.values())))
    print("VERDICT:", "all seeds keep the room set and the chapter doors" if ok else "RULE SET IS UNSAFE")


if __name__ == "__main__":
    sys.exit(main())
