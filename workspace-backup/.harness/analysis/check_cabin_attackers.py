"""Test: the nine Luis cabin attackers are really dealt, while Luis stays byte-exact.

    python3 .harness/analysis/check_cabin_attackers.py

RED before r11c rows 0xC9..0xD1 are promoted to SPAWN and the dealer preserves their `set`.
GREEN when those rows change id in at least one seed, keep their vanilla `set` in every seed,
Luis's row 0xC8 stays byte-identical, and no restore/no-fit is logged for r11c.
"""
import pathlib
import shutil
import subprocess
import sys

__import__("os").environ.setdefault("RE4_OPTIONS", "31460375")
WS = pathlib.Path(".").resolve()
sys.path.insert(0, str(WS / ".harness/analysis"))
sys.path.insert(0, str(WS / "CE4-fork/port/tools"))
import run_all_lists as ral  # noqa: E402

WORK = WS / ".harness/cabinattackers"
SEEDS = [1, 42, 777, 31337, 1148088]
CABIN = 0x11C
LUIS, FIRST, LAST = 0xC8, 0xC9, 0xD1
ID, SET, ROOM = 0x01, 0x03, 0x18
DEFAULT2 = sum(1 << i for i in range(15)) | sum(1 << i for i in range(6, 17))
RUNNER = """
package com.ast.re4decomp;
import java.io.File;
public final class CabinRunner {
  public static void main(String[] a) throws Exception {
    int[] ratios = new int[37];
    for (int i = 0; i < ratios.length; i++) ratios[i] = 2;
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(new File(a[0]), new File(a[1]),
        Long.parseLong(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4]), ratios);
    System.out.println("ok=" + r.ok);
  }
}
"""


def build():
    stub = WORK / "stub/android/util"
    stub.mkdir(parents=True, exist_ok=True)
    (stub / "Log.java").write_text("""package android.util;
public final class Log {
  public static int i(String t, String m) { return 0; }
  public static int e(String t, String m) { return 0; }
  public static int w(String t, String m) { return 0; }
}
""")
    (WORK / "CabinRunner.java").write_text(RUNNER)
    classes = WORK / "classes"
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    files = [ral.APP / "EnemyShuffle.java", ral.APP / "EnemyRooms.java", stub / "Log.java",
             WORK / "CabinRunner.java"]
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes)] + [str(f) for f in files],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:3000])
        return None
    return classes


def cabin_rows(vanilla):
    where = {}
    for name, body in vanilla.items():
        for no in range(len(body) // ral.ENTRY):
            at = no * ral.ENTRY
            room = int.from_bytes(body[at + ROOM:at + ROOM + 2], "big")
            if room == CABIN and LUIS <= no <= LAST:
                where[no] = (name, at)
    return where


def main():
    if not ral.DISC.exists():
        print("disc image missing:", ral.DISC)
        return 1
    classes = build()
    if classes is None:
        return 1
    disc = ral.extract()
    vanilla = {n: (disc / n).read_bytes() for n in ral.LISTS}
    where = cabin_rows(vanilla)
    if len(where) != 10:
        print("FAIL: expected ten r11c rows, found", sorted(where))
        return 1
    ok = True
    changed = set()
    for seed in SEEDS:
        data = WORK / ("data-%d" % seed)
        if data.exists():
            shutil.rmtree(data)
        data.mkdir(parents=True)
        p = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.CabinRunner",
                            str(data), str(disc), str(seed), str(ral.OPTIONS), str(DEFAULT2)],
                           capture_output=True, text=True)
        if "ok=true" not in p.stdout:
            print("seed", seed, "REFUSED:", p.stdout.strip()[:200])
            ok = False
            continue
        detail = (data / "randomizer/enemies/room-debug.txt").read_text()
        for line in detail.splitlines():
            if "r11c" in line and ("RESTORE" in line or "NO_FIT" in line):
                print("FAIL seed %d cabin row refused: %s" % (seed, line[:160]))
                ok = False
        for no in sorted(where):
            name, at = where[no]
            src = vanilla[name][at:at + ral.ENTRY]
            dst = (data / "randomizer/enemies" / name).read_bytes()
            dst = dst[at:at + ral.ENTRY]
            if no == LUIS:
                if src != dst:
                    print("FAIL seed %d: Luis's row 0xC8 changed" % seed)
                    ok = False
            else:
                if dst[SET] != src[SET]:
                    print("FAIL seed %d r11c/0x%02x set changed %02x -> %02x"
                          % (seed, no, src[SET], dst[SET]))
                    ok = False
                if dst[ID] != src[ID]:
                    changed.add(no)
    never = set(range(FIRST, LAST + 1)) - changed
    if never:
        print("FAIL: cabin attackers never changed id:", sorted(hex(x) for x in never))
        ok = False
    print("r11c attackers changed:", len(changed), "/ 9")
    print("RESULT:", "cabin attackers are dealt and Luis is safe" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
