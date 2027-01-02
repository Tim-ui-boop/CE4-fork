"""Behavioural test for the new PC-parity loot/briefcase options.

Compiles BriefcaseShuffle (and its deps) with a tiny Log stub plus a test main, then checks:
  * second-gun frequency tracks the 0/15/30/45/60/75% chance ramp
  * the spare-slot fill follows the grenade/healing ratio
  * the same seed always produces the same loadout (determinism)
  * every loadout still packs into its rolled case

  python3 .harness/analysis/check_loot_options.py
"""
import pathlib
import shutil
import subprocess
import sys

ROOT = pathlib.Path(".")
APP = ROOT / "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp"
OUT = ROOT / ".harness/lootjavac"

TEST = """
package com.ast.re4decomp;

public final class LootHarness {
  static String run(int chance) {
    int second = 0, nade = 0, herb = 0, total = 400;
    for (int s = 1; s <= total; s++) {
      BriefcaseShuffle.Options o = new BriefcaseShuffle.Options();
      o.weaponChance = chance;
      o.twoWeapons = true;
      BriefcaseShuffle.Deal d = BriefcaseShuffle.generate(s, o);
      if (!BriefcaseShuffle.fitsInCase(d.caseId, d.items)) throw new RuntimeException("no fit seed " + s);
      if (d.secondGun) second++;
      else {
        if ("Hand Grenade".equals(d.fillName)) nade++;
        if ("Green Herb".equals(d.fillName)) herb++;
      }
      BriefcaseShuffle.Deal again = BriefcaseShuffle.generate(s, o);
      if (!again.fillName.equals(d.fillName) || again.secondGun != d.secondGun)
        throw new RuntimeException("not deterministic seed " + s);
    }
    return second + " " + nade + " " + herb + " " + total;
  }

  static String ratio(int r) {
    int nade = 0, herb = 0, total = 400;
    for (int s = 1; s <= total; s++) {
      BriefcaseShuffle.Options o = new BriefcaseShuffle.Options();
      o.weaponChance = 0;          // force the fill slot every time
      o.ghRatio = r;
      BriefcaseShuffle.Deal d = BriefcaseShuffle.generate(s, o);
      if ("Hand Grenade".equals(d.fillName)) nade++;
      else if ("Green Herb".equals(d.fillName)) herb++;
    }
    return nade + " " + herb + " " + total;
  }

  public static void main(String[] a) {
    for (int c = 0; c <= 5; c++) System.out.println("CHANCE " + c + " " + run(c));
    for (int r = 0; r <= 5; r++) System.out.println("RATIO " + r + " " + ratio(r));
    merchant();
    configEmission();
  }

  static void configEmission() {
    MerchantShuffle.Options o = new MerchantShuffle.Options();
    o.shuffleStock = true;
    o.replaceStock = true;
    MerchantShuffle.Deal d = MerchantShuffle.generate(5L, o);
    StringBuilder c = new StringBuilder();
    MerchantShuffle.appendConfig(c, d);
    String cfg = c.toString();
    int stockKeys = d.roomStock.size();
    boolean replace = cfg.contains("merchant_replace_stock=1");
    boolean repKeys = cfg.contains("merchant_rep_");
    ItemShuffle.Options io = new ItemShuffle.Options();
    ItemShuffle.Deal id = ItemShuffle.generate(5L, io, null);
    StringBuilder ic = new StringBuilder();
    ItemShuffle.appendConfig(ic, id);
    String icfg = ic.toString();
    boolean ammoCaps = icfg.contains("items_max_ammo_4=40") && icfg.contains("items_max_ammo_0=15");
    boolean yellow = icfg.contains("items_yellow_herb=");
    boolean peseta = icfg.contains("items_peseta_max=");
    boolean bonus = icfg.contains("items_bonus_ammo_chance=");
    System.out.println("CFG stock=" + stockKeys + " replace=" + replace + " reps=" + repKeys
        + " ammoCaps=" + ammoCaps + " yellow=" + yellow + " pesetaMax=" + peseta + " bonus=" + bonus);

    BriefcaseShuffle.Options b = new BriefcaseShuffle.Options();
    b.weaponMask = (1 << 9) | (1 << 11); // both magnums, so ammo id 0x00 is produced
    BriefcaseShuffle.Deal bd = BriefcaseShuffle.generate(11L, b);
    StringBuilder bc = new StringBuilder();
    BriefcaseShuffle.appendConfig(bc, bd);
    String bcfg = bc.toString();
    System.out.println("BRIEF ammo0=" + bd.ammo0 + " count=" + bcfg.contains("briefcase_item_count=")
        + " ammoKey=" + (bd.ammo0 == 0x00 ? bcfg.contains("briefcase_ammo_0=0") : true)
        + " itemZeroPresent=" + bcfg.contains("briefcase_item_0=0"));
  }

  static void merchant() {
    MerchantShuffle.Options o = new MerchantShuffle.Options();
    o.replaceStock = true;
    MerchantShuffle.Deal d = MerchantShuffle.generate(42L, o);
    java.util.Set<Integer> vals = new java.util.HashSet<>();
    int dup = 0, self = 0;
    for (java.util.Map.Entry<Integer, Integer> e : d.stockMap.entrySet()) {
      if (!vals.add(e.getValue())) dup++;
      if (e.getValue().equals(e.getKey())) self++;
    }
    int[] prot = {0x7C, 0x7D, 0x7E, 0x7F, 0xA9, 0xFE, 0x40, 0x37};
    int bad = 0;
    for (int p : prot) {
      if (p == 0xFE) {
        if (!Integer.valueOf(0x37).equals(d.stockMap.get(p))) bad++;
      } else if (p == 0x37) {
        if (d.stockMap.containsKey(p) || (d.stockMap.containsValue(p) && !Integer.valueOf(0x37).equals(d.stockMap.get(0xFE)))) bad++;
      } else if (d.stockMap.containsKey(p) || d.stockMap.containsValue(p)) bad++;
    }
    MerchantShuffle.Deal again = MerchantShuffle.generate(42L, o);
    boolean det = again.stockMap.equals(d.stockMap);
    System.out.println("MERCHANT size=" + d.stockMap.size() + " dup=" + dup
        + " self=" + self + " protected=" + bad + " deterministic=" + det);
  }
}
"""


