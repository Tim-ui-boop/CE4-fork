#!/usr/bin/env python3
"""RED/GREEN checks for animation-matched fire/reload randomization."""
import os
import pathlib
import subprocess

P = pathlib.Path
ROOT = P(".").resolve()
REPO = ROOT / "CE4-fork"
RT = REPO / "port/whole/runtime"
SCRATCH = P(os.environ["HARNESS_SCRATCH"]) / "weapon_motion_test"
SCRATCH.mkdir(parents=True, exist_ok=True)
(SCRATCH / "randomizer").mkdir(exist_ok=True)
DRIVER = r'''
#include "re4_runtime.h"
#include <math.h>
#include <stdio.h>
#include <string.h>
static char g_dir[512];
extern "C" const char* re4_data_dir(void){return g_dir;}
extern "C" void re4_log(const char*,...){ }
extern "C" float re4_randomizer_weapon_motion_rate(int,int,int) __attribute__((weak));
static int failures=0;
static void check(int ok,const char*m){if(!ok){fprintf(stderr,"[FAIL] %s\n",m);failures++;}}
static void cfg(const char*s){char p[512];snprintf(p,sizeof(p),"%s/randomizer/config.txt",g_dir);FILE*f=fopen(p,"wb");fwrite(s,1,strlen(s),f);fclose(f);re4_randomizer_config_reload();}
int main(int argc,char**argv){(void)argc;snprintf(g_dir,sizeof(g_dir),"%s",argv[1]);
 if(!re4_randomizer_weapon_motion_rate){check(0,"motion-rate function missing");return 1;}
 int min=150,max=75,slow=0,fast=0,reloadDiff=0;
 for(int seed=1;seed<=100;seed++){
   char b[256];snprintf(b,sizeof(b),"seed=%d\nweapons=1\nweapons_rand_speed=1\nweapons_rand_reload=1\nweapons_motion_experiment=1\n",seed);cfg(b);
   float f=re4_randomizer_weapon_motion_rate(0x23,0,0);
   float r=re4_randomizer_weapon_motion_rate(0x23,0,1);
   int pct=(int)lroundf(f*100.0f);
   if(pct<min)min=pct;if(pct>max)max=pct;if(pct<100)slow=1;if(pct>100)fast=1;
   if(fabsf(f-r)>0.001f)reloadDiff=1;
   check(pct>=75&&pct<=150,"fire speed outside 75..150");
   int rp=(int)lroundf(r*100.0f);check(rp>=75&&rp<=150,"reload speed outside 75..150");
   check(fabsf(re4_randomizer_weapon_motion_rate(0x23,0,0)-f)<0.0001f,"fire roll not deterministic");
 }
 check(slow&&fast,"fire randomization never covers both directions");
 check(reloadDiff,"reload uses same roll as fire instead of independent roll");
 cfg("seed=42\nweapons=0\nweapons_motion_experiment=1\nweapons_rand_speed=1\nweapons_rand_reload=1\n");
 check(fabsf(re4_randomizer_weapon_motion_rate(0x23,0,0)-1.0f)<0.0001f,"Weapons OFF changed fire animation");
 check(fabsf(re4_randomizer_weapon_motion_rate(0x23,0,1)-1.0f)<0.0001f,"Weapons OFF changed reload animation");
 cfg("seed=42\nweapons=1\nweapons_rand_speed=0\nweapons_rand_reload=0\nweapons_motion_experiment=1\n");
 check(fabsf(re4_randomizer_weapon_motion_rate(0x23,0,0)-1.0f)<0.0001f,"fire individual toggle ignored");
 check(fabsf(re4_randomizer_weapon_motion_rate(0x23,0,1)-1.0f)<0.0001f,"reload individual toggle ignored");
 if(!failures)printf("[OK] Motion-rate bounds, independence and toggles passed\n");
 return failures?1:0;
}
'''
(SCRATCH/"driver.cpp").write_text(DRIVER)
exe=SCRATCH/"motion_native"
prefix=os.environ.get("PREFIX","")
sr=[]
for sub in [("include","aarch64-linux-android"),("include",)]:
 p=P(prefix,*sub)
 if p.exists():sr+=["-isystem",str(p)]
if P(prefix,"lib").exists():sr+=["-L",str(P(prefix,"lib"))]
subprocess.run(["clang++","-std=c++17","-Wall","-Wextra","-Werror"]+sr+["-I",str(RT),str(SCRATCH/"driver.cpp"),str(RT/"randomizer_config.cpp"),str(RT/"randomizer_weapons.cpp"),"-lm","-o",str(exe)],check=True)
failed=subprocess.run([str(exe),str(SCRATCH)]).returncode!=0
patch=(REPO/"port/whole/patches/0288-true-weapon-stats-and-gameplay.patch").read_text()
for token in ("a/src/wep/pl_handgun.cpp","a/src/wep/pl_machine.cpp","a/src/wep/pl_rifle.cpp","a/src/wep/pl_shotgun.cpp","a/src/game/objWep.cpp","re4_randomizer_weapon_motion_rate"):
 if token not in patch:
  print("[FAIL] weapon motion patch missing "+token);failed=True
java=(REPO/"port/android-decomp/app/src/main/java/com/ast/re4decomp/WeaponStatsShuffle.java").read_text()
if "randReload" not in java or "weapons_rand_reload" not in java:
 print("[FAIL] Java reload option/config missing");failed=True
if not failed:print("ALL WEAPON MOTION CHECKS PASSED")
raise SystemExit(1 if failed else 0)
