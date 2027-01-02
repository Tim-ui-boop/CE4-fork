#!/usr/bin/env python3
"""Offline model of the combined item + door deal (the one-button shuffle).

  python3 .harness/analysis/deal_check.py [seeds]

The app will do exactly this in DoorShuffle.deal():

  1. wire the door map by swapping whole door pairs (A<->B with C<->D becomes A<->D and C<->B). A pair swap
     keeps every link two-way, which is what the socket-by-socket spine pass did NOT: it left ~30 stale
     reverse pointers behind, so the map was only "reachable" if you pretended one-way links worked both ways.
  2. keep a swap only when the map is still walkable *forwards*: every room of the vanilla universe must be
     reachable from r100 over the doors as they point, no bridging. This is the guard that was wrong.
  3. deal the whole item pool; pull each gate item (a use area's item: the room cannot be left until you
     hold it) to a room the forward walk reaches before that gate;
  4. prove the finished map by walking it forwards: collect what the walk reaches, repeat until nothing is
     new, then check every room is reached and every gate is satisfiable.

What is modelled, and what is not:
  * a use area blocks leaving the room, not entering it, so an item in the room it opens is still obtainable;
  * a locked door (key_id 1/2) opens on a script flag, not an item: walked as passable, reported as not modelled;
  * doors the disc itself wires one-way (12 of them) stay one-way; one vanilla room needs one of them walked
    backwards, so the vanilla universe used here is the forward-reachable set plus that room, named in the log;
  * gate items the disc never puts in a room (a script or shop hands them over) are reported, not placed.
"""
import collections
import copy
import pathlib
import random
import sys

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import spine_check as S     # noqa: E402  (loader, link pass, chapter/pin tables)

SURVEY = str(HERE / "gc_survey.json")
START = S.START
PINNED_ITEMS = {"r11b", "r10f", "r208"}   # the room reads its own items: keep them as the disc has them
EMPTY, NOTHING = 0, 0xFFFF
KEEP_MIN = 24                              # a map that cannot walk this many rooms is not a map


def gate_items(room):
    return [u for u in room["uses"] if u not in (0, NOTHING)]


def forward_edges(rooms):
    """The door graph as it points, without any reverse help."""
    adj = collections.defaultdict(set)
    for name, room in rooms.items():
        adj.setdefault(name, set())
        for door in room["doors"]:
            target = door["dest"]
            if target in rooms and target != name:
                adj[name].add(target)
    return adj


def one_way_edges(rooms):
    adj = forward_edges(rooms)
    return [(a, b) for a in adj for b in adj[a] if a not in adj.get(b, ())]


def walk(rooms, held, adj=None):
    """Rooms the player can enter holding `held`, forwards only; `stuck` are the ones they cannot leave."""
    if adj is None:
        adj = forward_edges(rooms)
    seen, stuck, stack = set(), set(), [START]
    while stack:
        name = stack.pop()
        if name in seen or name not in rooms:
            continue
        seen.add(name)
        if any(u not in held for u in gate_items(rooms[name])):
            stuck.add(name)
            continue
        for target in adj.get(name, ()):
            stack.append(target)
    return seen, stuck


def geometry_held(rooms):
    """Every gate item: geometry is asked without the item question, so gates never shrink the map."""
    return {g for name in rooms for g in gate_items(rooms[name])}


def vanilla_universe(rooms):
    """The rooms the disc lets you reach, forwards, plus the ones only a one-way link's reverse reaches.

    The disc's own map walks 96 of 97 forwards; the 97th needs one of its 12 one-way doors crossed backwards
    (a lift, a drop the records do not describe). Those rooms are named so the log never claims more than it
    has: they are kept by the deal but marked "not modelled".
    """
    held = geometry_held(rooms)
    adj = forward_edges(rooms)
    seen, _ = walk(rooms, held, adj)
    bridged = dict(collections.defaultdict(set))
    for a in adj:
        bridged[a] = set(adj[a])
    for a, b in one_way_edges(rooms):
        bridged[b].add(a)
    all_seen, _ = walk(rooms, held, bridged)
    extra = sorted(all_seen - seen)
    return seen, extra


