"""Run the real EnemyShuffle swap engine against the real disc, on this phone.

Compiles EnemyShuffle.java with a stub android.util.Log, runs dealRooms() over several
seeds and toggle sets, then checks the written sidecar byte by byte.

    python3 .harness/analysis/run_swap_deal.py [seeds...]
"""
import pathlib
import shutil
import subprocess
import sys

WS = pathlib.Path(".").resolve()
REPO = WS / "CE4-fork"
APP = REPO / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
WORK = WS / ".harness/swapdeal"
sys.dont_write_bytecode = True
sys.path.insert(0, str(REPO / "port/tools"))
import emlist_dump as em  # noqa: E402

DISC = WS / "Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso"
LIST = "etc/emleon00.esl"
LISTS = ["etc/emleon%02d.esl" % i for i in range(8)]
ROOMS = (0x100, 0x101, 0x103, 0x104)
ENTRY = 32

HARNESS = r"""
package com.ast.re4decomp;
import java.io.File;
public final class SwapRunner {
  public static void main(String[] a) throws Exception {
    File data = new File(a[0]), disc = new File(a[1]);
    long seed = Long.parseLong(a[2]);
    int options = Integer.parseInt(a[3]);
    int[] ratios = EnemyShuffle.DEFAULT_RATIOS.clone();
    if (a.length > 4 && !a[4].equals("default")) {
      String[] rs = a[4].split(",");
      for (int i = 0; i < ratios.length && i < rs.length; i++) ratios[i] = Integer.parseInt(rs[i]);
    }
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(data, disc, seed, options,
        EnemyShuffle.NEW_DEFAULT_OPTIONS2, ratios);
    System.out.println("ok=" + r.ok);
    System.out.println("message=" + r.message);
    String pv = EnemyShuffle.preview(disc, seed, options,
        EnemyShuffle.NEW_DEFAULT_OPTIONS2, ratios);
    System.out.println("pool=" + String.join("|", EnemyShuffle.POOL_NAMES));
    System.out.println("plan=" + pv.replace('\n', '|'));
    if (r.ok) {
      byte[] rb = java.nio.file.Files.readAllBytes(
          new File(data, "randomizer/enemies/enemies.txt").toPath());
      System.out.println("previewChars=" + pv.length());
      System.out.println("previewSame=" + pv.equals(
          new String(rb, java.nio.charset.StandardCharsets.UTF_8)));
    }
  }
}
"""
FLAG_SAW = 1 << 28
FLAG_BOMB = 1 << 17


def build():
    stub = WORK / "stub/android/util"
    stub.mkdir(parents=True, exist_ok=True)
    (stub / "Log.java").write_text(
        "package android.util;\npublic final class Log {\n"
        " public static int i(String t,String m){return 0;}\n"
        " public static int i(String t,String m,Throwable x){return 0;}\n"
        " public static int e(String t,String m){return 0;}\n"
        " public static int e(String t,String m,Throwable x){return 0;}\n"
        " public static int w(String t,String m){return 0;}\n"
        " public static int d(String t,String m){return 0;}\n}\n")
    src = WORK / "src"
    src.mkdir(parents=True, exist_ok=True)
    (src / "SwapRunner.java").write_text(HARNESS)
    classes = WORK / "classes"
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    files = [str(APP / "EnemyShuffle.java"), str(APP / "EnemyRooms.java"),
             str(stub / "Log.java"), str(src / "SwapRunner.java")]
    p = subprocess.run(["javac", "-nowarn", "-d", str(classes)] + files,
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


def run(classes, data, disc, seed, options, ratios="default"):
    p = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.SwapRunner",
                        str(data), str(disc), str(seed), str(options), ratios],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr[:2000])
    return {k: v for k, v in (line.split("=", 1) for line in p.stdout.splitlines() if "=" in line)}


def u16(b, at):
    return (b[at] << 8) | b[at + 1]


