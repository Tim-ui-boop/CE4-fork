#!/usr/bin/env python3
"""Offline verification for True Randomizer Stage 1."""
import os
import shutil
import struct
import subprocess
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import run_all_lists as ral

ROOT = os.path.abspath(".")
REPO = os.path.join(ROOT, "CE4-fork")
JAVA_SRC = os.path.join(REPO, "port/android-decomp/app/src/main/java/com/ast/re4decomp")
SCRATCH = os.environ.get("HARNESS_SCRATCH", tempfile.gettempdir())

HARNESS_JAVA = r'''
package com.ast.re4decomp;
import java.io.File;
public class Stage1Harness {
  public static void main(String[] args) throws Exception {
    File outRoot = new File(args[0]);
    File disc = new File(args[1]);
    long seed = Long.parseLong(args[2]);
    String mode = args[3];
    EnemyShuffle.PcSettings pc;
    if ("hard".equals(mode)) {
      pc = EnemyShuffle.PcSettings.presetHard();
    } else if ("highpct".equals(mode)) {
      pc = EnemyShuffle.PcSettings.presetDefault();
      pc.helmetPct = 50;
      pc.plagaPct = 50;
      pc.shieldPct = 50;
    } else {
      pc = EnemyShuffle.PcSettings.presetDefault();
    }
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(
        outRoot, disc, seed,
        EnemyShuffle.DEFAULT_OPTIONS,
        EnemyShuffle.NEW_DEFAULT_OPTIONS2,
        EnemyShuffle.DEFAULT_RATIOS,
        pc);
    if (!r.ok) {
      System.err.println("DEAL_FAIL: " + r.message);
      System.exit(2);
    }
    if ("clear".equals(mode)) {
      EnemyShuffle.clear(outRoot);
    }
    System.out.println("DEAL_OK: " + r.message);
  }
}
'''

LOG_STUB = r'''
package android.util;
public class Log {
  public static int i(String t, String m) { return 0; }
  public static int w(String t, String m) { return 0; }
  public static int e(String t, String m) { return 0; }
}
'''


