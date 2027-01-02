#!/usr/bin/env python3
"""Reproduce the phone's 2-of-96 verdict: the proof read the snapshot, not the written doors.

  python3 .harness/analysis/proof_reset.py [seeds]

DoorShuffle.scan(root) applies randomizer/doors.orig.txt to `door.dest` as well as `door.orig`. That is right
when a NEW deal starts (it must start from the disc's own map), but the same scan was also used for the final
proof. After writing, the proof therefore walked the snapshot with the newly dealt items. Gate items had been
placed where the *shuffled* doors lead, so the snapshot doors could only reach the first two rooms: the exact
"NOT proven: 2 of 96 rooms" the player saw, identical on every seed.

The fix adds scan(root, false) for the proof: `door.orig` still comes from the snapshot, but `door.dest` comes
from the bytes on disk -- the deal the player will actually walk.
"""
import copy
import random
import sys

sys.path.insert(0, ".harness/analysis")
import spine_deal as SD          # noqa: E402
import deal_check as D           # noqa: E402
import spine_check as S          # noqa: E402


def snapshot_of(template):
    return {(name, i): d["orig"] for name, room in template.items()
            for i, d in enumerate(room["doors"])}


def reset_doors(rooms, snapshot):
    """scan(root) with resetDest=true: the vanilla record overwrites the doors just written."""
    for name, room in rooms.items():
        for i, door in enumerate(room["doors"]):
            door["dest"] = snapshot[(name, i)]


def run(template, seed, snapshot, reset_for_proof):
    rng = random.Random(seed)
    for _ in range(SD.ATTEMPTS):
        rooms = copy.deepcopy(template)
        cls = SD.classify(rooms, D.FORWARD | D.BRIDGE_ONLY, SD.KEEP_VANILLA)
        built = SD.build_spine(rooms, D.FORWARD | D.BRIDGE_ONLY, cls, rng)
        if built is None or len(built["path"]) < SD.MIN_SPINE:
            continue
        if SD.apply_plan(rooms, built, cls, rng) is None:
            continue
        if not D.forwards_ok(rooms):
            continue
        result = SD.deal_items(rooms, rng)
        if result is None:
            continue
        # the deal as written to disk: shuffled doors, newly dealt items
        written = copy.deepcopy(rooms)
        dealt = result["dealt"]
        for (name, i), ident in dealt.items():
            if name in written and i < len(written[name]["items"]):
                written[name]["items"][i]["id"] = ident
        proof = copy.deepcopy(written)
        if reset_for_proof:
            reset_doors(proof, snapshot)
        seen, held, rounds = D.prove(proof, dealt)
        missing = [g for g in result["gates"] if g not in held and g not in result["missing"]]
        return {"proof": len(seen), "lost": sorted(D.FORWARD - seen), "missing": missing,
                "rounds": rounds}
    return None


def main():
    n = int(sys.argv[1]) if len(sys.argv) > 1 else 8
    template = S.load(SD.SURVEY)
    S.ROOMS = template
    D.FORWARD, extra = D.vanilla_universe(template)
    D.VANILLA = set(D.FORWARD) | set(extra)
    D.BRIDGE_ONLY = set(extra)
    snapshot = snapshot_of(template)
    print("universe %d rooms; snapshot has %d door payloads" % (len(D.FORWARD), len(snapshot)))
    for reset in (True, False):
        label = "OLD proof: scan() resets doors from snapshot" if reset else \
                "NEW proof: scan(false) reads the written doors"
        counts, good = [], 0
        for seed in range(1, n + 1):
            r = run(template, seed, snapshot, reset)
            if r is None:
                continue
            counts.append(r["proof"])
            if not r["lost"] and not r["missing"]:
                good += 1
            if seed == 1:
                print("   seed 1: proof %d/%d, lost %d, gates short %d, rounds %d"
                      % (r["proof"], len(D.FORWARD), len(r["lost"]), len(r["missing"]), r["rounds"]))
        print("%-48s %d/%d seeds proven, rooms: %s"
              % (label, good, n, ", ".join(map(str, counts))))
    return 0


if __name__ == "__main__":
    sys.exit(main())
