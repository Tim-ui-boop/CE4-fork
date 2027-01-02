"""Test: with the parts pool doubled, a room may carry two distinct heavy model IDs.

    python3 .harness/analysis/check_heavy_two.py

RED while the dealer still makes El Gigante exclusive. GREEN when at least one seed puts two heavy
IDs in one room, El Gigante may share a room but is never more than one UNIT, and every room stays
within four modules.
"""
import os
import pathlib
import shutil
import sys

os.environ.setdefault("RE4_OPTIONS", "31460375")
WS = pathlib.Path(".").resolve()
sys.path.insert(0, str(WS / ".harness/analysis"))
sys.path.insert(0, str(WS / "CE4-fork/port/tools"))
import run_all_lists as ral  # noqa: E402

WORK = WS / ".harness/heavytwo"
_, DRIVEN, _, SPAWN = ral.table()
HEAVY = {0x2B, 0x35, 0x36, 0x39, 0x3C}  # 0x35 is the experimental Mendez boss
OPTIONS2 = ral.OPTIONS2  # threaded through ral.run
# Village/castle/island basics plus both heavy families and both Krauser/Armadura variants.
OPTIONS = ((1 << 22) | (1 << 23) | (1 << 24) | (1 << 4) | (1 << 11) | (1 << 12)
           | (1 << 16) | (1 << 13) | (1 << 25) | (1 << 26) | (1 << 15) | (1 << 21))
ON = {0, 1, 2, 4, 7, 8, 9, 10, 13, 14, 15}


def active_units(body, room):
    """Ids of rows that actually occupy a module (dormant decorative rows do not)."""
    ids = []
    for no in range(len(body) // ral.ENTRY):
        at = no * ral.ENTRY
        if int.from_bytes(body[at + 0x18:at + 0x1A], "big") != room or body[at + 1] == 0:
            continue
        if ((body[at] & 1) or ((int.from_bytes(body[at + 4:at + 8], "big") >> 17) & 1)
                or body[at + 3] == 0x25 or no in DRIVEN.get(room, set())
                or no in SPAWN.get(room, set())):
            ids.append(body[at + 1])
    return ids


def main():
    if not ral.DISC.exists():
        print("disc image missing:", ral.DISC)
        return 1
    classes = ral.build()
    if classes is None:
        return 1
    disc = ral.extract()
    vanilla_lists = {name: (disc / name).read_bytes() for name in ral.LISTS}
    ratios = [2 if i in ON else 0 for i in range(16)]
    seen_two = 0
    seen_gigante_plus = 0
    ok = True
    for seed in (1, 42, 777, 2355, 31337, 1148088):
        data = WORK / ("data-%d" % seed)
        if data.exists():
            shutil.rmtree(data)
        data.mkdir(parents=True)
        r = ral.run(classes, data, disc, seed, OPTIONS)
        if r.get("ok") != "true":
            print("seed", seed, "REFUSED:", r.get("message", "?")[:200])
            ok = False
            continue
        for name in ral.LISTS:
            f = data / "randomizer/enemies" / name
            if not f.is_file():
                continue
            body = f.read_bytes()
            vanilla = vanilla_lists[name]
            rooms = set(int.from_bytes(body[no * ral.ENTRY + 0x18:no * ral.ENTRY + 0x1A], "big")
                        for no in range(len(body) // ral.ENTRY) if body[no * ral.ENTRY + 1])
            for room in rooms:
                unit_ids = active_units(body, room)
                # Vanilla script rooms may already hold two Gigante rows; only the randomizer's
                # newly dealt Gigantes are capped at one unit per room.
                gigante_units = sum(1 for no in range(len(body) // ral.ENTRY)
                                    if body[no * ral.ENTRY + 1] == 0x2B
                                    and vanilla[no * ral.ENTRY + 1] != 0x2B
                                    and int.from_bytes(body[no * ral.ENTRY + 0x18:
                                                           no * ral.ENTRY + 0x1A], "big") == room)
                if gigante_units > 1:
                    print("FAIL seed %d r%03x has %d El Gigante units" % (seed, room, gigante_units))
                    ok = False
                heavy = set(unit_ids) & HEAVY
                if len(heavy) > 2:
                    print("FAIL seed %d r%03x has %d heavy ids" % (seed, room, len(heavy)))
                    ok = False
                if len(set(unit_ids)) > 4:
                    print("FAIL seed %d r%03x has %d module kinds" % (seed, room, len(set(unit_ids))))
                    ok = False
                if len(heavy) >= 2:
                    seen_two += 1
                if 0x2B in heavy and len(heavy) > 1:
                    seen_gigante_plus += 1
    if not seen_two:
        print("FAIL: no room ever received two heavy model IDs")
        ok = False
    if not seen_gigante_plus:
        print("FAIL: no room had El Gigante alongside another heavy ID")
        ok = False
    print("rooms with two heavy IDs:", seen_two)
    print("rooms with El Gigante plus another heavy:", seen_gigante_plus)
    print("RESULT:", "two-heavy cap works with the other caps intact" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
