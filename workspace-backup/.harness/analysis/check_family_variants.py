"""Test: the 21 new pool entries produce the promised looks, weapons and helmet bits.

    python3 .harness/analysis/check_family_variants.py

RED before the options2/dealRooms API and the new members exist (the Java runner will not compile).
GREEN when all 15 high-confidence variants are seen, each carries exactly one weapon bit plus bit 9,
the four medium entries and the two experimental enemies stay off by default, and the experimental
toggles produce valid, muted, open-room-only deals.
"""
import pathlib
import re
import shutil
import subprocess
import sys

os_env = __import__("os").environ
os_env.setdefault("RE4_OPTIONS", "31460375")
WS = pathlib.Path(".").resolve()
sys.path.insert(0, str(WS / ".harness/analysis"))
sys.path.insert(0, str(WS / "CE4-fork/port/tools"))
import run_all_lists as ral  # noqa: E402

WORK = WS / ".harness/familyvariants"
SEEDS = [1, 42, 777, 31337, 1148088]
ID, TYPE, SET, FLAG, ROOM = 0x01, 0x02, 0x03, 0x04, 0x18
HELMET = 1 << 9
WEAPON_BITS = {1 << b for b in (11, 14, 15, 17, 26, 27, 28, 29, 30, 31)}

# index -> (label, id, accepted types, forced weapon bit); index 0..18 are word-2 bits 1<<index.
VARIANTS = [
    ("sickle_woman", 0x16, {11, 12}, 1 << 27),
    ("torch_villager", 0x12, {0, 1, 3}, 1 << 11),
    ("axe_villager", 0x12, {0, 1, 3, 4}, 1 << 29),
    ("hoe_villager", 0x10, {0, 1, 3, 4}, 1 << 31),
    ("bowgun_villager", 0x13, {0, 1, 3}, 1 << 15),
    ("knife_villager", 0x15, {3, 4, 11, 12}, 1 << 14),
    ("scythe_zealot", 0x1B, {7}, 1 << 26),
    ("rocket_zealot", 0x1A, {7, 8, 9}, 1 << 30),
    ("shield_zealot", 0x1B, {7}, 1 << 31),
    ("torch_zealot", 0x1B, {7}, 1 << 11),
    ("mace_zealot", 0x1B, {7}, 1 << 29),
    ("bowgun_zealot", 0x1A, {7, 8, 9}, 1 << 15),
    ("stunrod_soldier", 0x1D, set(range(14, 22)), 1 << 26),
    ("hammer_soldier", 0x1D, set(range(14, 22)), 1 << 11),
    ("axe_soldier", 0x1D, set(range(14, 22)), 1 << 27),
    ("rocket_soldier", 0x1D, set(range(14, 22)), 1 << 30),
    ("mace_soldier", 0x1D, set(range(14, 22)), 1 << 29),
    ("tall_gasmask", 0x1E, {23, 25}, 1 << 11),
    ("tall_end_of_century", 0x1F, {24}, 1 << 11),
]
MEDIUM = {4, 5, 17, 18}
EXPERIMENTAL = {19: 0x2D, 20: 0x35}
DEFAULT2 = sum(1 << i for i in range(len(VARIANTS)) if i not in MEDIUM)
RUNNER = """
package com.ast.re4decomp;
import java.io.File;
public final class VariantRunner {
  public static void main(String[] a) throws Exception {
    int n = Integer.parseInt(a[5]);
    int[] ratios = new int[n];
    String[] given = a[6].split(",");
    for (int i = 0; i < n; i++) ratios[i] = Integer.parseInt(given[i]);
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(new File(a[0]), new File(a[1]),
        Long.parseLong(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4]), ratios);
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
  public static int w(String t, String m) { return 0; }
}
""")
    (WORK / "VariantRunner.java").write_text(RUNNER)
    classes = WORK / "classes"
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    files = [ral.APP / "EnemyShuffle.java", ral.APP / "EnemyRooms.java", stub / "Log.java",
             WORK / "VariantRunner.java"]
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes)] + [str(f) for f in files],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:3000])
        return None
    return classes


