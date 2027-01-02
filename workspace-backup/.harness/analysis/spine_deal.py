#!/usr/bin/env python3
"""PC-style door spine + item deal, modelled offline.

  python3 .harness/analysis/spine_deal.py [seeds]

This follows the PC randomizer (RE4RND_v2) as closely as the GameCube build allows. Its own data files
show the model:

  MainPathRooms.txt        the ordered main path (25 rooms)
  PathSegments/            path pieces, e.g. r101: r100 r11a r224 r11c r220 r10b r209 r205 r223 r113 r31d r204 r10c r101
  RegularRooms/            2-door rooms that can be placed anywhere along the path
  SingleDoorRooms/         one link only, the exit fixed (Reserved: r112 -> r332)
  TwoDoorOneWayRooms/      one-way rooms with subclasses Special / NeedKey / NeedAshley / Reserved
  SecondaryOnlyOneWayRooms/ branch-only (NeedAshley, BreakPath, ForSaddlerPathOnly)
  Return/                  the arrival payload for every (room, area, target) pair it writes

The algorithm those files describe, and what this script does:

  1. classify the rooms (reserved / single / need-key / need-ashley / one-way / regular / hub);
  2. pick an ordered main path from r100: each step wires one of the current room's free door sockets to the
     next room, and each step spends one of the next room's sockets on the way back. A room with two sockets
     is a corridor, a room with one socket is a dead end and may only end the path;
  3. hang every other usable room on a socket of a room already wired, nearest-to-the-path first;
  4. give every wired socket an arrival payload: a destination record that already arrives in the target
     room, taken from the disc's own doors (that is what the PC tool's Return/ files precompute). The
     payload (position, stage, room, part) travels as one unit, so a door always lands somewhere legal;
  5. a socket left over duplicates a link that already exists, so no new shortcut is created;
  6. keep the map only if walking it forwards reaches exactly the rooms the disc itself reaches forwards;
  7. deal the items along that walk (the same rule as the shipped deal).

Why not permute destinations like the PC tool: it can inject return triggers, we cannot. Our second end of a
link must be a real door in the target room, so both ends are written here, which the strict forward guard
then proves.
"""
import collections
import copy
import pathlib
import random
import sys

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import spine_check as S      # noqa: E402
import deal_check as D       # noqa: E402  (walk, guard, deal, proof)

SURVEY = str(HERE / "gc_survey.json")
START = "r100"
KEEP_VANILLA = frozenset({"r11b", "r10f", "r208"})   # DoorShuffle.KEEP_VANILLA_ROOMS, plus the player's pins
TARGET_SPINE = 22            # the PC list has 25; ours is chosen from what the map allows
MIN_SPINE = 12
ATTEMPTS = 40


def classify(rooms, universe, keep=frozenset()):
    """The PC tool's room classes, from what the disc actually wires.

    Reserved means "this room's own doors are not touched", not "this room is unreachable". The PC tool keeps
    a short list of that kind (its SingleDoorRooms/Reserved holds one room, whose exit is fixed); a reserved
    room still gets wired like any other, its destinations just keep the disc's payloads. The earlier version
    of this function dropped reserved rooms out of the wiring entirely, which stranded 17 of them.

    A room the player keeps vanilla (pins.txt / KEEP_VANILLA_ROOMS) is a *leaf*: it gets exactly one entrance
    and its own doors are never written. Marking it reserved instead left its vanilla doors pointing at rooms
    that no longer lead back, so it fell out of the walk and every seed failed the guard.
    """
    out = {}
    for name in sorted(universe):
        room = rooms[name]
        doors = [d for d in room["doors"] if d["dest"] in rooms and d["dest"] != name]
        if name in keep:
            kind = "keep"            # one-way entrance only; own doors untouched
        elif name in S.PIN_ROOMS or name in S.CHAPTER_DOORS:
            kind = "reserved"        # chapter spawns and pinned puzzle rooms keep the disc's payloads
        elif any(d["key"] for d in doors):
            kind = "needkey"
        elif any(D.gate_items(room)):
            kind = "needitem"
        elif len(doors) <= 1:
            kind = "single"
        elif len(doors) == 2:
            kind = "regular"
        else:
            kind = "hub"
        sockets = 1 if kind == "keep" else len(doors)
        out[name] = {"kind": kind, "sockets": sockets, "doors": doors}
    return out


