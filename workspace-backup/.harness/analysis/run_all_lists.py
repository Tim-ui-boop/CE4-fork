"""Offline check for the all-room enemy dealer.

Compiles EnemyShuffle.java with the generated room table, extracts all eight story ESL files,
runs dealRooms(), and verifies every sidecar byte-for-byte against the disc.

    python3 .harness/analysis/run_all_lists.py [seeds...]
"""
import os
import pathlib
import re
import shutil
import subprocess
import sys

WS = pathlib.Path(".").resolve()
REPO = WS / "CE4-fork"
APP = REPO / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
WORK = WS / ".harness/alllists"
sys.dont_write_bytecode = True
sys.path.insert(0, str(REPO / "port/tools"))
import emlist_dump as em  # noqa: E402

DISC = WS / "Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso"
# The launcher's defaults include the three basic families; the old harness value 0x18011 did not.
OPTIONS = int(os.environ.get("RE4_OPTIONS", "0x18011"), 0)
OPTIONS2 = int(os.environ.get("RE4_OPTIONS2", "0x1FFCF"), 0)
LISTS = ["etc/emleon%02d.esl" % i for i in range(8)]
ENTRY = 32
ALLOWED_BYTES = {1, 2, 3, 4, 5, 6, 7, 8, 9}
HEAVY_IDS = {0x2B, 0x36, 0x39, 0x3C}  # em39 twice + em36 once exhausted r101's parts pool

HARNESS = r"""
package com.ast.re4decomp;
import java.io.File;
public final class AllListsRunner {
  public static void main(String[] a) throws Exception {
    File data = new File(a[0]), disc = new File(a[1]);
    long seed = Long.parseLong(a[2]);
    int options = Integer.parseInt(a[3]);
    int options2 = Integer.parseInt(a[4]);
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(data, disc, seed, options, options2,
        EnemyShuffle.DEFAULT_RATIOS);
    System.out.println("ok=" + r.ok);
    System.out.println("message=" + r.message);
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
  public static int e(String t, String m, Throwable x) { return 0; }
  public static int w(String t, String m) { return 0; }
  public static int d(String t, String m) { return 0; }
}
""")
    classes = WORK / "classes"
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    (WORK / "AllListsRunner.java").write_text(HARNESS)
    names = ["EnemyShuffle.java", "EnemyRooms.java", "EnemySoundPlanner.java",
             "BriefcaseShuffle.java", "MerchantShuffle.java", "ItemShuffle.java",
             "DoorCatalog.java", "DoorShuffle.java", "DoorParity.java", "WeaponStatsShuffle.java"]
    files = [APP / name for name in names] + [stub / "Log.java", WORK / "AllListsRunner.java"]
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes)] + [str(f) for f in files],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:3000])
        return None
    return classes


def extract():
    root = WORK / "disc/files/etc"
    root.mkdir(parents=True, exist_ok=True)
    for name in LISTS:
        body = next(em.find_list(DISC, pathlib.Path(name).name))[1]
        (root / pathlib.Path(name).name).write_bytes(body)
    return WORK / "disc/files"


def table():
    java = (APP / "EnemyRooms.java").read_text()
    block = re.search(r"static final int\[\] ROOM = \{(.*?)\};", java, re.S).group(1)
    kinds = re.search(r"static final byte\[\] KIND = \{(.*?)\};", java, re.S).group(1)
    driven = re.search(r"static final int\[\]\[\] DRIVEN = \{(.*?)\n  \};", java, re.S).group(1)
    forced_block = re.search(r"static final int\[\]\[\] FORCED = \{(.*?)\n  \};", java, re.S).group(1)
    spawn_block = re.search(r"static final int\[\]\[\] SPAWN = \{(.*?)\n  \};", java, re.S).group(1)
    ids = [int(x, 16) for x in re.findall(r"0x[0-9a-fA-F]+", block)]
    vals = [int(x) for x in re.findall(r"\b[012]\b", kinds)]
    rooms = dict(zip(ids, vals))
    drv = {}
    for nums, room in re.findall(r"\{([^}]*)\}, // r([0-9a-f]{3})", driven):
        drv[int(room, 16)] = {int(x, 16) for x in re.findall(r"0x[0-9a-fA-F]+", nums)}
    forced = {}
    for nums, room in re.findall(r"\{([^}]*)\}, // r([0-9a-f]{3})", forced_block):
        forced[int(room, 16)] = {int(x, 16) for x in re.findall(r"0x[0-9a-fA-F]+", nums)}
    spawn = {}
    for nums, room in re.findall(r"\{([^}]*)\}, // r([0-9a-f]{3})", spawn_block):
        spawn[int(room, 16)] = {int(x, 16) for x in re.findall(r"0x[0-9a-fA-F]+", nums)}
    if forced.get(0x106) != {0x12, 0x29, 0x2A, 0x2E}:
        print("r106 forced modules are wrong:", forced.get(0x106))
        sys.exit(1)
    kept = {r for r, k in rooms.items() if k == 1}
    return kept, drv, forced, spawn


