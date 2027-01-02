"""Reproduce the villagers-off bug with REAL default ratios (not ratio=1).

Deals with every pool member enabled except VILLAGE, using EnemyShuffle.DEFAULT_RATIOS,
then prints the ids actually written into r100 and r103, compared with the disc.
"""
import pathlib
import subprocess
import sys

WS = pathlib.Path(".").resolve()
sys.path.insert(0, str(WS / ".harness/analysis"))
sys.dont_write_bytecode = True
import run_all_lists as h  # noqa: E402

ENTRY = 32
VILLAGE = 1 << 22
# Every pool bit except VILLAGE (the bits are declared in EnemyShuffle.java lines 39-43).
ALL_BUT_VILLAGE = 0x1FFFFFFF & ~VILLAGE

RUNNER = r"""
package com.ast.re4decomp;
import java.io.File;
public final class ReproRunner {
  public static void main(String[] a) throws Exception {
    File data = new File(a[0]), disc = new File(a[1]);
    long seed = Long.parseLong(a[2]);
    int options = Integer.parseInt(a[3]);
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(data, disc, seed, options,
        EnemyShuffle.DEFAULT_RATIOS);
    System.out.println("ok=" + r.ok);
    System.out.println("message=" + r.message);
    System.out.println("ratios=" + java.util.Arrays.toString(EnemyShuffle.DEFAULT_RATIOS));
  }
}
"""


def build():
    stub = h.WORK / "stub/android/util"
    stub.mkdir(parents=True, exist_ok=True)
    (stub / "Log.java").write_text("""package android.util;
public final class Log {
  public static int i(String t, String m) { System.out.println("I/"+t+": "+m); return 0; }
  public static int e(String t, String m) { System.out.println("E/"+t+": "+m); return 0; }
  public static int e(String t, String m, Throwable x) { System.out.println("E/"+t+": "+m); return 0; }
  public static int w(String t, String m) { return 0; }
  public static int d(String t, String m) { return 0; }
}
""")
    classes = h.WORK / "repro-classes"
    if classes.exists():
        import shutil
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    (h.WORK / "ReproRunner.java").write_text(RUNNER)
    files = [h.APP / "EnemyShuffle.java", h.APP / "EnemyRooms.java", stub / "Log.java",
             h.WORK / "ReproRunner.java"]
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes)] + [str(f) for f in files],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:3000])
        return None
    return classes


def dump(path, room):
    out = path.read_bytes()
    ids = []
    for no in range(len(out) // ENTRY):
        at = no * ENTRY
        if int.from_bytes(out[at + 0x18:at + 0x1A], "big") != room:
            continue
        if out[at + 1] != 0:
            ids.append((no, hex(out[at + 1])))
    return ids


def main():
    classes = build()
    if classes is None:
        return 1
    disc = h.extract()
    for seed in (1110, 114808):
        data = h.WORK / ("repro-%d" % seed)
        if data.exists():
            import shutil
            shutil.rmtree(data)
        data.mkdir(parents=True)
        p = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.ReproRunner",
                            str(data), str(disc), str(seed), str(ALL_BUT_VILLAGE)],
                           capture_output=True, text=True)
        print("=" * 60)
        print("SEED", seed, "options=0x%X (all but VILLAGE)" % ALL_BUT_VILLAGE)
        for line in p.stdout.splitlines():
            if line.startswith(("ok=", "message=", "ratios=")) or "EnemyShuffle" in line:
                print(line)
        if p.stderr:
            print("STDERR:", p.stderr[:1000])
        for lst in h.LISTS:
            out = data / "randomizer/enemies" / lst
            if not out.is_file():
                print(lst, "NOT WRITTEN")
                continue
            for room in (0x100, 0x103):
                ids = dump(out, room)
                print(lst, "room", hex(room), "dealt ids:", ids)
    return 0


if __name__ == "__main__":
    sys.exit(main())