def build_spine(rooms, universe, cls, rng):
    """Wire an ordered main path and hang the rest on it. Returns the socket plan or None."""
    sockets = {n: cls[n]["sockets"] for n in universe}
    plan = collections.defaultdict(list)          # room -> list of target rooms, one per socket used
    used = set()                                   # rooms wired

    def usable(n):
        return n in universe and n not in used and sockets[n] > 0

    def wire(a, b):
        plan[a].append(b)
        plan[b].append(a)
        sockets[a] -= 1
        sockets[b] -= 1
        used.add(a)
        used.add(b)

    if not usable(START):
        return None
    used.add(START)
    path = [START]
    while len(path) < TARGET_SPINE:
        here = path[-1]
        if sockets[here] <= 0:
            break
        # A room with one socket can only end a path, so the path never takes one before it is long enough.
        # The PC list is hand-authored and hops between areas freely, so this looks at every room and not only
        # at the disc's neighbours; the neighbours are tried first because they keep the walk natural.
        def free(kind_ok):
            return [n for n in universe if usable(n) and kind_ok(n)]
        # a leaf may only end the path, and a room with one socket in all can only be a dead end too
        not_single = lambda n: cls[n]["kind"] not in ("single", "keep")
        vanilla = [d["dest"] for d in cls[here]["doors"] if d["dest"] in universe]
        long_enough = len(path) >= MIN_SPINE
        cands = [n for n in vanilla if usable(n) and (long_enough or not_single(n))]
        if not cands:
            cands = free(not_single) if not long_enough else (free(not_single) or free(lambda n: True))
        if not cands:
            break
        nxt = rng.choice(cands)
        wire(here, nxt)
        path.append(nxt)

    # branches: grow outwards, always from the host with the most spare sockets to the unwired room with the
    # most sockets of its own, so the frontier never dries up before every room is wired (the greedy version
    # that drained one branch first left 34 rooms unwired)
    rest = [n for n in sorted(universe) if n not in used]
    while rest:
        hosts = sorted((n for n in used if sockets[n] > 0), key=lambda n: -sockets[n])
        if not hosts:
            break
        host = hosts[0]
        # a one-socket room may only end a branch, so it is wired last
        rest.sort(key=lambda n: (cls[n]["sockets"] <= 1, -cls[n]["sockets"]))
        nxt = rest[0]
        wire(host, nxt)
        rest.remove(nxt)

    # leftover sockets duplicate an existing link: a shortcut, never a new way into an unwired room
    for name in sorted(used):
        while sockets[name] > 0:
            links = plan[name]
            if not links:
                break
            target = rng.choice(links)
            plan[name].append(target)
            sockets[name] -= 1

    return {"plan": dict(plan), "path": path, "used": used, "sockets": sockets}


def apply_plan(rooms, built, cls, rng):
    """Give every wired socket an arrival payload that already arrives in its target room."""
    arrivals = collections.defaultdict(list)       # target room -> payloads the disc uses to arrive there
    for name in rooms:
        for door in rooms[name]["doors"]:
            if door["dest"] in rooms:
                arrivals[door["dest"]].append(door["orig"])
    # a room the disc never arrives into normally (r22b, a one-way drop) still needs one: take the position of
    # any door in it, which is a legal place to stand
    for name in rooms:
        if arrivals.get(name):
            continue
        here = [d["orig"] for d in rooms[name]["doors"]]
        if here:
            arrivals[name] = here
    if not arrivals.get(START):
        arrivals[START] = [d["orig"] for n in rooms for d in rooms[n]["doors"] if d["dest"] == START]
    wired = 0
    for name, targets in built["plan"].items():
        if cls[name]["kind"] == "keep":
            continue                    # a kept room's own doors stay exactly as the disc has them
        doors = [d for d in rooms[name]["doors"] if d["dest"] in rooms and d["dest"] != name]
        # sockets are used in the order the plan lists them; a room never has more used sockets than doors
        for door, target in zip(doors, targets):
            pool = arrivals.get(target)
            if not pool:
                continue                # no legal arrival for this target: leave the disc's payload alone
            door["dest"] = rng.choice(pool)
            wired += 1
    return wired


def run(template, seed):
    rng = random.Random(seed)
    best = None
    for _ in range(ATTEMPTS):
        rooms = copy.deepcopy(template)
        cls = classify(rooms, D.FORWARD | D.BRIDGE_ONLY, KEEP_VANILLA)
        built = build_spine(rooms, D.FORWARD | D.BRIDGE_ONLY, cls, rng)
        if built is None or len(built["path"]) < MIN_SPINE:
            continue
        if apply_plan(rooms, built, cls, rng) is None:
            continue
        if not D.forwards_ok(rooms):
            continue
        dealt = D.build_deal.__globals__["build_deal"]
        # reuse the shipped item deal on this door map: deal the pool, pull gate items in front of gates
        result = deal_items(rooms, rng)
        if result is None:
            continue
        seen, held, rounds = D.prove(rooms, result["dealt"])
        unheld = [g for g in result["gates"] if g not in held and g not in result["missing"]]
        lost = sorted(D.FORWARD - seen)
        one_way = D.one_way_edges(rooms)
        entry = {"ok": True, "path": built["path"], "wired": len(built["used"]), "gates": len(result["gates"]),
                 "unheld": unheld, "lost": lost, "rounds": rounds, "one_way": one_way,
                 "proof": len(seen), "slots": len(result["dealt"]), "missing": result["missing"],
                 "moved": sum(1 for n in rooms for d in rooms[n]["doors"] if d["dest"] != d["orig"])}
        if not lost and not unheld:
            return entry
        if best is None or len(lost) + len(unheld) < len(best["lost"]) + len(best["unheld"]):
            best = entry
    return best or {"ok": False, "path": [], "wired": 0, "gates": 0, "unheld": [], "lost": [],
                    "rounds": 0, "one_way": [], "proof": 0, "slots": 0, "missing": [], "moved": 0}


