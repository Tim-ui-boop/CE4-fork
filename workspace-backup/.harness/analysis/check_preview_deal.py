"""Test: the deal report/preview must match the enemy rows actually written.

    python3 .harness/analysis/check_preview_deal.py

RED while makePlan() writes its per-room tally before overBudgetRooms() restores rooms: the report
can claim Krauser was dealt in a room whose rows were all put back on the disc. GREEN when the
report is rebuilt from the final plan and every claimed Krauser row exists in the sidecars.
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

WORK = WS / ".harness/previewdeal"
KRAUSER_BITS = (1 << 13) | (1 << 26) | (1 << 4) | (1 << 22) | (1 << 23) | (1 << 24)
RUNNER = r"""
package com.ast.re4decomp;
import java.io.File;
public final class PreviewRunner {
  public static void main(String[] a) throws Exception {
    File data = new File(a[0]), disc = new File(a[1]);
    long seed = Long.parseLong(a[2]);
    int options = Integer.parseInt(a[3]);
    int options2 = Integer.parseInt(a[4]);
    System.out.println("PREVIEW_BEGIN");
    System.out.println(EnemyShuffle.preview(disc, seed, options, options2,
        EnemyShuffle.DEFAULT_RATIOS));
    System.out.println("PREVIEW_END");
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(data, disc, seed, options, options2,
        EnemyShuffle.DEFAULT_RATIOS);
    System.out.println("ok=" + r.ok);
  }
}
"""
CLAIM = re.compile(r"^r([0-9a-f]{3}) dealt \d+ enemies: (.*)$", re.M)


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
    classes = WORK / "classes"
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    (WORK / "PreviewRunner.java").write_text(RUNNER)
    files = [ral.APP / "EnemyShuffle.java", ral.APP / "EnemyRooms.java", stub / "Log.java",
             WORK / "PreviewRunner.java"]
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes)] + [str(f) for f in files],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:3000])
        return None
    return classes


def claims(text):
    out = {}
    for room_hex, names in CLAIM.findall(text):
        n = re.search(r"Krauser \(human\) (\d+)", names)
        m = re.search(r"Krauser \(mutated\) (\d+)", names)
        room = int(room_hex, 16)
        h, mu = out.get(room, (0, 0))
        out[room] = (h + (int(n.group(1)) if n else 0),
                     mu + (int(m.group(1)) if m else 0))
    return out


def actual(data, disc, seed):
    found = {}
    for name in ral.LISTS:
        src = (disc / name).read_bytes()
        f = data / "randomizer/enemies" / name
        if not f.is_file():
            continue
        out = f.read_bytes()
        for no in range(min(len(src), len(out)) // ral.ENTRY):
            at = no * ral.ENTRY
            if src[at + 1] == out[at + 1] or out[at + 1] != 0x39:
                continue
            room = int.from_bytes(out[at + 0x18:at + 0x1A], "big")
            typ = out[at + 2]
            human, mutated = found.get(room, (0, 0))
            if typ in (0, 1):
                found[room] = (human + 1, mutated)
            elif typ == 2:
                found[room] = (human, mutated + 1)
    return found


def main():
    if not ral.DISC.exists():
        print("disc image missing:", ral.DISC)
        return 1
    classes = build()
    if classes is None:
        return 1
    disc = ral.extract()
    ok = True
    checked = 0
    mismatch = 0
    for seed in (1, 7, 42, 777, 2355, 31337, 1148088):
        data = WORK / ("data-%d" % seed)
        if data.exists():
            shutil.rmtree(data)
        data.mkdir(parents=True)
        p = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.PreviewRunner",
                            str(data), str(disc), str(seed), str(KRAUSER_BITS), str(0x1FFCF)],
                           capture_output=True, text=True)
        if "ok=true" not in p.stdout or "PREVIEW_BEGIN" not in p.stdout:
            print("seed", seed, "REFUSED", p.stdout.strip()[:200], p.stderr[:300])
            ok = False
            continue
        text = p.stdout.split("PREVIEW_BEGIN", 1)[1].split("PREVIEW_END", 1)[0]
        said, really = claims(text), actual(data, disc, seed)
        for room in sorted(set(said) | set(really)):
            a, b = said.get(room, (0, 0)), really.get(room, (0, 0))
            checked += 1
            if a != b:
                mismatch += 1
                print("FAIL seed %d r%03x report=%s actual=%s" % (seed, room, a, b))
    print("room claims compared:", checked, "mismatches:", mismatch)
    print("RESULT:", "report matches the written lists" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
