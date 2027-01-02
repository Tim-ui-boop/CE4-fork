#!/usr/bin/env python3
"""Offline verification for True Randomizer Stage 2 (Briefcase + Merchant)."""
import os
import shutil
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
import java.util.*;
public class Stage2Harness {
  public static void main(String[] args) throws Exception {
    // 1. Stress-test BriefcaseShuffle across 100 seeds x 5 case modes
    Set<Integer> weaponsSeen = new HashSet<>();
    for (int mode = 0; mode <= 4; mode++) {
      for (long seed = 1; seed <= 100; seed++) {
        BriefcaseShuffle.Options o = new BriefcaseShuffle.Options();
        o.caseMode = mode;
        o.twoWeapons = (seed % 2 == 0);
        BriefcaseShuffle.Deal d = BriefcaseShuffle.generate(seed, o);
        if (d.caseId < 0x7C || d.caseId > 0x7F) {
          throw new AssertionError("bad caseId " + d.caseId);
        }
        if (!BriefcaseShuffle.fitsInCase(d.caseId, d.items)) {
          throw new AssertionError("loadout did not fit case seed=" + seed + " mode=" + mode);
        }
        if (d.items.isEmpty()) throw new AssertionError("empty briefcase");
        weaponsSeen.add(d.items.get(0).id);
      }
    }
    if (weaponsSeen.size() < 10) {
      throw new AssertionError("too few distinct starting weapons: " + weaponsSeen.size());
    }
    System.out.println("[OK] BriefcaseShuffle: 500 deals grid-packed, " + weaponsSeen.size() + " distinct weapons");

    // 2. Stress-test MerchantShuffle across 50 seeds
    Set<Integer> stockSeen = new HashSet<>();
    for (long seed = 1; seed <= 50; seed++) {
      MerchantShuffle.Options mo = new MerchantShuffle.Options();
      MerchantShuffle.Deal md = MerchantShuffle.generate(seed, mo);
      Set<Integer> uniq = new HashSet<>();
      for (MerchantShuffle.StockItem s : md.extraStock) {
        if (!uniq.add(s.id)) throw new AssertionError("duplicate stock id " + s.id);
        stockSeen.add(s.id);
      }
      if (md.extraStock.size() != 8) throw new AssertionError("expected 8 bonus stock items");
    }
    System.out.println("[OK] MerchantShuffle: 50 deals unique, " + stockSeen.size() + " distinct shop items");

    // 3. End-to-end EnemyShuffle.dealRooms writes briefcase + merchant into config.txt & seedlog.txt
    File outRoot = new File(args[0]);
    File disc = new File(args[1]);
    EnemyShuffle.PcSettings pc = EnemyShuffle.PcSettings.presetNormal();
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(
        outRoot, disc, 4242L,
        EnemyShuffle.DEFAULT_OPTIONS,
        EnemyShuffle.NEW_DEFAULT_OPTIONS2,
        EnemyShuffle.DEFAULT_RATIOS,
        pc);
    if (!r.ok) throw new AssertionError("dealRooms failed: " + r.message);
    System.out.println("[OK] End-to-end Stage 2 deal succeeded");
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


def main():
    work = os.path.join(SCRATCH, "true_stage2_test")
    if os.path.exists(work):
        shutil.rmtree(work)
    os.makedirs(work)
    src_dir = os.path.join(work, "src")
    cls_dir = os.path.join(work, "cls")
    os.makedirs(os.path.join(src_dir, "android/util"))
    os.makedirs(os.path.join(src_dir, "com/ast/re4decomp"))
    os.makedirs(cls_dir)
    open(os.path.join(src_dir, "android/util/Log.java"), "w").write(LOG_STUB)
    for fn in ("EnemyRooms.java", "EnemyShuffle.java", "BriefcaseShuffle.java", "MerchantShuffle.java"):
        shutil.copy(os.path.join(JAVA_SRC, fn), os.path.join(src_dir, "com/ast/re4decomp/"))
    open(os.path.join(src_dir, "com/ast/re4decomp/Stage2Harness.java"), "w").write(HARNESS_JAVA)

    subprocess.run(
        [
            "javac", "-d", cls_dir,
            os.path.join(src_dir, "android/util/Log.java"),
            os.path.join(src_dir, "com/ast/re4decomp/EnemyRooms.java"),
            os.path.join(src_dir, "com/ast/re4decomp/BriefcaseShuffle.java"),
            os.path.join(src_dir, "com/ast/re4decomp/MerchantShuffle.java"),
            os.path.join(src_dir, "com/ast/re4decomp/EnemyShuffle.java"),
            os.path.join(src_dir, "com/ast/re4decomp/Stage2Harness.java"),
        ],
        check=True,
    )
    out_root = os.path.join(work, "out")
    os.makedirs(out_root)
    disc = str(ral.extract())
    subprocess.run(["java", "-cp", cls_dir, "com.ast.re4decomp.Stage2Harness", out_root, disc], check=True)
    cfg = open(os.path.join(out_root, "randomizer/config.txt")).read()
    slog = open(os.path.join(out_root, "randomizer/seedlog.txt")).read()
    for must in ("briefcase=1", "briefcase_case=", "briefcase_item_0=", "merchant=1", "merchant_price_min=50", "merchant_stock_0="):
        assert must in cfg, f"missing {must} in config.txt:\n{cfg}"
    assert "=== Starting Briefcase Loadout ===" in slog and "=== Merchant Randomizer ===" in slog, slog
    print("[OK] config.txt & seedlog.txt verified for Stage 2")
    print("ALL STAGE 2 CHECKS PASSED")


if __name__ == "__main__":
    main()
