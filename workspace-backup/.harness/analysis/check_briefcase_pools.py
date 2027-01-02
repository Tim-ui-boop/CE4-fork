#!/usr/bin/env python3
"""RED/GREEN regression checks for direct briefcase weapon selection and pools."""
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(".").resolve()
OUT = ROOT / ".harness/uijavac"
APP = ROOT / "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp"

HARNESS = r'''
package com.ast.re4decomp;
import java.util.*;

public final class BriefcasePoolHarness {
  static int failures = 0;
  static void check(boolean good, String message) {
    if (!good) { System.out.println("[FAIL] " + message); failures++; }
  }
  static BriefcaseShuffle.Options options(int mask) {
    BriefcaseShuffle.Options o = new BriefcaseShuffle.Options();
    o.weaponMask = mask;
    o.caseMode = 4;
    o.randomPesetas = false;
    o.ghRatio = 0;
    return o;
  }
  static boolean hasWeapon(BriefcaseShuffle.Deal d, int id) {
    for (BriefcaseShuffle.Entry e : d.items) {
      if (e.id != id) continue;
      for (BriefcaseShuffle.WeaponSpec w : BriefcaseShuffle.WEAPONS) {
        if (w.id == id && e.name.equals(w.name)) return true;
      }
    }
    return false;
  }
  static int weaponCount(BriefcaseShuffle.Deal d) {
    int n = 0;
    for (BriefcaseShuffle.WeaponSpec w : BriefcaseShuffle.WEAPONS) if (hasWeapon(d,w.id)) n++;
    return n;
  }
  static boolean hasAmmo(BriefcaseShuffle.Deal d, int id) {
    for (BriefcaseShuffle.Entry e : d.items) if (e.id == id) return true;
    return false;
  }
  public static void main(String[] args) throws Exception {
    check(BriefcaseShuffle.WEAPONS.length == 17, "17 PC weapons available, got " + BriefcaseShuffle.WEAPONS.length);
    int[] ids = {0x23,0x03,0x2C,0x2D,0x25,0x2E,0x27,0x21,0x94,0x2A,0x30,0x29,0x36,0x2F,0x35,0x37,0x34};
    for (int i=0;i<ids.length && i<BriefcaseShuffle.WEAPONS.length;i++) {
      check(BriefcaseShuffle.WEAPONS[i].id==ids[i],"PC weapon order at "+i);
      BriefcaseShuffle.Options one=options(1<<i);
      check(BriefcaseShuffle.validate(one)==null,"single valid weapon rejected "+i);
      BriefcaseShuffle.Deal d=BriefcaseShuffle.generate(100+i,one);
      check(d.error==null,"single generation error "+i+": "+d.error);
      check(weaponCount(d)==1 && hasWeapon(d,ids[i]),"single selection not exact "+i);
      check(d.error!=null || BriefcaseShuffle.fitsInCase(d.caseId,d.items),"single does not fit "+i);
      if(i==15)check(hasAmmo(d,0x1A),"Handcannon ammo missing");
      if(i==16)check(hasAmmo(d,0x6A),"Chicago ammo missing");
      if(i==14)check(!hasAmmo(d,0x1A)&&!hasAmmo(d,0x6A)&&!hasAmmo(d,0x20),"Rocket received ammo");
    }
    BriefcaseShuffle.Options pair=options((1<<0)|(1<<9));
    BriefcaseShuffle.Deal exact=BriefcaseShuffle.generate(5,pair);
    check(exact.error==null && weaponCount(exact)==2 && hasWeapon(exact,0x23) && hasWeapon(exact,0x2A),"direct pair is not exact");
    check(exact.secondGun,"direct pair did not mark second gun");
    check(BriefcaseShuffle.validate(options(0))!=null,"empty weapon pool must fail");
    BriefcaseShuffle.Options force=options(1<<2); force.forceHandgun=true;
    check(BriefcaseShuffle.validate(force)!=null,"force handgun without selected handgun must fail");
    for (int a=0;a<BriefcaseShuffle.WEAPONS.length;a++) {
      for (int b=a+1;b<BriefcaseShuffle.WEAPONS.length;b++) {
        BriefcaseShuffle.Options pairFit=options((1<<a)|(1<<b));
        pairFit.caseMode=1;
        if (BriefcaseShuffle.validate(pairFit)!=null) {
          System.out.println("[OK] Fixed-case refusal exists for " + a + "+" + b);
        }
      }
    }
    java.util.List<BriefcaseShuffle.Entry> tooLarge = new java.util.ArrayList<>();
    for (int i=0;i<4;i++) {
      BriefcaseShuffle.WeaponSpec w=BriefcaseShuffle.WEAPONS[16];
      tooLarge.add(new BriefcaseShuffle.Entry(w.id,1,w.name,w.w,w.h));
      tooLarge.add(new BriefcaseShuffle.Entry(w.ammoId,w.ammoCount,w.name+" ammo",2,1));
    }
    check(!BriefcaseShuffle.fitsInCase(0x7C,tooLarge),"grid validator must reject mandatory contents larger than the case");
    BriefcaseShuffle.Options random=options((1<<0)|(1<<1)|(1<<2));
    for(long seed=1;seed<=200;seed++) {
      BriefcaseShuffle.Deal d=BriefcaseShuffle.generate(seed,random);
      check(d.error==null && BriefcaseShuffle.fitsInCase(d.caseId,d.items),"random pool fit/error seed="+seed);
      if(d.error!=null)break;
    }
    if(failures==0)System.out.println("ALL BRIEFCASE POOL CHECKS PASSED");
    if(failures!=0)System.exit(1);
  }
}
'''

subprocess.run([sys.executable, ".harness/analysis/check_ui_java.py"], check=True)
package = OUT / "com/ast/re4decomp"
package.mkdir(parents=True, exist_ok=True)
source = package / "BriefcasePoolHarness.java"
source.write_text(HARNESS)
classes = OUT / "classes"
subprocess.run(["javac","-nowarn","-cp",str(classes),"-d",str(classes),str(source)],check=True)
result = subprocess.run(["java","-cp",str(classes),"com.ast.re4decomp.BriefcasePoolHarness"])
raise SystemExit(result.returncode)
