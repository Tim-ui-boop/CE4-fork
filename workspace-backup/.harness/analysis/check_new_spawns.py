"""Test: newly promoted SPAWN rows get a real identity deal; excluded script rows stay fixed.

    python3 .harness/analysis/check_new_spawns.py

RED while these audited rows are still DRIVEN (appearance-only). GREEN when each changes id in at
least one seed and every excluded identity-reading row keeps its disc id.

The rooms/rows come from the per-room script audits in docs/superpowers/specs/ (28 Nov). Only rows
whose script merely spawns them, or uses generic calls plus an aliased engine count, are promoted.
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

WORK = WS / ".harness/newspawns"
SEEDS = [1, 42, 777, 31337, 1148088]
ID, ROOM = 0x01, 0x18

PROMOTED = {
    # Luis cabin siege (29 Nov): set 0x1D/0x21 is preserved by the dealer.
    0x11C: set(range(0xC9, 0xD2)),
    0x104: {0xF2, 0xF8, 0xF9, 0xFA, 0xFB, 0xFE},
    0x105: {0x59, 0x64, 0x65, 0x66, 0x68, 0x69, 0x6B, 0x6C, 0x6D, 0x6E},
    0x10A: {0x72, 0x73, 0x85, 0x86, 0x9F, 0xAE, 0xB1, 0xB2, 0xB3, 0xB4, 0xB5,
            0xB6, 0xB7, 0xB8, 0xB9, 0xBA, 0xC4, 0xC5, 0xC6, 0xC7},
    0x10C: {0x04, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C},
    0x205: {0x58, 0x68, 0x69, 0x6A, 0x6B, 0x6C, 0x6D, 0x6E, 0x6F, 0x70},
    0x209: {0x79, 0x7B, 0x7C, 0x7E, 0x7F, 0x88, 0x89, 0x8B, 0x94, 0x95, 0x96,
            0x9D, 0x9E, 0x9F, 0xA0, 0xA1, 0xA2},
    0x226: {0xAA, 0xAB, 0xAC, 0xB3, 0xB4, 0xB5, 0xB6, 0xB7, 0xB8, 0xBA, 0xBB,
            0xBC, 0xBD, 0xBF, 0xC0, 0xC3, 0xC4, 0xC5},
    # Island (stage 3) audit, 28 Nov: plain discarded setEm rows, no Ganado virtuals or identity
    # reads. Count gates in r300/r30b/r30e/r316 are exact (0x10,0x20) with ALIAS=true.
    0x300: {0x00, 0x01, 0x02, 0x03, 0x04, 0x07, 0x0B, 0x39, 0x41, 0x42, 0x45},
    0x303: {0x24},
    0x304: {0x25},
    0x305: {0x47, 0x48, 0xBC},
    0x306: {0x30, 0x31},
    0x30B: {0x5D, 0x60, 0x63},
    0x30D: {0x5C, 0x5E},
    0x30E: {0x76, 0x77, 0x78, 0x79, 0x7A, 0x7B},
    0x316: {0x04, 0x06, 0x07},
    0x321: {0x67, 0x68, 0x69, 0x6A},
}
# Rows the audits explicitly excluded because their scripts read identity or call Ganado virtuals.
PROTECTED = {
    (0x226, 0xB9), (0x226, 0xAE), (0x226, 0xAF), (0x226, 0xB0),
    (0x209, 0x7D), (0x209, 0x8D), (0x209, 0x93), (0x209, 0x98), (0x209, 0x99),
    (0x209, 0x9A), (0x209, 0x9B), (0x209, 0xA3), (0x209, 0xA4), (0x209, 0xA5),
    (0x104, 0xF0), (0x104, 0xF1), (0x104, 0xF3), (0x104, 0xF4), (0x104, 0xF5),
    (0x104, 0xF6), (0x104, 0xF7), (0x10C, 0x02),
    # Found by the test, not the static script audit: a merchant figure and two named-motion rows.
    (0x104, 0x5E), (0x104, 0xFC), (0x104, 0xFD),
    # Island rows whose scripts read identity or drive a named class; explicitly not promoted.
    (0x300, 0x55), (0x300, 0x65), (0x306, 0x2E), (0x306, 0x2F), (0x307, 0x32),
    (0x308, 0x58), (0x309, 0x34), (0x30C, 0x40), (0x310, 0x5A),
    (0x320, 0x64), (0x329, 0x95), (0x330, 0xA0),
}


def locate(vanilla, room, no):
    for name, body in vanilla.items():
        at = no * ral.ENTRY
        if at + ral.ENTRY <= len(body) and int.from_bytes(body[at + ROOM:at + ROOM + 2], "big") == room:
            return name
    return None


def main():
    if not ral.DISC.exists():
        print("disc image missing:", ral.DISC)
        return 1
    classes = ral.build()
    if classes is None:
        return 1
    disc = ral.extract()
    vanilla = {name: (disc / name).read_bytes() for name in ral.LISTS}
    targets = {(room, no) for room, rows in PROMOTED.items() for no in rows}
    where = {key: locate(vanilla, *key) for key in targets | PROTECTED}
    missing = [key for key, name in where.items() if name is None]
    if missing:
        print("FAIL: rows not found on disc:", [tuple(hex(x) for x in k) for k in missing])
        return 1

    ok = True
    changed = set()
    for seed in SEEDS:
        options = 128564223 if seed == 1148088 else ral.OPTIONS
        data = WORK / ("data-%d" % seed)
        if data.exists():
            shutil.rmtree(data)
        data.mkdir(parents=True)
        r = ral.run(classes, data, disc, seed, options)
        if r.get("ok") != "true":
            print("seed", seed, "REFUSED:", r.get("message", "?")[:200])
            ok = False
            continue
        for key in targets | PROTECTED:
            name = where[key]
            src = vanilla[name]
            out = (data / "randomizer/enemies" / name).read_bytes()
            at = key[1] * ral.ENTRY
            if src[at + ID] == 0:
                print("FAIL", key, "empty vanilla row")
                ok = False
            elif src[at + ID] != out[at + ID]:
                if key in PROTECTED:
                    print("FAIL seed %d excluded row r%03x/0x%02x changed id" % (seed, key[0], key[1]))
                    ok = False
                else:
                    changed.add(key)
    never = targets - changed
    for key in sorted(never):
        print("FAIL: promoted row r%03x/0x%02x never changed id" % key)
        ok = False
    for room, rows in PROMOTED.items():
        n = sum(1 for no in rows if (room, no) in changed)
        print("r%03x: %d/%d rows changed id" % (room, n, len(rows)))
    print("RESULT:", "new SPAWN rows are dealt and exclusions hold" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
