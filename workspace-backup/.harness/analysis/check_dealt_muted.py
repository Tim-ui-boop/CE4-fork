"""Test: every deal must write dealt enemy kinds into no-sound.txt.

    python3 .harness/analysis/check_dealt_muted.py

The runtime rewrites a muted module's DRS sound-bank record to the empty slot on read, because
dealt banks fault in the synth when their voices play (r111, build 6320: iss_new_voice_work crash
right after the dealt kinds spawned; em36 is the r101-era known faulter). Muting was briefly
removed on 26 Nov 2026 while it was suspected in the r118 crashes of builds 6315-6318; those
turned out to be the module-list walk and the companion slot across doors, so the muting is back.

This check deals several seeds and asserts every no-sound.txt entry names a pool enemy module.
"""
import os
import pathlib
import re
import shutil
import subprocess
import sys

os.environ.setdefault("RE4_OPTIONS", "31460375")
WS = pathlib.Path(".").resolve()
sys.path.insert(0, str(WS / ".harness/analysis"))
sys.path.insert(0, str(WS / "CE4-fork/port/tools"))
import run_all_lists as ral  # noqa: E402

APP = ral.APP
WORK = WS / ".harness/dealtmuted"
POOL_IDS = {0x10, 0x12, 0x13, 0x15, 0x16, 0x17, 0x1A, 0x1B, 0x1C, 0x1D, 0x1E, 0x1F,
            0x20, 0x2B, 0x2C, 0x2D, 0x35, 0x36, 0x39, 0x3C}
RUNNER = """
package com.ast.re4decomp;
import java.io.File;
public final class MuteRunner {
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
    (WORK / "MuteRunner.java").write_text(RUNNER)
    classes = WORK / "classes"
    classes.mkdir()
    sources = [APP / name for name in (
        "EnemyShuffle.java", "EnemyRooms.java", "EnemySoundPlanner.java", "BriefcaseShuffle.java", "MerchantShuffle.java",
        "ItemShuffle.java", "DoorCatalog.java", "DoorShuffle.java", "DoorParity.java", "DoorAnchors.java", "DoorProof.java", "DoorState.java", "PcDoorRoute.java", "WeaponStatsShuffle.java")]
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes)]
                       + [str(f) for f in sources]
                       + [str(stub / "Log.java"), str(WORK / "MuteRunner.java")],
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
    for seed in (1, 42, 777, 2355, 31337):
        data = WORK / ("data-%d" % seed)
        data.mkdir(parents=True)
        p = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.MuteRunner",
                            str(data), str(disc), str(seed)], capture_output=True, text=True)
        if "ok=true" not in p.stdout:
            print("seed", seed, "REFUSED", p.stdout.strip()[:300])
            ok = False
            continue
        ns = data / "randomizer/enemies/no-sound.txt"
        silent = ns.read_text().split() if ns.is_file() else []
        bad = [m for m in silent if not re.fullmatch(r"em[0-9a-f]{2}", m)
               or int(m[2:], 16) not in POOL_IDS]
        print("seed %-6d muted=%s" % (seed, silent))
        if not silent:
            print("  FAIL: no dealt enemy is muted (the synth crash comes back)")
            ok = False
        if bad:
            print("  FAIL: no-sound.txt has non-pool entries", bad)
            ok = False
    print("RESULT:", "dealt enemies are muted" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