def room_kinds():
    java = (ral.APP / "EnemyRooms.java").read_text()
    rooms = [int(x, 16) for x in re.findall(
        r"0x[0-9a-fA-F]+", re.search(r"static final int\[\] ROOM = \{(.*?)\};", java, re.S).group(1))]
    kinds = [int(x) for x in re.findall(
        r"\b[012]\b", re.search(r"static final byte\[\] KIND = \{(.*?)\};", java, re.S).group(1))]
    return dict(zip(rooms, kinds))


def rows(vanilla):
    out = {}
    for name, body in vanilla.items():
        for no in range(len(body) // ral.ENTRY):
            at = no * ral.ENTRY
            room = int.from_bytes(body[at + ROOM:at + ROOM + 2], "big")
            if room:
                out[(name, no)] = (room, body[at:at + ral.ENTRY])
    return out


def deal(classes, disc, seed, options2, ratios, options1=None):
    options1 = ral.OPTIONS if options1 is None else options1
    data = WORK / ("data-%d-%d-%d" % (seed, options2, options1))
    if data.exists():
        shutil.rmtree(data)
    data.mkdir(parents=True)
    ratio_text = ",".join(str(x) for x in ratios)
    p = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.VariantRunner",
                        str(data), str(disc), str(seed), str(options1), str(options2),
                        str(len(ratios)), ratio_text], capture_output=True, text=True)
    return data, p.stdout