def read_esl_entries(path):
    data = open(path, "rb").read()
    rows = []
    for no in range(len(data) // 32):
        off = no * 32
        be = data[off]
        eid = data[off + 1]
        etype = data[off + 2]
        eset = data[off + 3]
        flag = struct.unpack(">I", data[off + 4 : off + 8])[0]
        hp = struct.unpack(">H", data[off + 8 : off + 10])[0]
        room = struct.unpack(">H", data[off + 24 : off + 26])[0]
        rows.append((no, be, eid, etype, eset, flag, hp, room))
    return rows


def main():
    work = os.path.join(SCRATCH, "true_stage1_test")
    if os.path.exists(work):
        shutil.rmtree(work)
    os.makedirs(work)

    # 1. Compile EnemyShuffle + EnemyRooms + Stage1Harness
    src_dir = os.path.join(work, "src")
    cls_dir = os.path.join(work, "cls")
    os.makedirs(os.path.join(src_dir, "android/util"))
    os.makedirs(os.path.join(src_dir, "com/ast/re4decomp"))
    os.makedirs(cls_dir)
    open(os.path.join(src_dir, "android/util/Log.java"), "w").write(LOG_STUB)
    shutil.copy(os.path.join(JAVA_SRC, "EnemyRooms.java"), os.path.join(src_dir, "com/ast/re4decomp/"))
    shutil.copy(os.path.join(JAVA_SRC, "EnemyShuffle.java"), os.path.join(src_dir, "com/ast/re4decomp/"))
    open(os.path.join(src_dir, "com/ast/re4decomp/Stage1Harness.java"), "w").write(HARNESS_JAVA)

    subprocess.run(
        [
            "javac",
            "-d",
            cls_dir,
            os.path.join(src_dir, "android/util/Log.java"),
            os.path.join(src_dir, "com/ast/re4decomp/EnemyRooms.java"),
            os.path.join(src_dir, "com/ast/re4decomp/EnemyShuffle.java"),
            os.path.join(src_dir, "com/ast/re4decomp/Stage1Harness.java"),
        ],
        check=True,
    )
    print("[OK] javac Stage1Harness")

    DISC_FILES = str(ral.extract())

    # 2. Run Hard preset: verify config.txt, seedlog.txt, progressive HP, safeCabin
    hard_out = os.path.join(work, "hard_out")
    os.makedirs(hard_out)
    subprocess.run(
        ["java", "-cp", cls_dir, "com.ast.re4decomp.Stage1Harness", hard_out, DISC_FILES, "1337", "hard"],
        check=True,
    )
    cfg = open(os.path.join(hard_out, "randomizer/config.txt")).read()
    slog = open(os.path.join(hard_out, "randomizer/seedlog.txt")).read()
    assert "seed=1337" in cfg and "preset=hard" in cfg and "progressive_hp_pct=40" in cfg, cfg
    assert "Safe Cabin (r11c): ON" in slog, slog
    print("[OK] config.txt & seedlog.txt written")

    stage_hps = {1: [], 2: [], 3: []}
    cabin_bad = []
    for i in range(8):
        p = os.path.join(hard_out, f"randomizer/enemies/etc/emleon0{i}.esl")
        if not os.path.exists(p):
            continue
        for no, be, eid, etype, eset, flag, hp, room in read_esl_entries(p):
            if eid == 0 or hp == 0:
                continue
            st = (room >> 8) & 0xFF
            if st in stage_hps and eid in (0x12, 0x13, 0x1A, 0x1B, 0x1C, 0x1D):
                stage_hps[st].append(hp)
            if room == 0x11C and 0xC9 <= no <= 0xD1:
                if eid in (0x2B, 0x36, 0x15, 0x16) or (flag & 0x10000000):
                    cabin_bad.append((no, hex(eid), hex(flag)))
    assert not cabin_bad, f"safeCabin violated in r11c: {cabin_bad}"
    avg1 = sum(stage_hps[1]) / max(1, len(stage_hps[1]))
    avg2 = sum(stage_hps[2]) / max(1, len(stage_hps[2]))
    avg3 = sum(stage_hps[3]) / max(1, len(stage_hps[3]))
    distinct_hp = len(set(stage_hps[1]))
    print(f"[OK] Progressive HP avg: st1={avg1:.1f}, st2={avg2:.1f}, st3={avg3:.1f} (st1 distinct={distinct_hp})")
    assert distinct_hp >= 5, f"HP did not vary enough: {distinct_hp}"
    assert avg2 > avg1 and avg3 > avg2, f"Progressive HP did not scale: {avg1}, {avg2}, {avg3}"

    # 3. Verify helmet-over-plaga priority at high percentages
    hpct_out = os.path.join(work, "hpct_out")
    os.makedirs(hpct_out)
    subprocess.run(
        ["java", "-cp", cls_dir, "com.ast.re4decomp.Stage1Harness", hpct_out, DISC_FILES, "2026", "highpct"],
        check=True,
    )
    both = 0
    helmets = 0
    plagas = 0
    for i in range(8):
        p = os.path.join(hpct_out, f"randomizer/enemies/etc/emleon0{i}.esl")
        if not os.path.exists(p):
            continue
        for no, be, eid, etype, eset, flag, hp, room in read_esl_entries(p):
            if eid == 0:
                continue
            h = (flag & 0x00000200) != 0
            pl = (flag & 0x00040000) != 0
            if h:
                helmets += 1
            if pl:
                plagas += 1
            if h and pl:
                both += 1
    print(f"[OK] Helmet/Plaga priority: helmets={helmets}, plagas={plagas}, both={both}")
    assert helmets > 20 and plagas > 20, "expected both helmets and plagas at 50%"

    # 4. Verify clear() removes config.txt and seedlog.txt
    clr_out = os.path.join(work, "clr_out")
    os.makedirs(clr_out)
    subprocess.run(
        ["java", "-cp", cls_dir, "com.ast.re4decomp.Stage1Harness", clr_out, DISC_FILES, "77", "clear"],
        check=True,
    )
    assert not os.path.exists(os.path.join(clr_out, "randomizer/config.txt"))
    assert not os.path.exists(os.path.join(clr_out, "randomizer/seedlog.txt"))
    print("[OK] clear() removes config.txt & seedlog.txt")
    print("ALL STAGE 1 CHECKS PASSED")


if __name__ == "__main__":
    main()