def check(src, out):
    """Only id/type/flag/hp/set may differ; module count must stay at four."""
    problems = []
    if len(out) != 0x2000:
        return ["written list is %d bytes, expected 8192" % len(out)]
    for no in range(256):
        at = no * ENTRY
        if at + ENTRY > len(src):
            if out[at + 1] != 0:
                problems.append("entry %d invented past the disc's end" % no)
            continue
        for k in range(ENTRY):
            if k in (1, 2, 3, 4, 5, 6, 7, 8, 9):
                continue
            if src[at + k] != out[at + k]:
                problems.append("entry %d changed protected byte %d" % (no, k))
    for room in ROOMS:
        kinds = set()
        for no in range(256):
            at = no * ENTRY
            if u16(out, at + 0x18) != room:
                continue
            ident = out[at + 1]
            if ident:
                kinds.add(ident)
        if room == 0x100:
            kinds.add(0x12)
        if room == 0x101:
            kinds.update((0x15, 0x26))
        if len(kinds) > 4:
            problems.append("room %04x has %d modules" % (room, len(kinds)))
    return problems


BASIC = {0x12, 0x13, 0x1B, 0x1C, 0x1D}
VILLAGE, CASTLE, ISLAND = 1 << 22, 1 << 23, 1 << 24
ARMADURA_LIGHT, ARMADURA_DARK = 1 << 16, 1 << 25
KRAUSER_HUMAN, KRAUSER_MUTANT = 1 << 13, 1 << 26
DYNAMITE, VARIETY = 1 << 8, 1 << 4
BASE = VILLAGE | CASTLE | ISLAND | VARIETY
FAST = ",".join(["2"] * 30)  # 1-in-2 for every pool entry, variants guaranteed to show up


def fields(b, no):
    at = no * ENTRY
    return b[at + 1], b[at + 2], int.from_bytes(b[at + 4:at + 8], "big")


def deal_once(classes, disc, seed, options, label):
    data = WORK / ("fix-%s-%d" % (label, seed))
    if data.exists():
        shutil.rmtree(data)
    data.mkdir(parents=True)
    r = run(classes, data, disc, seed, options, FAST)
    if r.get("ok") != "true":
        return r, None, ["%s seed %d refused: %s" % (label, seed, r.get("message", "?"))]
    return r, (data / "randomizer/enemies" / LIST).read_bytes(), []


