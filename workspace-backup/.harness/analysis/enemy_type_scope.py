"""Read-only: how many Ganado entries could take a DIFFERENT model type / weapon
using only what their own module already loads?

Why this is the interesting axis: the game loads at most 4 enemy modules
(EmReadModule[4], read.cpp:78) and clears them on every door transition
(game.cpp:1259, gameDoordemo Rno0==4). The disc survey shows 54 of 85 enemy rooms
use exactly ONE Ganado kind, so swapping enemy *ids* is mostly invisible.

But `type` (cModel::type) selects a model variant INSIDE the already-loaded module,
and `flag` bit28 (Weapon ChainSaw) gives any village Ganado the saw behaviour:
em10.cpp:18082 sets Wep_type=4 when mot[67]/mot[68] exist and bit28 is set, and
Em10WeaponSet (em10_set.cpp:267-273) loads those two for EVERY type. So a chainsaw
Ganado needs no extra module.

Supported types per module come from the `case N:` labels of its EmNNSet function.
"""
import json
import pathlib
import re
import sys
from collections import defaultdict

REPO = pathlib.Path("CE4-fork")
sys.dont_write_bytecode = True
sys.path.insert(0, str(REPO / "port/tools"))
import emlist_dump as em  # noqa: E402

DISC1 = pathlib.Path("Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso")
DISC2 = pathlib.Path("Resident Evil 4 (USA) (Disc 2)/Resident Evil 4 (USA) (Disc 2).iso")
LISTS = ["emleon%02d.esl" % i for i in range(8)]

# id -> module directory, from the game's own editor table order (t_emlist.cpp EmListIdTbl)
ID_MODULE = {
    0x10: "em10", 0x11: "em11", 0x12: "em12", 0x13: "em13", 0x14: "em14",
    0x15: "em15", 0x16: "em16", 0x17: "em17", 0x19: "em19", 0x1A: "em1a",
    0x1B: "em1b", 0x1C: "em1c", 0x1D: "em1d", 0x1E: "em1e", 0x1F: "em1f",
}
CHAINSAW = 1 << 28
NAMES = em.editor_names()


def supported_types(eid):
    """The `case N:` labels of the module's EmNNSet switch = the model types it can show."""
    mod = ID_MODULE.get(eid)
    if not mod:
        return None
    p = REPO / "src" / mod / ("%s_set.cpp" % mod)
    if not p.exists():
        return None
    text = p.read_text(errors="replace")
    m = re.search(r"void\s+Em\w+Set\w*\([^)]*\)\s*\{", text)
    if not m:
        return None
    body = text[m.end():]
    # stop at the next top-level function
    nxt = re.search(r"\n\}\s*\n", body)
    if nxt:
        body = body[:nxt.start()]
    return sorted({int(n) for n in re.findall(r"^\s{4}case (\d+):", body, re.M)})


def main():
    types = {i: supported_types(i) for i in ID_MODULE}
    print("model types each Ganado module can show (from its EmNNSet switch):")
    for i in sorted(types):
        nm = NAMES.get(i, ("?",))[0]
        print("  %02x %-14s %s -> %s" % (i, nm, ID_MODULE[i], types[i]))

    rooms = defaultdict(lambda: defaultdict(list))
    seen = set()
    for disc in (DISC1, DISC2):
        if not disc.exists():
            continue
        for ln in LISTS:
            if ln in seen:
                continue
            for _, body in em.find_list(disc, ln):
                seen.add(ln)
                for e in em.entries(body):
                    if e["alive"] and e["id"] in ID_MODULE:
                        rooms["r%03x" % e["room"]][e["id"]].append(e)
                break

    print("\nper-room chance to vary the model type of entries already there:")
    total = vary = saw_now = saw_possible = 0
    rows = []
    for room in sorted(rooms):
        for eid, entries in sorted(rooms[room].items()):
            sup = types[eid] or []
            used = {e["type"] for e in entries}
            unused = [t for t in sup if t not in used]
            n = len(entries)
            total += n
            if len(sup) > 1:
                vary += n
            for e in entries:
                if e["flag"] & CHAINSAW:
                    saw_now += 1
            # village modules (Ganado class 0) can carry the saw: em10/12/13/15/16/17
            if eid in (0x10, 0x12, 0x13, 0x15, 0x16, 0x17):
                saw_possible += n
            rows.append({
                "room": room, "id": "%02x" % eid, "name": NAMES.get(eid, ("?",))[0],
                "entries": n, "types_used": sorted(used), "types_supported": sup,
                "types_unused": unused,
            })

    print("  Ganado entries total:            %d" % total)
    print("  in a module with 2+ model types: %d" % vary)
    print("  already carrying a chainsaw:     %d" % saw_now)
    print("  in a saw-capable village module: %d" % saw_possible)

    multi = [r for r in rows if len(r["types_supported"]) > 1]
    print("\nrooms where the model type can actually change (%d room/kind pairs):" % len(multi))
    for r in multi[:25]:
        print("  %s %s %-14s x%-3d used %-12s unused %s" % (
            r["room"], r["id"], r["name"], r["entries"],
            str(r["types_used"]), r["types_unused"]))

    pathlib.Path(".harness/analysis/enemy_type_scope.json").write_text(json.dumps(rows, indent=1))
    print("\nwrote .harness/analysis/enemy_type_scope.json")


if __name__ == "__main__":
    main()