def untouched_rooms():
    return table()[0]


def active_modules(out, room, driven, spawn, forced):
    """Modules the game actually loads: the Java verifier's rule, not every non-zero row."""
    ids = set(forced.get(room, set()))
    for no in range(len(out) // ENTRY):
        at = no * ENTRY
        if int.from_bytes(out[at + 0x18:at + 0x1A], "big") != room or out[at + 1] == 0:
            continue
        if ((out[at] & 1) or ((int.from_bytes(out[at + 4:at + 8], "big") >> 17) & 1)
                or out[at + 3] == 0x25 or no in driven.get(room, set())
                or no in spawn.get(room, set())):
            ids.add(out[at + 1])
    return ids


def active_ids(out, room, driven, spawn, forced):
    """Ids of every row that actually occupies a module in this room (including repeats)."""
    ids = []
    for no in range(len(out) // ENTRY):
        at = no * ENTRY
        if int.from_bytes(out[at + 0x18:at + 0x1A], "big") != room or out[at + 1] == 0:
            continue
        if ((out[at] & 1) or ((int.from_bytes(out[at + 4:at + 8], "big") >> 17) & 1)
                or out[at + 3] == 0x25 or no in driven.get(room, set())
                or no in spawn.get(room, set())):
            ids.append(out[at + 1])
    return ids


def run(classes, data, disc, seed, options):
    p = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.AllListsRunner",
                        str(data), str(disc), str(seed), str(options), str(OPTIONS2)],
                       capture_output=True, text=True)
    return {k: v for k, v in (line.split("=", 1) for line in p.stdout.splitlines() if "=" in line)}


