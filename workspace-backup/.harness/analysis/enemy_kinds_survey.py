"""Read-only survey: which enemy kinds each room uses, from the disc's ESL lists.

Answers the feasibility question for an enemy-TYPE shuffle: the game loads at most
4 enemy modules at once (EmReadModule[4], read.cpp:78) and those slots are cleared
on every door transition (game.cpp:1259). So the budget is per room visit.

For every room this reports:
  - the distinct enemy ids its live entries use (the module budget it spends)
  - how many of those are Ganado-family (0x10..0x20, excluding 0x18 Trader)
  - free slots left of 4
  - the (id, type) pairs, since `type` is the model sub-variant inside a module

Nothing is written to the disc or the repo.
"""
import json
import pathlib
import sys
from collections import defaultdict

REPO = pathlib.Path("CE4-fork")
sys.dont_write_bytecode = True
sys.path.insert(0, str(REPO / "port/tools"))
import emlist_dump as em  # noqa: E402

DISC1 = pathlib.Path("Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso")
DISC2 = pathlib.Path("Resident Evil 4 (USA) (Disc 2)/Resident Evil 4 (USA) (Disc 2).iso")

LISTS = ["emleon%02d.esl" % i for i in range(8)] + ["omake%02d.esl" % i for i in range(3)]
GANADO = lambda i: 0x10 <= i <= 0x20 and i != 0x18
NAMES = em.editor_names()


def name(i):
    return NAMES.get(i, ("id %02x" % i, [], []))[0]


def survey():
    rooms = defaultdict(lambda: {"kinds": defaultdict(int), "pairs": defaultdict(int), "lists": set()})
    found = []
    seen = set()
    for disc in (DISC1, DISC2):
        if not disc.exists():
            continue
        for listname in LISTS:
            if listname in seen:
                continue
            for where, body in em.find_list(disc, listname):
                seen.add(listname)
                found.append((listname, str(where)))
                for e in em.entries(body):
                    if not e["alive"]:
                        continue
                    rid = e.get("id", 0)
                    if rid == 0:
                        continue
                    room = e.get("room", 0)
                    key = "r%03x" % room
                    r = rooms[key]
                    r["kinds"][rid] += 1
                    r["pairs"][(rid, e.get("type", 0))] += 1
                    r["lists"].add(listname)
                break  # first copy of each list is enough
    return rooms, found


def main():
    rooms, found = survey()
    print("lists read:", len(found))
    for f in found:
        print("  ", f[0])
    print("rooms with live enemies:", len(rooms))

    out = {}
    hist = defaultdict(int)
    ganado_hist = defaultdict(int)
    for key in sorted(rooms):
        r = rooms[key]
        kinds = sorted(r["kinds"])
        g = [k for k in kinds if GANADO(k)]
        hist[len(kinds)] += 1
        ganado_hist[len(g)] += 1
        out[key] = {
            "kinds": {"%02x" % k: r["kinds"][k] for k in kinds},
            "kind_names": [name(k) for k in kinds],
            "n_kinds": len(kinds),
            "n_ganado_kinds": len(g),
            "free_slots": max(0, 4 - len(kinds)),
            "pairs": ["%02x/%d x%d" % (k, t, n) for (k, t), n in sorted(r["pairs"].items())],
            "lists": sorted(r["lists"]),
        }

    print("\ndistinct kinds per room (module budget, max 4):")
    for n in sorted(hist):
        print("  %d kinds: %3d rooms" % (n, hist[n]))
    print("\ndistinct GANADO kinds per room (the type-shuffle pool):")
    for n in sorted(ganado_hist):
        print("  %d ganado kinds: %3d rooms" % (n, ganado_hist[n]))

    multi = [k for k, v in out.items() if v["n_ganado_kinds"] >= 2]
    print("\nrooms with 2+ Ganado kinds (a type swap is visible there): %d" % len(multi))
    print("  ", ", ".join(multi[:40]))

    path = pathlib.Path(".harness/analysis/enemy_kinds_survey.json")
    path.write_text(json.dumps(out, indent=1))
    print("\nwrote", path)


if __name__ == "__main__":
    main()
