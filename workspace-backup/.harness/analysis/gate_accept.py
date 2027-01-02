"""Would the gate-aware key placement make most seeds playable?

Approximates the app's new rule on the real 97-room graph (model availability is left out: the survey does
not carry the ITM id tables, and this question is about the gate order only).
"""
import importlib.util
import random
import sys

sys.argv = ["door_gen", "0"]
spec = importlib.util.spec_from_file_location("dg", ".harness/analysis/door_gen.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)


def vanilla_room(key):
    for room, info in m.rooms.items():
        if key in info["items"]:
            return room
    return None


def plan(edges, rng, reachable_fn):
    held, placement = set(), {}
    keys = sorted({g for info in m.rooms.values() for g in info["gates"]})
    for _ in range(64):
        now = reachable_fn(held)
        progress = False
        for key in keys:
            if key in held:
                continue
            needed = any(key in m.rooms[r]["gates"] for r in now)
            if not needed:
                continue
            was = vanilla_room(key)
            if was in now:
                placement[key] = was
                held.add(key)
                progress = True
                continue
            cands = [r for r in now if key not in m.rooms[r]["gates"]]
            if not cands:
                continue
            placement[key] = rng.choice(cands)
            held.add(key)
            progress = True
        if not progress:
            break
    return placement, held


def run(seed, cross):
    rng = random.Random(seed)
    edges = m.shuffle(rng, cross)

    def reachable(held):
        return m.walk(edges, {}, held)

    placement, held = plan(edges, rng, reachable)
    final = m.walk(edges, placement, held)
    return len(final & set(m.VANILLA)), len(m.VANILLA)


for cross in (False, True):
    ok = 0
    print("mode:", "cross-stage" if cross else "same stage")
    for seed in range(1, 13):
        got, total = run(seed, cross)
        good = got >= total
        ok += good
        print("  seed %2d: %3d/%3d rooms %s" % (seed, got, total, "ok" if good else "REJECTED"))
    print("accepted %d/12" % ok)