def main():
    seeds = [int(s) for s in sys.argv[1:]] or [1, 42, 777]
    if not DISC.exists():
        print("disc image missing:", DISC)
        return 1
    classes = build()
    if classes is None:
        return 1
    disc = extract()
    kept, driven, forced, spawn = table()
    appearance_changes = 0
    ok = True
    for seed in seeds:
        data = WORK / ("data-%d" % seed)
        if data.exists():
            shutil.rmtree(data)
        data.mkdir(parents=True)
        r = run(classes, data, disc, seed, OPTIONS)
        if r.get("ok") != "true":
            print("seed", seed, "REFUSED:", r.get("message", "?")[:300])
            ok = False
            continue
        changed = 0
        for name in LISTS:
            src = (disc / name).read_bytes()
            out_f = data / "randomizer/enemies" / name
            if not out_f.is_file():
                print("seed", seed, name, "was not written")
                ok = False
                continue
            out = out_f.read_bytes()
            if len(out) != 0x2000:
                print(name, "wrong length", len(out))
                ok = False
            per_room = {}
            for no in range(len(out) // ENTRY):
                at = no * ENTRY
                i = out[at + 1]
                if i == 0:
                    continue
                room = int.from_bytes(out[at + 0x18:at + 0x1A], "big")
                per_room.setdefault(room, set()).add(i)
            for room in set(int.from_bytes(out[no * ENTRY + 0x18:no * ENTRY + 0x1A], "big")
                            for no in range(len(out) // ENTRY) if out[no * ENTRY + 1]):
                ids = active_modules(out, room, driven, spawn, forced)
                if len(ids) > 4:
                    print(seed, name, "room", hex(room), "has", len(ids), "enemy modules",
                          [hex(x) for x in sorted(ids)])
                    ok = False
                units = active_ids(out, room, driven, spawn, forced)
                heavy = [x for x in units if x in HEAVY_IDS]
                # Patch 0259 doubles the parts pool while a dealt list is active; two heavy model
                # families per room are allowed. El Gigante is limited to one UNIT (its in-game
                # size), not to one family, so it may share a room with another heavy id.
                if len(set(heavy)) > 2:
                    print(seed, name, "room", hex(room), "has", len(set(heavy)), "heavy models",
                          [hex(x) for x in set(heavy)])
                    ok = False
                new_gigantes = sum(1 for no in range(len(out) // ENTRY)
                                   if out[no * ENTRY + 1] == 0x2B and src[no * ENTRY + 1] != 0x2B
                                   and int.from_bytes(out[no * ENTRY + 0x18:no * ENTRY + 0x1A],
                                                      "big") == room)
                if new_gigantes > 1:
                    print(seed, name, "room", hex(room), "has", new_gigantes,
                          "dealt El Gigante units")
                    ok = False
            for no in range(min(len(src), len(out)) // ENTRY):
                a, b = src[no * ENTRY:(no + 1) * ENTRY], out[no * ENTRY:(no + 1) * ENTRY]
                room = int.from_bytes(a[0x18:0x1A], "big")
                script_owned = no in driven.get(room, set())
                for i in range(ENTRY):
                    if a[i] == b[i]:
                        continue
                    changed += 1
                    if i not in ALLOWED_BYTES:
                        print(seed, name, "entry", no, "protected byte", i)
                        ok = False
                    if room in kept:
                        print(seed, name, "entry", no, "untouched room", hex(room))
                        ok = False
                    if script_owned and i in (1, 3, 8, 9, 0x18, 0x19):
                        print(seed, name, "entry", no, "script row changed identity", i)
                        ok = False
                    if script_owned and i in (2, 4, 5, 6, 7):
                        appearance_changes += 1
        print("seed %-6d changed=%d sidecars=%d" % (
            seed, changed, len(list((data / "randomizer/enemies").rglob("*.esl")))))
        # determinism
        data2 = WORK / ("repeat-%d" % seed)
        if data2.exists():
            shutil.rmtree(data2)
        data2.mkdir(parents=True)
        run(classes, data2, disc, seed, OPTIONS)
        for name in LISTS:
            fa, fb = data / "randomizer/enemies" / name, data2 / "randomizer/enemies" / name
            if not fa.is_file() or not fb.is_file():
                print("seed", seed, name, "sidecar missing on repeat")
                ok = False
                continue
            if fa.read_bytes() != fb.read_bytes():
                print("seed", seed, name, "NOT deterministic")
                ok = False
    # Same checks with the heavy toggles the phone run had (Krauser, Regen/Iron, Armadura).
    user_options = OPTIONS | (1 << 11) | (1 << 12) | (1 << 13) | (1 << 25) | (1 << 26)
    for seed in seeds:
        data = WORK / ("heavy-%d" % seed)
        if data.exists():
            shutil.rmtree(data)
        data.mkdir(parents=True)
        r = run(classes, data, disc, seed, user_options)
        if r.get("ok") != "true":
            print("heavy seed", seed, "REFUSED:", r.get("message", "?")[:200])
            ok = False
            continue
        for name in LISTS:
            out = (data / "randomizer/enemies" / name).read_bytes()
            for room in set(int.from_bytes(out[no * ENTRY + 0x18:no * ENTRY + 0x1A], "big")
                            for no in range(len(out) // ENTRY) if out[no * ENTRY + 1]):
                ids = active_modules(out, room, driven, spawn, forced)
                units = active_ids(out, room, driven, spawn, forced)
                heavy = [x for x in units if x in HEAVY_IDS]
                src = (disc / name).read_bytes()
                new_gigantes = sum(1 for no in range(len(out) // ENTRY)
                                   if out[no * ENTRY + 1] == 0x2B and src[no * ENTRY + 1] != 0x2B
                                   and int.from_bytes(out[no * ENTRY + 0x18:no * ENTRY + 0x1A],
                                                      "big") == room)
                if len(set(heavy)) > 2 or new_gigantes > 1:
                    print("heavy seed", seed, "room", hex(room), "has", [hex(x) for x in heavy],
                          "dealt gigantes", new_gigantes)
                    ok = False
    # Regression: villagers OFF with the launcher's REAL default ratios. The old no-hit
    # fallback repointed every farm row to the first reserved module (a vanilla villager),
    # so use a distinct-kind check, not just "bytes changed". ratio=1 checks miss this.
    # Reproduce the phone: most toggles ON, villagers OFF, REAL default ratios.
    # Reproduce the phone: most toggles ON, villagers OFF, REAL default ratios.
    village_off = 0x1FFFFFFF & ~(1 << 22)
    village_patterns = {}
    for seed in seeds[:2]:
        data = WORK / ("novillage-%d" % seed)
        if data.exists():
            shutil.rmtree(data)
        data.mkdir(parents=True)
        r = run(classes, data, disc, seed, village_off)
        if r.get("ok") != "true":
            print("village-off seed", seed, "REFUSED:", r.get("message", "?")[:200])
            ok = False
            continue
        farm_ids = []
        for room in (0x100, 0x103):
            for name in LISTS:
                out = data / "randomizer/enemies" / name
                if not out.is_file():
                    continue
                body = out.read_bytes()
                for no in range(len(body) // ENTRY):
                    at = no * ENTRY
                    if body[at + 1] and int.from_bytes(body[at + 0x18:at + 0x1A], "big") == room:
                        farm_ids.append(body[at + 1])
        # The bug: with VILLAGE off the reuse fallback repointed r100 rows to the first reserved
        # module, the vanilla villager 0x12 (22 of 42 farm rows on seed 114808). With the fix only
        # the three script-driven trap rows per room keep that id (6 of 42 total).
        if farm_ids.count(0x12) > len(farm_ids) // 3:
            print("village-off seed", seed, "farm is mostly vanilla villagers:",
                  farm_ids.count(0x12), "of", len(farm_ids))
            ok = False
    print("script-owned appearance changes:", appearance_changes)
    if appearance_changes == 0:
        print("no script-owned row changed look or gear")
        ok = False
    print("RESULT:", "all checks pass" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