def deal_items(rooms, rng):
    """The shipped item rule on an already-wired door map: permute the pool, then pull gate items forward."""
    targets = [n for n in sorted(D.FORWARD) if n not in D.PINNED_ITEMS]
    hidden, dealt, pool = set(), {}, []
    for name in targets:
        for i, item in enumerate(rooms[name]["items"]):
            if item["id"] == D.NOTHING:
                continue
            if item.get("held") or (item.get("ctrl", 0) & 0x50):
                hidden.add((name, i))
            dealt[(name, i)] = item["id"]
            if item["id"] != D.EMPTY:
                pool.append(item["id"])
    if not pool:
        return None
    filled = [s for s in dealt if dealt[s] != D.EMPTY]
    ids = [dealt[s] for s in filled]
    for _ in range(len(ids) * 6):
        i, j = rng.randrange(len(ids)), rng.randrange(len(ids))
        ids[i], ids[j] = ids[j], ids[i]
    for slot, ident in zip(filled, ids):
        dealt[slot] = ident
    gates = sorted({g for n in D.FORWARD for g in D.gate_items(rooms[n])})
    missing = [g for g in gates if g not in pool]
    placed, rounds = set(), 0
    while rounds < len(gates) + 6:
        rounds += 1
        seen, stuck = D.walk(rooms, placed)
        wanted = {g for n in seen for g in D.gate_items(rooms[n])} - placed
        if not wanted:
            break
        progress = False
        for gate in sorted(wanted):
            if gate not in pool:
                continue
            seen, stuck = D.walk(rooms, placed)
            ok = [s for s in dealt if s[0] in seen and s[0] not in stuck]
            if any(dealt[s] == gate and s not in hidden for s in ok):
                placed.add(gate)
                progress = True
                continue
            holder = next((s for s in dealt if dealt[s] == gate), None)
            if holder is None:
                continue
            empty = [s for s in ok if dealt[s] == D.EMPTY and s not in hidden]
            if empty:
                target = rng.choice(empty)
                dealt[target], dealt[holder] = gate, D.EMPTY
            else:
                others = [s for s in ok if s != holder and dealt[s] != D.EMPTY and s not in hidden]
                if not others:
                    continue
                target = rng.choice(others)
                dealt[target], dealt[holder] = gate, dealt[target]
            placed.add(gate)
            progress = True
        if not progress:
            break
    return {"dealt": dealt, "gates": gates, "missing": missing}


def main():
    n = int(sys.argv[1]) if len(sys.argv) > 1 else 10
    template = S.load(SURVEY)
    S.ROOMS = template
    D.FORWARD, extra = D.vanilla_universe(template)
    D.VANILLA = set(D.FORWARD) | set(extra)
    D.BRIDGE_ONLY = set(extra)
    cls = classify(template, D.VANILLA, KEEP_VANILLA)
    counts = collections.Counter(c["kind"] for c in cls.values())
    print("rooms %d, forward-reachable %d, classes %s"
          % (len(template), len(D.FORWARD), dict(sorted(counts.items()))))
    proven = 0
    for seed in range(1, n + 1):
        r = run(template, seed)
        good = bool(r["ok"]) and not r["lost"] and not r["unheld"]
        proven += 1 if good else 0
        print("seed %3d: path %2d, wired %2d, doors moved %3d, proof %2d/%2d, gates %2d, rounds %2d%s%s%s"
              % (seed, len(r["path"]), r["wired"], r["moved"], r["proof"], len(D.FORWARD), r["gates"],
                 r["rounds"], "" if good else ", UNPROVEN",
                 "" if not r["lost"] else ", lost " + ",".join(r["lost"]),
                 "" if not r["unheld"] else ", unheld " + ",".join("0x%02x" % g for g in r["unheld"])))
        if seed == 1:
            print("   path:", " -> ".join(r["path"]))
    print("result: %d/%d seeds proven" % (proven, n))
    return 0 if proven == n else 1


if __name__ == "__main__":
    sys.exit(main())
