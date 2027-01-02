"""Test: special story fields survive every deal, ordinary script rows still vary.

    python3 .harness/analysis/check_special_fields.py

RED while appearanceOnly() rewrites a special TYPE.
GREEN when a row whose disc TYPE is outside variantTypes(id) is byte-exact in every room, the nine
ordinary cabin attackers may receive a full deal, and their vanilla SET is preserved.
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

WORK = WS / ".harness/specialfields"
ENTRY = ral.ENTRY
TYPE, ID, SET, FLAG, ROOM = 0x02, 0x01, 0x03, 0x04, 0x18
CABIN_STORY = 0xC8
CABIN_ATTACKERS = list(range(0xC9, 0xD2))
SEEDS = [1, 42, 777, 31337, 1148088]

REFLECT = r"""
package com.ast.re4decomp;
import java.lang.reflect.Method;
public final class SpecialRunner {
  public static void main(String[] a) throws Exception {
    Method m = EnemyShuffle.class.getDeclaredMethod("variantTypes", int.class);
    m.setAccessible(true);
    for (String s : a) {
      int[] t = (int[]) m.invoke(null, Integer.parseInt(s));
      StringBuilder b = new StringBuilder();
      for (int x : t) b.append(x).append(',');
      System.out.println(s + "=" + b);
    }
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
    classes = WORK / "classes"
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    (WORK / "AllListsRunner.java").write_text(ral.HARNESS)
    (WORK / "SpecialRunner.java").write_text(REFLECT)
    files = [ral.APP / "EnemyShuffle.java", ral.APP / "EnemyRooms.java", stub / "Log.java",
             WORK / "AllListsRunner.java", WORK / "SpecialRunner.java"]
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes)] + [str(f) for f in files],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:3000])
        return None
    return classes


def variants(classes, ids):
    args = ["java", "-cp", str(classes), "com.ast.re4decomp.SpecialRunner"] + [str(i) for i in ids]
    p = subprocess.run(args, capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:2000])
        sys.exit(1)
    out = {}
    for line in p.stdout.splitlines():
        if "=" in line:
            k, v = line.split("=", 1)
            out[int(k)] = {int(x) for x in v.split(",") if x}
    return out


def row_bytes(body, no):
    return body[no * ENTRY:(no + 1) * ENTRY]


def row_room(row):
    return int.from_bytes(row[ROOM:ROOM + 2], "big")


def main():
    if not ral.DISC.exists():
        print("disc image missing:", ral.DISC)
        return 1
    classes = build()
    if classes is None:
        return 1
    disc = ral.extract()
    vanilla = {name: (disc / name).read_bytes() for name in ral.LISTS}
    ids = sorted({row[ID] for body in vanilla.values()
                  for row in (body[i * ENTRY:(i + 1) * ENTRY] for i in range(len(body) // ENTRY))
                  if row[ID]})
    allowed = variants(classes, ids)
    untouched = ral.untouched_rooms()
    _, driven, _, _ = ral.table()
    ok = True
    special_rows = set()
    cabin_varied = set()
    exact_seeds = 0
    failures = []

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
        exact_seeds += 1
        for name in ral.LISTS:
            src, out_f = vanilla[name], data / "randomizer/enemies" / name
            if not out_f.is_file():
                print("seed", seed, name, "was not written")
                ok = False
                continue
            out = out_f.read_bytes()
            for no in range(min(len(src), len(out)) // ENTRY):
                a, b = row_bytes(src, no), row_bytes(out, no)
                if not a[ID]:
                    continue
                room = row_room(a)
                types = allowed.get(a[ID], set())
                special = a[TYPE] not in types
                if special and no in driven.get(room, set()):
                    special_rows.add((room, no))
                    changed = [i for i in range(ENTRY)
                               if a[i] != b[i] and i != TYPE and not FLAG <= i < FLAG + 4]
                    if room not in untouched and changed:
                        failures.append("seed %d %s row 0x%02x r%03x special type 0x%02x "
                                        "changed bytes %s" % (seed, name, no, room, a[TYPE], changed))
                        ok = False
                    if room not in untouched and a[TYPE] != b[TYPE]:
                        failures.append("seed %d %s row 0x%02x r%03x special type 0x%02x "
                                        "was overwritten" % (seed, name, no, room, a[TYPE]))
                        ok = False
                if room != 0x11C or no not in CABIN_ATTACKERS:
                    continue
                # The attackers are now SPAWN and may change identity, but their set must stay.
                if a[SET] != b[SET]:
                    print("FAIL seed %d cabin attacker 0x%02x changed set" % (seed, no))
                    ok = False
                if a[ID] != b[ID] or a[TYPE] != b[TYPE] or a[FLAG:FLAG + 4] != b[FLAG:FLAG + 4]:
                    cabin_varied.add(no)

        # Luis's story actor must be byte-exact in every seed.
        for name in ral.LISTS:
            src = vanilla[name]
            for no in range(len(src) // ENTRY):
                a = row_bytes(src, no)
                if row_room(a) == 0x11C and no == CABIN_STORY:
                    b = row_bytes((data / "randomizer/enemies" / name).read_bytes(), no)
                    if a != b:
                        print("FAIL seed %d Luis row 0xC8 changed" % seed)
                        ok = False

    for line in failures[:20]:
        print("FAIL", line)
    if len(failures) > 20:
        print("... and", len(failures) - 20, "more special-row failures")
    if exact_seeds == 0:
        print("FAIL: no seed produced a deal")
        ok = False
    if not cabin_varied:
        print("FAIL: none of the nine cabin attackers ever changed type/flag")
        ok = False
    print("special-type rows protected across rooms:", len(special_rows))
    print("cabin attackers that varied:", len(cabin_varied))
    print("RESULT:", "all special-field checks pass" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
