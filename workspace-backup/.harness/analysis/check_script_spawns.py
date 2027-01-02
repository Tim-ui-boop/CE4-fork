"""Test: script-spawned Ganados at the church and outside it are dealt.

    python3 .harness/analysis/check_script_spawns.py

RED while those rows are DRIVEN; GREEN when SPAWN rows change id and protected rows do not.
"""
import os
import pathlib
import subprocess
import sys

os.environ["RE4_OPTIONS"] = "31460375"  # the launcher's defaults, including basic families
WS = pathlib.Path(".").resolve()
sys.path.insert(0, str(WS / ".harness/analysis"))
sys.path.insert(0, str(WS / "CE4-fork/port/tools"))
import run_all_lists as ral  # noqa: E402
import emlist_dump as em  # noqa: E402

SPAWN = {0x117: {0x50, 0x51}, 0x118: set(range(0x79, 0x80))}
# 0x78 is id 0x3b (TRUCK), not the dog: R118Init stores its pointer in r118_work->em.
# The real dogs are 0x82..0x84 (id 0x22) and only have their be_flag cleared, so they stay eligible.
PROTECTED = {(0x118, 0x78), (0x102, 0x4C)}


def main():
    table = (ral.APP / "EnemyRooms.java").read_text()
    if "static final int[][] SPAWN" not in table:
        print("FAIL: EnemyRooms.java has no SPAWN table")
        return 1
    classes = ral.build()
    if classes is None:
        return 1
    disc = ral.extract()
    ok = True
    changed_rows = set()
    for seed in (1, 42, 777, 31337):
        data = ral.WORK / ("spawn-%d" % seed)
        if data.exists():
            import shutil
            shutil.rmtree(data)
        data.mkdir(parents=True)
        r = ral.run(classes, data, disc, seed, ral.OPTIONS)
        if r.get("ok") != "true":
            print("seed", seed, "REFUSED:", r.get("message", "?")[:200])
            ok = False
            continue
        body = (data / "randomizer/enemies/etc/emleon01.esl").read_bytes()
        vanilla = next(em.find_list(ral.DISC, "emleon01.esl"))[1]
        for room, entries in SPAWN.items():
            for no in sorted(entries):
                at = no * 32
                if int.from_bytes(vanilla[at + 0x18:at + 0x1A], "big") != room:
                    print("FAIL: row", hex(no), "is not in", hex(room))
                    ok = False
                    continue
                if body[at + 1] != vanilla[at + 1]:
                    changed_rows.add((room, no))
        # rows that must keep their identity: dog at r118/0x78, merchant at r102/0x4C
        for target_room, target_no in PROTECTED:
            for name in ral.LISTS:
                vfile = ral.WORK / "disc/files" / name
                if not vfile.is_file():
                    continue
                vanilla = vfile.read_bytes()
                at = target_no * 32
                if int.from_bytes(vanilla[at + 0x18:at + 0x1A], "big") != target_room:
                    continue
                out = (data / "randomizer/enemies" / name).read_bytes()
                if out[at + 1] != vanilla[at + 1]:
                    print("FAIL: protected row", hex(target_room), hex(target_no), "changed id")
                    ok = False
    for room, entries in SPAWN.items():
        for no in sorted(entries):
            if (room, no) not in changed_rows:
                print("FAIL: row", hex(room), hex(no), "never changed across the seeds")
                ok = False
    print("RESULT:", "all script-spawn checks pass" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