def main() -> int:
    if OUT.exists():
        shutil.rmtree(OUT)
    (OUT / "android/util").mkdir(parents=True)
    (OUT / "android/util/Log.java").write_text(
        "package android.util;\npublic final class Log {\n"
        "  public static int i(String t,String m){return 0;}\n"
        "  public static int i(String t,String m,Throwable x){return 0;}\n"
        "  public static int e(String t,String m){return 0;}\n"
        "  public static int e(String t,String m,Throwable x){return 0;}\n"
        "  public static int w(String t,String m){return 0;}\n"
        "  public static int d(String t,String m){return 0;}\n}\n")
    (OUT / "LootHarness.java").write_text(TEST)

    srcs = ["BriefcaseShuffle.java", "EnemyShuffle.java", "EnemyRooms.java", "EnemySoundPlanner.java", "ItemShuffle.java",
            "MerchantShuffle.java", "DoorShuffle.java", "DoorParity.java", "DoorAnchors.java", "DoorProof.java", "DoorState.java", "PcDoorRoute.java", "DoorCatalog.java",
            "WeaponStatsShuffle.java"]
    files = [str(APP / s) for s in srcs] + [str(OUT / "android/util/Log.java"), str(OUT / "LootHarness.java")]
    cp = subprocess.run(["javac", "-nowarn", "-d", str(OUT / "classes")] + files,
                        capture_output=True, text=True)
    if cp.returncode != 0:
        print(cp.stdout, cp.stderr)
        return 1
    run = subprocess.run(["java", "-cp", str(OUT / "classes"), "com.ast.re4decomp.LootHarness"],
                         capture_output=True, text=True)
    print(run.stdout.strip())
    if run.returncode != 0:
        print(run.stderr)
        return run.returncode

    expect = {0: 0, 1: 15, 2: 30, 3: 45, 4: 60, 5: 75}
    ok = True
    for line in run.stdout.splitlines():
        p = line.split()
        if p[0] == "CHANCE":
            idx, second, total = int(p[1]), int(p[2]), int(p[5])
            pct = 100.0 * second / total
            want = expect[idx]
            good = abs(pct - want) <= 8
            ok = ok and good
            print("[%s] chance %d -> %.1f%% second gun (expected ~%d%%)"
                  % ("OK" if good else "FAIL", idx, pct, want))
        if p[0] == "RATIO":
            idx, nade, herb, total = int(p[1]), int(p[2]), int(p[3]), int(p[4])
            got = 100.0 * nade / max(1, nade + herb)
            want = idx * 20
            good = abs(got - want) <= 10
            ok = ok and good
            print("[%s] ratio %d -> %.1f%% grenade fill (expected ~%d%%)"
                  % ("OK" if good else "FAIL", idx, got, want))
    for line in run.stdout.splitlines():
        if line.startswith("CFG"):
            kv = dict(x.split("=") for x in line.split()[1:])
            good = (int(kv["stock"]) >= 2 and kv["replace"] == "true" and kv["reps"] == "true"
                    and kv["ammoCaps"] == "true" and kv["yellow"] == "true"
                    and kv["pesetaMax"] == "true" and kv["bonus"] == "true")
            ok = ok and good
            print("[%s] merchant config: %s" % ("OK" if good else "FAIL", line))
        if line.startswith("BRIEF"):
            kv = dict(x.split("=") for x in line.split()[1:])
            good = (kv["ammo0"] == "0" and kv["ammoKey"] == "true"
                    and kv["count"] == "true")
            ok = ok and good
            print("[%s] briefcase magnum ammo: %s" % ("OK" if good else "FAIL", line))
        if not line.startswith("MERCHANT"):
            continue
        kv = dict(x.split("=") for x in line.split()[1:])
        good = (kv.get("dup") == "0" and kv.get("self") == "0"
                and kv.get("protected") == "0" and kv.get("deterministic") == "true")
        ok = ok and good
        print("[%s] merchant bijection: %s" % ("OK" if good else "FAIL", line))
    print("ALL LOOT OPTION CHECKS PASSED" if ok else "LOOT OPTION CHECKS FAILED")
    return 0 if ok else 1

if __name__ == "__main__":
    raise SystemExit(main())
