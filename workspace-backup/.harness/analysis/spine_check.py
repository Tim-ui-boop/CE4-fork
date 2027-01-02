#!/usr/bin/env python3
"""Offline replay of the spine generator over gc_survey.json.

  python3 .harness/analysis/spine_check.py [seeds]

Rules the app will use:
  1. classify the rooms from the disc (regular / single / one-way / gated / locked / reserved / scripted);
  2. pick an ordered main path ("spine") starting at r100 across stages;
  3. hang branches on it, and attach as many of the remaining usable rooms as the map allows;
  4. write every used door pair: A's door -> B, B's return door -> A.

Every tentative link is checked against the whole map: a link is only kept when all 97
vanilla-reachable rooms are still reachable afterwards. That is the guard the pair swaps
already use, applied one link at a time.

The survey has no coordinates, so this checks the map rules and the gate order only; the app
writes the position payloads.
"""
import collections
import copy
import json
import random
import sys

SURVEY = ".harness/analysis/gc_survey.json"
START = "r100"
TARGET = 24

PIN_ROOMS = {"r22c", "r207", "r211", "r223", "r303", "r31d"}
CHAPTER_DOORS = {
    "r106": {3}, "r10b": {6}, "r200": {9}, "r21d": {12},
    "r225": {1}, "r22a": {1}, "r22b": {0}, "r31c": {0},
}
RESERVED = PIN_ROOMS | set(CHAPTER_DOORS) | {"r120", "r11b", "r10f", "r208"}   # r11b: the boat reads the room it came from
KEEP_MIN = 14            # below this many spine rooms a seed is not a spine any more


def room_name(stage, room):
    return "r%d%02x" % (stage, room)


def load(path):
    raw = json.load(open(path))
    rooms = {}
    for key, v in raw.items():
        stage = int(key[2])
        name = key.split("/")[1]
        doors = []
        for d in v["event"]["doors"]:
            target = room_name(d["stage"], d["room"])
            if target == name:
                continue
            doors.append({
                "dest": target, "orig": target, "area": d["area"], "rec": d["rec"],
                "key": d["key_id"], "flg": d["key_flg"], "part": d["part"],
                "pair": None, "oneway": False,
            })
        rooms[name] = {
            "stage": stage,
            "doors": doors,
            "uses": [u["item"] for u in v["event"]["uses"]],
            "items": v["items"],
        }
    link(rooms)
    for room in rooms.values():
        for door in room["doors"]:
            door["oneway"] = door["pair"] is None
    return rooms


def link(rooms):
    by_edge = collections.defaultdict(list)
    for name, room in rooms.items():
        for door in room["doors"]:
            by_edge[(name, door["dest"])].append(door)
    for name, room in rooms.items():
        for door in room["doors"]:
            for cand in by_edge.get((door["dest"], name), ()):
                if cand["pair"] is None and cand is not door and cand["dest"] == name:
                    door["pair"] = cand
                    cand["pair"] = door
                    break


def adjacency(rooms):
    """Directed door graph; a vanilla one-way door is two-way (the engine jumps the player back)."""
    adj = collections.defaultdict(set)
    for name, room in rooms.items():
        adj.setdefault(name, set())
        for door in room["doors"]:
            target = door["dest"]
            if target in rooms and target != name:
                adj[name].add(target)
                if door["oneway"]:
                    adj[target].add(name)
    return adj


def reach(adj, rooms):
    seen, stack = set(), [START]
    while stack:
        room = stack.pop()
        if room in seen or room not in rooms:
            continue
        seen.add(room)
        stack.extend(adj.get(room, ()))
    return seen


def free_item_slots(room):
    return [i for i in room["items"]
            if (i["id"] == 0 or i["id"] >= 0x1000) and (i.get("ctrl", 0) & 0x10) == 0]


def usable_doors(name, room):
    """Doors this generator may re-point: paired, known target, not a chapter door, no lock."""
    out = []
    for door in room["doors"]:
        if door["pair"] is None or door["dest"] not in ROOMS:
            continue
        if door["area"] in CHAPTER_DOORS.get(name, set()):
            continue
        if door["key"] != 0:
            continue
        out.append(door)
    return out


def classify(rooms, universe):
    cls = {}
    for name, room in rooms.items():
        if name not in universe or not room["doors"]:
            cls[name] = "scripted"
        elif name in RESERVED:
            cls[name] = "reserved"
        elif any(d["pair"] is None for d in room["doors"]):
            cls[name] = "oneway"
        elif room["uses"]:
            cls[name] = "gated"
        elif any(d["key"] for d in room["doors"]):
            cls[name] = "locked"
        elif len(room["doors"]) == 1:
            cls[name] = "single"
        else:
            cls[name] = "regular"
    return cls


class Map:
    """The map being wired: free doors per room plus a tentative link that must keep reach intact."""

    def __init__(self, rooms, universe):
        self.rooms = rooms
        self.universe = universe
        self.doors = {name: usable_doors(name, rooms[name]) for name in rooms}

    def left(self, name):
        return len(self.doors.get(name, ()))

    def take(self, name, exclude):
        for door in self.doors.get(name, ()):
            if door["dest"] != exclude:
                self.doors[name].remove(door)
                return door
        return None

    def put_back(self, name, door):
        self.doors[name].append(door)

    def try_link(self, a, b):
        """Try every door combination at both ends; keep the first link that leaves the map reachable. A
        link that passes on its own can still be undone by a later one, so the finished map is proved again."""
        for da in list(self.doors.get(a, ())):
            if da["dest"] == b:
                continue
            for db in list(self.doors.get(b, ())):
                if db["dest"] == a:
                    continue
                old_a, old_b = da["dest"], db["dest"]
                da["dest"], db["dest"] = b, a
                ok = self.universe <= reach(adjacency(self.rooms), self.rooms)
                da["dest"], db["dest"] = old_a, old_b
                if not ok:
                    continue
                self.doors[a].remove(da)
                self.doors[b].remove(db)
                da["dest"], db["dest"] = b, a
                return da, db
        return None

    def undo(self, a, da, b, db):
        da["dest"], db["dest"] = da["orig"] if False else da["dest"], db["dest"]