def check_fixes(classes, disc, seeds):
    """Three phone-feedback fixes: variant toggles, Mendez gone, weapons kept."""
    problems = []
    src = (disc / LIST).read_bytes()

    r, out, err = deal_once(classes, disc, seeds[0], 0x3FFFFF | (1 << 25) | (1 << 26), "all")
    problems += err
    names = r.get("pool", "").split("|")
    if any("Mendez" in n for n in names):
        problems.append("Mendez is still a pool entry: %s" % names)

    def variant(ident, options, label, seed_list=None):
        found = set()
        for seed in (seed_list if seed_list is not None else seeds):
            _, out, err = deal_once(classes, disc, seed, options, label)
            problems.extend(err)
            if out is None:
                continue
            for no in range(len(out) // ENTRY):
                i, ty, _ = fields(out, no)
                if i == ident:
                    found.add(ty)
        return found

    checks = [
        ("Armadura white/grey", 0x3C, BASE | ARMADURA_LIGHT, {0, 1}, "none"),
        ("Armadura black", 0x3C, BASE | ARMADURA_DARK, {2, 3}, "none"),
        ("Krauser human", 0x39, BASE | KRAUSER_HUMAN, {0, 1}, "none"),
        ("Krauser mutated", 0x39, BASE | KRAUSER_MUTANT, {2}, "none"),
    ]
    for label, ident, options, want, _ in checks:
        found = variant(ident, options, label.split()[0] + label.split()[-1])
        if not found or not found <= want:
            problems.append("%s: types %s, expected only %s" % (label, sorted(found), sorted(want)))
        print(" %-22s types %s" % (label, sorted(found)))
    for label, ident, low, high, bits in [
            ("Armadura both", 0x3C, {0, 1}, {2, 3}, ARMADURA_LIGHT | ARMADURA_DARK),
            ("Krauser both", 0x39, {0, 1}, {2}, KRAUSER_HUMAN | KRAUSER_MUTANT)]:
        found = variant(ident, BASE | bits, "both%02x" % ident, range(1, 21))
        if not (found & low) or not (found & high):
            problems.append("%s did not show both forms: %s" % (label, sorted(found)))
        print(" %-22s types %s" % (label, sorted(found)))

    # Source weapon bits on ordinary Ganados must survive the deal.
    sickle_before = sickle_after = bombs_added = 0
    for seed in seeds:
        for option, extra in [(0, 0), (DYNAMITE, 1)]:
            _, out, err = deal_once(classes, disc, seed, 0x18001 | option, "weapons%d" % extra)
            problems += err
            if out is None:
                continue
            for no in range(min(len(src), len(out)) // ENTRY):
                si, _, sf = fields(src, no)
                oi, _, of = fields(out, no)
                if si in BASIC and (sf >> 27) & 1 and of != sf:  # only rows the deal rewrote
                    sickle_before += 1
                    if oi in BASIC and (of >> 27) & 1:
                        sickle_after += 1
                if extra and si in BASIC and oi in BASIC and not (sf >> 17) & 1 and (of >> 17) & 1:
                    bombs_added += 1
    if sickle_before == 0 or sickle_after == 0:
        problems.append("sickle flags lost: %d/%d kept" % (sickle_after, sickle_before))
    if bombs_added == 0:
        problems.append("Dynamite toggle added no bomb flags")
    print(" weapons: sickle %d/%d kept, bombs added %d" % (sickle_after, sickle_before, bombs_added))
    return problems


def main():
    seeds = [int(s) for s in sys.argv[1:]] or [1, 42, 777, 31337]
    if not DISC.exists():
        print("disc image missing:", DISC)
        return 1
    classes = build()
    if classes is None:
        return 1
    disc = extract()
    # defaults, and every new toggle on: 1|2|4|8|16|32|64|128|256|512|1024 = 2047
    defaults = 1 | 2 | 4 | 16 | 1024 | 2048 | (1 << 21)      # + Verdugo, the old r101 boss
    all_bits = 0x3FFFFF | (1 << 25) | (1 << 26)
    sets = ((defaults, "proven defaults"),
            (all_bits, "every toggle on"),
            ((1 << 19) | (1 << 25) | (1 << 21), "Bella + black Armadura + Verdugo"),
            (1 | 8192 | (1 << 26), "old saw + mutated Krauser"),
            (1 | (1 << 15) | (1 << 16) | (1 << 25), "Gigante + both Armaduras"),
            (1 | 8 | 16 | 32 | 64 | 128 | 256, "Super + flags + variety"))
    src = (disc / LIST).read_bytes()
    ok = True
    for options, label in sets:
        print("=== %s (options 0x%X) ===" % (label, options))
        for seed in seeds:
            data = WORK / ("data-%X-%d" % (options, seed))
            if data.exists():
                shutil.rmtree(data)
            data.mkdir(parents=True)
            r = run(classes, data, disc, seed, options)
            if r.get("ok") != "true":
                print(" seed %-6d REFUSED: %s | %s" % (seed, r.get("message"), r.get("plan", "")))
                ok = False
                continue
            out = (data / "randomizer/enemies" / LIST).read_bytes()
            problems = check(src, out)
            dir_ = data / "randomizer/enemies"
            report = (dir_ / "enemies.txt").read_text()
            silent = (dir_ / "no-sound.txt").read_text()
            marker = (dir_ / "active").is_file()
            if not marker:
                problems.append("no active marker")
            if r.get("previewSame") != "true":
                problems.append("preview did not match the written report")
            pool_lines = [l for l in report.splitlines() if l.startswith('r') and ' dealt ' in l]
            if len(pool_lines) < 4 or not any(l.startswith('r101 ') for l in pool_lines):
                problems.append("room pool report incomplete: %d lines" % len(pool_lines))
            for line in pool_lines:
                massive = [n for n in ("El Gigante",) if n in line]
                if len(massive) > 1:
                    problems.append("two massive bosses in one room")
            if not silent.strip():
                problems.append("no silent-module list")
            print(" seed %-6d: %s" % (seed, "OK" if not problems else "PROBLEMS"))
            if problems:
                ok = False
                for p in problems[:4]:
                    print("    ", p)
            print("   ", " | ".join(line for line in report.splitlines() if ":" in line))
            # determinism
            data2 = WORK / ("repeat-%X-%d" % (options, seed))
            if data2.exists():
                shutil.rmtree(data2)
            data2.mkdir(parents=True)
            run(classes, data2, disc, seed, options)
            same = (data / "randomizer/enemies" / LIST).read_bytes() == \
                   (data2 / "randomizer/enemies" / LIST).read_bytes()
            if not same:
                ok = False
                print("     determinism FAILED")
    print("=== phone-feedback fixes ===")
    fixes = check_fixes(classes, disc, seeds)
    if fixes:
        ok = False
        for p in fixes:
            print("    ", p)
    print("\nRESULT:", "all checks pass" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