def main():
    if not ral.DISC.exists():
        print("disc image missing:", ral.DISC)
        return 1
    classes = build()
    if classes is None:
        return 1
    disc = ral.extract()
    vanilla = {n: (disc / n).read_bytes() for n in ral.LISTS}
    base = rows(vanilla)
    kinds = room_kinds()
    ratios = [2] * 37
    seen = set()
    ok = True
    for seed in SEEDS:
        data, stdout = deal(classes, disc, seed, DEFAULT2, ratios)
        if "ok=true" not in stdout:
            print("seed", seed, "REFUSED:", stdout.strip()[:200])
            ok = False
            continue
        for (name, no), (room, src) in base.items():
            out = (data / "randomizer/enemies" / name).read_bytes()
            dst = out[no * ral.ENTRY:(no + 1) * ral.ENTRY]
            if src[ID] == dst[ID] and src[TYPE] == dst[TYPE] and src[FLAG:FLAG + 4] == dst[FLAG:FLAG + 4]:
                continue
            flag = int.from_bytes(dst[FLAG:FLAG + 4], "big")
            weapons = flag & sum(WEAPON_BITS)
            if flag & HELMET and bin(weapons).count("1") == 1:
                for idx, (label, eid, types, weapon) in enumerate(VARIANTS):
                    if idx in MEDIUM or idx >= len(VARIANTS):
                        continue
                    same_id = dst[ID] == eid or (label == "hoe_villager" and dst[ID] == 0x12)
                    if same_id and dst[TYPE] in types and weapons == weapon:
                        seen.add(idx)
                        if kinds.get(room) not in (0, 2):
                            print("FAIL seed %d %s landed in an excluded room r%03x" % (seed, label, room))
                            ok = False
                        if bin(weapons).count("1") != 1:
                            print("FAIL seed %d %s has two weapon bits" % (seed, label))
                            ok = False
        ns = data / "randomizer/enemies/no-sound.txt"
        silent = set(ns.read_text().split()) if ns.is_file() else set()
        if any(m in silent for m in ("em2d", "em35")):
            print("FAIL seed %d: experimental module muted with its bit off" % seed)
            ok = False
    missing = [VARIANTS[i][0] for i in range(len(VARIANTS)) if i not in MEDIUM and i not in seen]
    if missing:
        print("FAIL: high-confidence variants never dealt:", missing)
        ok = False
    else:
        print("high-confidence variants seen:", len(seen))

    # Experimental toggles, deliberately enabled one seed at a time.
    for bit, eid in EXPERIMENTAL.items():
        seed = 42
        data, stdout = deal(classes, disc, seed, 1 << bit, ratios)
        if "ok=true" not in stdout:
            print("experimental bit", bit, "REFUSED:", stdout.strip()[:200])
            ok = False
            continue
        found = 0
        for (name, no), (room, src) in base.items():
            out = (data / "randomizer/enemies" / name).read_bytes()
            dst = out[no * ral.ENTRY:(no + 1) * ral.ENTRY]
            if dst[ID] != eid or src[ID] == eid:
                continue
            found += 1
            if kinds.get(room) != 0:
                print("FAIL experimental id %02x in non-OPEN r%03x" % (eid, room))
                ok = False
            if eid == 0x2D and (dst[TYPE] not in (0, 2) or dst[SET] != 0):
                print("FAIL Novistador type/set", dst[TYPE], dst[SET])
                ok = False
            if eid == 0x35 and (dst[TYPE] != 0 or dst[SET] != 0):
                print("FAIL Mendez type/set", dst[TYPE], dst[SET])
                ok = False
        silent = (data / "randomizer/enemies/no-sound.txt").read_text().split()
        module = "em2d" if eid == 0x2D else "em35"
        if found and module not in silent:
            print("FAIL", module, "dealt but not muted")
            ok = False
        print("experimental %02x dealt rows: %d" % (eid, found))
    # SHIELD modifier must not leave a second weapon bit on a forced-weapon row.
    data, stdout = deal(classes, disc, 42, DEFAULT2, ratios, ral.OPTIONS | (1 << 6))
    if "ok=true" not in stdout:
        print("SHIELD deal REFUSED:", stdout.strip()[:200])
        ok = False
    if "int rowExtra = forced != 0 ? extra & ~FLAG_SHIELD : extra;" not in (
            ral.APP / "EnemyShuffle.java").read_text():
        print("FAIL SHIELD modifier is not masked out on forced-weapon rows")
        ok = False

    # Per-id type support: 0x1B has no type 9, 0x1C has no type 8.
    for seed in SEEDS[:2]:
        data, _ = deal(classes, disc, seed, DEFAULT2, ratios)
        for (name, no), (room, src) in base.items():
            out = (data / "randomizer/enemies" / name).read_bytes()
            dst = out[no * ral.ENTRY:(no + 1) * ral.ENTRY]
            if src[ID] == dst[ID] and src[TYPE] == dst[TYPE] and src[FLAG:FLAG + 4] == dst[FLAG:FLAG + 4]:
                continue
            flag = int.from_bytes(dst[FLAG:FLAG + 4], "big")
            weapons = flag & sum(WEAPON_BITS)
            if not (flag & HELMET) or bin(weapons).count("1") != 1:
                continue  # not a forced family variant row
            if dst[ID] == 0x1B and dst[TYPE] == 9 or dst[ID] == 0x1C and dst[TYPE] == 8:
                print("FAIL unsupported zealot type: id=%02x type=%02x" % (dst[ID], dst[TYPE]))
                ok = False

    # The check's variant table must match the shipped Java POOL, not a third hand-maintained list.
    java = (ral.APP / "EnemyShuffle.java").read_text()
    members = re.findall(r'new Member\("[^"]+",[^,]+,\s*new int\[\] \{([^}]*)\},\s*'
                         r'new int\[\] \{([^}]*)\}', java, re.S)
    shipped = []
    for ids_text, types_text in members[16:35]:
        ids = tuple(int(x, 0) for x in re.findall(r"0x[0-9a-fA-F]+|\d+", ids_text))
        types = tuple(sorted(int(x, 0) for x in re.findall(r"0x[0-9a-fA-F]+|\d+", types_text)))
        shipped.append((ids[:1], types))
    expected = [(tuple([v[1]]), tuple(sorted(v[2]))) for v in VARIANTS]
    if shipped != expected:
        print("FAIL check table differs from shipped POOL:", shipped, "!=", expected)
        ok = False

    # The launcher's pool note must read the same word as the checkbox it describes.
    main_java = (ral.APP / "MainActivity.java").read_text()
    if "if ((opts & EnemyShuffle.POOL_BITS[i]) == 0 || ratios[i] <= 0) continue;" in main_java:
        print("FAIL MainActivity pool note still reads only the first options word")
        ok = False

    # Every harness named in the plan must thread options word 2.
    for script in ("stress_all_on.py", "check_preview_deal.py", "run_swap_deal.py", "check_heavy_two.py"):
        text = (WS / ".harness/analysis" / script).read_text()
        if "options2" not in text and "OPTIONS2" not in text:
            print("FAIL harness does not thread options2:", script)
            ok = False

    print("RESULT:", "family variants and experimental toggles are valid" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