def key_host_ok(name, spine, rooms):
    for _ in rooms[name]["uses"]:
        if not any(free_item_slots(rooms[prev]) for prev in spine):
            return False
    return True


def build(rooms, universe, cls, rng):
    m = Map(rooms, universe)
    spine = [START]
    used = {START}
    links = []
    if m.left(START) == 0:
        return None, None
    # r100 has exactly one door and the next room hangs on it: the spine starts on the vanilla
    # link (nothing is written), then continues from r101 whose four doors leave room to move.
    first = rooms[START]["doors"][0]["dest"]
    if first in rooms and len(m.doors[first]) >= 3:
        spine.append(first)
        used.add(first)
        # the opening link is vanilla and must survive: those two doors are reserved for it
        for lst in (m.doors[START], m.doors[first]):
            for d in list(lst):
                if d["dest"] in (START, first):
                    lst.remove(d)

    while len(spine) < TARGET:
        cands = []
        for name in sorted(universe):
            if name in used or cls[name] in ("reserved", "scripted"):
                continue
            if m.left(name) < 2:
                continue
            if cls[name] == "gated" and not key_host_ok(name, spine, rooms):
                continue
            score = rng.random()
            if rooms[name]["stage"] != rooms[spine[-1]]["stage"]:
                score += 0.30
            if m.left(name) >= 3:
                score += 0.25
            if cls[name] == "gated":
                score -= 0.15
            cands.append((score, name))
        link = None
        for _, name in sorted(cands, reverse=True):
            link = m.try_link(spine[-1], name)
            if link is not None:
                links.append((spine[-1], link[0], name, link[1]))
                spine.append(name)
                used.add(name)
                break
        if link is None:
            break

    # branches: every still-free room is offered a parent, so the map keeps as much as it can
    rest = [r for r in sorted(universe) if r not in used and cls[r] not in ("reserved", "scripted")]
    rng.shuffle(rest)
    for room in rest:
        if m.left(room) < 1:
            continue
        parents = [p for p in used if m.left(p) >= 1]
        rng.shuffle(parents)
        for p in parents[:6]:
            link = m.try_link(p, room)
            if link is not None:
                links.append((p, link[0], room, link[1]))
                used.add(room)
                break

    return spine, links


def gates_ok(gates, spine, rooms):
    for name, _ in gates:
        if not any(free_item_slots(rooms[p]) for p in spine[:spine.index(name)]):
            return False
    return True


def run(template, universe, seed):
    rng = random.Random(seed)
    best = None
    for _ in range(12):
        rooms = copy.deepcopy(template)
        cls = classify(rooms, universe)
        spine, links = build(rooms, universe, cls, rng)
        if spine is None or len(spine) < KEEP_MIN:
            continue
        after = reach(adjacency(rooms), rooms)
        if not universe <= after:
            continue
        gates = [(name, g) for name in spine for g in rooms[name]["uses"]]
        if not gates_ok(gates, spine, rooms):
            continue
        chapter_moved = sum(1 for name, room in rooms.items() for d in room["doors"]
                            if d["area"] in CHAPTER_DOORS.get(name, set()) and d["dest"] != d["orig"])
        pin_moved = sum(1 for name in PIN_ROOMS for d in rooms[name]["doors"]
                        if d["dest"] != d["orig"])
        result = {"seed": seed, "ok": True, "spine": spine, "links": len(links),
                  "gates": gates, "reach": len(after), "lost": [],
                  "chapter_moved": chapter_moved, "pin_moved": pin_moved}
        if best is None or len(spine) > len(best["spine"]):
            best = result
    return best or {"seed": seed, "ok": False, "spine": [], "links": 0, "gates": [],
                    "reach": 0, "lost": [], "chapter_moved": 0, "pin_moved": 0}


def main():
    global ROOMS
    n = int(sys.argv[1]) if len(sys.argv) > 1 else 20
    ROOMS = load(SURVEY)
    universe = reach(adjacency(ROOMS), ROOMS)
    counts = collections.Counter(classify(ROOMS, universe).values())
    print("rooms %d, vanilla reach %d, classes %s"
          % (len(ROOMS), len(universe), dict(sorted(counts.items()))))
    bad = 0
    for seed in range(1, n + 1):
        r = run(ROOMS, universe, seed)
        good = r["ok"] and r["chapter_moved"] == 0 and r["pin_moved"] == 0
        if not good:
            bad += 1
        print("seed %3d: spine %2d, links %3d, gates %2d, reach %3d/%3d, chapter %d, pins %d%s"
              % (seed, len(r["spine"]), r["links"], len(r["gates"]), r["reach"], len(universe),
                 r["chapter_moved"], r["pin_moved"],
                 "" if not r["lost"] else ", LOST " + ",".join(r["lost"])))
        if seed == 1:
            print("   spine:", " -> ".join("%s(st%d)" % (s, ROOMS[s]["stage"]) for s in r["spine"]))
    print("result: %d/%d seeds pass the structural rules" % (n - bad, n))
    return 0 if bad == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
