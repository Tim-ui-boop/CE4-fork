"""Test: counted rows can receive boss ids when their room's count is alias-safe.

    python3 .harness/analysis/check_count_deal.py

RED while EnemyShuffle.counted() rejects every out-of-range id; GREEN when rooms marked ALIAS use
the gated engine count. All other deals must stay within the existing module/heavy budgets.
"""
import os
import pathlib
import re
import shutil
import subprocess
import sys

os.environ["RE4_OPTIONS"] = "31460375"
WS = pathlib.Path(".").resolve()
sys.path.insert(0, str(WS / ".harness/analysis"))
sys.path.insert(0, str(WS / "CE4-fork/port/tools"))
import run_all_lists as ral  # noqa: E402
import emlist_dump as em  # noqa: E402

APP = ral.APP
WORK = WS / ".harness/countdeal"
RUNNER = r"""
package com.ast.re4decomp;
import java.io.File;
public final class CountRunner {
  public static void main(String[] a) throws Exception {
    int[] ratios = new int[16];  // one per launcher pool entry
    for (int i = 0; i < ratios.length; i++) ratios[i] = 1;
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(new File(a[0]), new File(a[1]),
        Long.parseLong(a[2]), -1, ratios);
    System.out.println("ok=" + r.ok + " message=" + r.message);
  }
}
"""
ALIAS_IDS = {0x2B, 0x2C, 0x36, 0x39, 0x3C}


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
    (WORK / "CountRunner.java").write_text(RUNNER)
    classes = WORK / "classes"
    classes.mkdir(parents=True)
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes),
                        str(APP / "EnemyShuffle.java"), str(APP / "EnemyRooms.java"),
                        str(stub / "Log.java"), str(WORK / "CountRunner.java")],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:3000])
        return None
    return classes


def main():
    table = (APP / "EnemyRooms.java").read_text()
    if "static boolean alias(int room)" not in table:
        print("FAIL: EnemyRooms.java has no alias(int room)")
        return 1
    classes = build()
    if classes is None:
        return 1
    disc = ral.extract()
    ok = True
    seen = set()
    forbidden = set()
    for seed in (1, 42, 777, 31337):
        data = WORK / ("data-%d" % seed)
        data.mkdir(parents=True)
        p = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.CountRunner",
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
            for room in (0x101, 0x104, 0x107, 0x108, 0x200, 0x307, 0x309, 0x310, 0x327):
                for no in range(len(body) // 32):
                    at = no * 32
                    if int.from_bytes(body[at + 0x18:at + 0x1A], "big") != room:
                        continue
                    # A vanilla boss row is not a Phase 2 change; only count newly dealt ids.
                    if body[at + 1] in ALIAS_IDS and body[at + 1] != vanilla[at + 1]:
                        if room in (0x307, 0x309, 0x310, 0x327):
                            forbidden.add(room)
                        else:
                            seen.add(room)
    if not seen:
        print("FAIL: no boss id reached any alias-safe counted room")
        ok = False
    if forbidden:
        print("FAIL: boss id reached single-id-count rooms:", [hex(x) for x in sorted(forbidden)])
        ok = False
    print("RESULT:", "count deal OK" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