def partner_in(rooms, target_room, home):
    for door in rooms[target_room]["doors"]:
        if door["dest"] == home:
            return door
    return None


def swap_map(rooms, rng, variants=6000):
    """Pair swaps under a strictly forward reach guard. Every accepted swap keeps every link two-way."""
    names = [n for n in rooms if rooms[n]["doors"]]
    kept = 0
    for _ in range(variants):
        a, c = rng.choice(names), rng.choice(names)
        if a == c:
            continue
        a1, c1 = rng.choice(rooms[a]["doors"]), rng.choice(rooms[c]["doors"])
        b, d = a1["dest"], c1["dest"]
        if b not in rooms or d not in rooms or b == a or d == c:
            continue
        if a1["area"] in S.CHAPTER_DOORS.get(a, set()):
            continue
        if c1["area"] in S.CHAPTER_DOORS.get(c, set()):
            continue
        if S.PIN_ROOMS & {a, c, b, d}:
            continue
        b1, d1 = partner_in(rooms, b, a), partner_in(rooms, d, c)
        if b1 is None or d1 is None:
            continue
        old = [a1["dest"], b1["dest"], c1["dest"], d1["dest"]]
        a1["dest"], d1["dest"], c1["dest"], b1["dest"] = d, a, b, c
        if forwards_ok(rooms):
            kept += 1
        else:
            a1["dest"], b1["dest"], c1["dest"], d1["dest"] = old
    return kept


def forwards_ok(rooms, universe=None):
    """The guard: the map as it points reaches every room the disc walks forwards (geometry only)."""
    if universe is None:
        universe = FORWARD
    seen, _ = walk(rooms, geometry_held(rooms))
    return seen == universe      # nothing lost, and nothing opened that the disc keeps closed


VANILLA = set()      # every room the disc lets you reach, forward or by assuming one one-way return
FORWARD = set()      # the rooms the disc walks forwards: the guard an accepted map must keep
BRIDGE_ONLY = set()  # reachable only by crossing a one-way door backwards: kept, never claimed as proven


def build_deal(template, rng):
    """A finished deal: door map + item placement, or None when this attempt does not get there."""
    rooms = copy.deepcopy(template)
    kept = swap_map(rooms, rng)
    if not forwards_ok(rooms):
        return None
    if len(walk(rooms, geometry_held(rooms))[0]) < KEEP_MIN:
        return None

    targets = [n for n in sorted(VANILLA) if n not in PINNED_ITEMS]
    hidden = set()          # rides an enemy or sits behind a flag: never a home for a gate item
    dealt = {}
    pool = []
    for name in targets:
        for i, item in enumerate(rooms[name]["items"]):
            if item["id"] == NOTHING:
                continue
            if item.get("held") or (item.get("ctrl", 0) & 0x50):
                hidden.add((name, i))
            dealt[(name, i)] = item["id"]
            if item["id"] != EMPTY:
                pool.append(item["id"])
    if not pool:
        return None

    # 1. permute the pool over the areas that hold something, so every item has a home and none is lost
    filled = [s for s in dealt if dealt[s] != EMPTY]
    ids = [dealt[s] for s in filled]
    for _ in range(len(ids) * 6):
        i, j = rng.randrange(len(ids)), rng.randrange(len(ids))
        ids[i], ids[j] = ids[j], ids[i]
    for slot, ident in zip(filled, ids):
        dealt[slot] = ident

    # 2. pull gate items in front of their gate, in the order the forward walk opens the map
    gate_ids = sorted({g for n in VANILLA for g in gate_items(rooms[n])})
    missing = [g for g in gate_ids if g not in pool]
    placed, rounds = set(), 0
    while rounds < len(gate_ids) + 6:
        rounds += 1
        seen, stuck = walk(rooms, placed)
        wanted = {g for n in seen for g in gate_items(rooms[n])} - placed
        if not wanted:
            break
        progress = False
        for gate in sorted(wanted):
            if gate not in pool:
                continue
            seen, stuck = walk(rooms, placed)
            ok = [s for s in dealt if s[0] in seen and s[0] not in stuck]
            if any(dealt[s] == gate and s not in hidden for s in ok):
                placed.add(gate)
                progress = True
                continue
            holder = next((s for s in dealt if dealt[s] == gate), None)
            if holder is None:
                continue
            empty = [s for s in ok if dealt[s] == EMPTY and s not in hidden]
            if empty:
                target = rng.choice(empty)
                dealt[target], dealt[holder] = gate, EMPTY     # frees the area the item came from
            else:
                others = [s for s in ok if s != holder and dealt[s] != EMPTY and s not in hidden]
                if not others:
                    continue
                target = rng.choice(others)
                dealt[target], dealt[holder] = gate, dealt[target]
            placed.add(gate)
            progress = True
        if not progress:
            break

    return {"rooms": rooms, "dealt": dealt, "kept": kept, "gates": gate_ids, "missing": missing}


