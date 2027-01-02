"""Test: the trader (enemy id 0x18) and the story rows are never randomized.

    python3 .harness/analysis/check_trader_untouched.py

The deal loop used to swap every active or script-spawned row's id with no check of what the row
was, so the merchant (the disc's own name table calls id 0x18 "Trader", module em18) turned into a
pool enemy -- the user met a Ganado instead of the r102 underground-passage merchant. The dealer
now skips id 0x18 rows entirely, and the story rows (the dog Leon rescues: r103 row 0x56 at the
trap, r100 row 0x09 in the after-state fight) keep their exact disc bytes. The merchant figure
outside the Mendez boss room (r10f rows 0x3D/0x49) is not id 0x18: it is id 0x13/0x14/0x1E with
TYPE 0x06, so those rows are protected too. This check deals several seeds and asserts every
merchant and story row in every list is byte-identical to the disc.
"""
import os
import pathlib
import shutil
import subprocess
import sys

os.environ.setdefault("RE4_OPTIONS", "31460375")
WS = pathlib.Path(".").resolve()
sys.path.insert(0, str(WS / ".harness/analysis"))
sys.path.insert(0, str(WS / "CE4-fork/port/tools"))
import run_all_lists as ral  # noqa: E402
import emlist_dump as em  # noqa: E402

APP = ral.APP
WORK = WS / ".harness/tradercheck"
ENTRY = 0x20
TRADER = 0x18
STORY_ROWS = {(0x100, 0x09), (0x103, 0x56)}  # the rescued dog, room -> list row
RUNNER = """
package com.ast.re4decomp;
import java.io.File;
public final class TraderRunner {
  public static void main(String[] a) throws Exception {
    int[] ratios = new int[16];
    for (int i = 0; i < ratios.length; i++) ratios[i] = 1;
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(new File(a[0]), new File(a[1]),
        Long.parseLong(a[2]), -1, ratios);
    System.out.println("ok=" + r.ok);
  }
}
"""


def build():
    if WORK.exists():
        shutil.rmtree(WORK)
    stub = WORK / "stub/android/util"
    stub.mkdir(parents=True)
    (stub / "Log.java").write_text("""package android.util;
public final class Log {
  public static int i(String t, String m) { return 0; }
  public static int e(String t, String m) { return 0; }
  public static int e(String t, String m, Throwable x) { return 0; }
  public static int w(String t, String m) { return 0; }
  public static int d(String t, String m) { return 0; }
}
""")
    (WORK / "TraderRunner.java").write_text(RUNNER)
    classes = WORK / "classes"
    classes.mkdir()
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes),
                        str(APP / "EnemyShuffle.java"), str(APP / "EnemyRooms.java"),
                        str(stub / "Log.java"), str(WORK / "TraderRunner.java")],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:3000])
        return None
    return classes


def main():
    classes = build()
    if classes is None:
        return 1
    disc = ral.extract()
    ok = True
    checked = 0
    for seed in (1, 42, 777, 2355, 31337):
        data = WORK / ("data-%d" % seed)
        data.mkdir(parents=True)
        p = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.TraderRunner",
                            str(data), str(disc), str(seed)], capture_output=True, text=True)
        if "ok=true" not in p.stdout:
            print("seed", seed, "REFUSED", p.stdout.strip()[:300])
            ok = False
            continue
        for name in ral.LISTS:
            f = data / "randomizer/enemies" / name
            if not f.is_file():
                continue
            body = f.read_bytes()
            vanilla = next(em.find_list(ral.DISC, f.name))[1]
            for no in range(min(len(body), len(vanilla)) // ENTRY):
                at = no * ENTRY
                room = int.from_bytes(body[at + 0x18:at + 0x1A], "big")
                def merchant(row):
                    return (row[at + 0x01] == TRADER or
                            (row[at + 0x02] == 0x06 and row[at + 0x01] in (0x13, 0x14, 0x1E)))
                is_trader = merchant(body) or merchant(vanilla)
                is_story = (room, no) in STORY_ROWS
                if not is_trader and not is_story:
                    continue
                checked += 1
                if body[at:at + ENTRY] != vanilla[at:at + ENTRY]:
                    print("  FAIL: seed %d %s row %#x (r%03x) %s row changed" %
                          (seed, name, no, room,
                           "story" if is_story else "trader"))
                    ok = False
    print("protected rows checked:", checked)
    print("RESULT:", "the trader and story rows are never touched" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