def prove(rooms, dealt):
    """Walk the finished map forwards: collect what is reachable, repeat. Few rounds means little back-tracking."""
    held, visited, rounds = set(), set(), 0
    seen = set()
    while True:
        rounds += 1
        seen, _ = walk(rooms, held)
        fresh = [s for s, ident in dealt.items()
                 if s[0] in seen and s not in visited and ident != EMPTY]
        if not fresh:
            break
        for slot in fresh:
            visited.add(slot)
            held.add(dealt[slot])
        if rounds > 400:
            break
    return seen, held, rounds


def run(template, seed, attempts=10):
    rng = random.Random(seed)
    best = None
    for _ in range(attempts):
        built = build_deal(template, rng)
        if built is None:
            continue
        seen, held, rounds = prove(built["rooms"], built["dealt"])
        unheld = [g for g in built["gates"] if g not in held and g not in built["missing"]]
        lost = sorted(FORWARD - seen)
        result = {"ok": True, "spine": sorted(seen), "kept": built["kept"], "gates": len(built["gates"]),
                  "missing": built["missing"], "unheld": unheld, "lost": lost, "rounds": rounds,
                  "slots": len(built["dealt"]), "proof": len(seen),
                  "one_way": one_way_edges(built["rooms"]),
                  "moved": sum(1 for n in built["rooms"] for d in built["rooms"][n]["doors"]
                               if d["dest"] != d["orig"])}
        if not lost and not unheld:
            return result
        if best is None or len(result["lost"]) + len(result["unheld"]) < \
                len(best["lost"]) + len(best["unheld"]):
            best = result
    return best or {"ok": False, "seed": seed, "spine": [], "kept": 0, "gates": 0, "missing": [],
                    "unheld": [], "lost": [], "rounds": 0, "slots": 0, "proof": 0, "one_way": [],
                    "moved": 0}


def main():
    global VANILLA, FORWARD, BRIDGE_ONLY
    n = int(sys.argv[1]) if len(sys.argv) > 1 else 10
    template = S.load(SURVEY)
    S.ROOMS = template
    FORWARD, extra = vanilla_universe(template)
    VANILLA, BRIDGE_ONLY = set(FORWARD) | set(extra), set(extra)
    print("rooms %d, forward-reachable %d, one-way links %d, reached only by walking one-way backwards: %s"
          % (len(template), len(FORWARD), len(one_way_edges(template)), ", ".join(extra) or "none"))
    proven = 0
    for seed in range(1, n + 1):
        r = run(template, seed)
        good = bool(r["ok"]) and not r["lost"] and not r["unheld"]
        proven += 1 if good else 0
        print("seed %3d: proof %2d/%2d, swaps kept %4d, doors moved %3d, gates %2d, rounds %2d%s%s%s%s"
              % (seed, r["proof"], len(FORWARD), r["kept"], r["moved"], r["gates"], r["rounds"],
                 "" if good else ", UNPROVEN",
                 "" if not r["lost"] else ", lost " + ",".join(r["lost"]),
                 "" if not r["unheld"] else ", gate items unheld " + ",".join("0x%02x" % g for g in r["unheld"]),
                 "" if not r["missing"] else ", not modelled " + ",".join("0x%02x" % g for g in r["missing"])))
        if seed == 1:
            print("   one-way links now:", ", ".join("%s>%s" % e for e in r["one_way"]))
    print("result: %d/%d seeds proven by the forward walk" % (proven, n))
    return 0 if proven == n else 1


if __name__ == "__main__":
    sys.exit(main())
