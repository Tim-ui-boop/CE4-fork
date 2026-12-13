#!/usr/bin/env python3
"""Execute the real native progression with deterministic configuration boundaries."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
ROOT = Path(__file__).resolve().parents[2]
DRIVER = r'''#include <math.h>
#include <stdio.h>
#include <string.h>
static int version=2, enabled=1, toggles=1;
static unsigned long long seed=1;
extern "C" int re4_randomizer_config_int(const char* k,int fallback) {
 if (!strcmp(k,"weapons_progression")) return version;
 if (!strcmp(k,"weapons")) return enabled;
 if (!strncmp(k,"weapons_rand_",13)) return toggles;
 if (!strcmp(k,"weapons_motion_experiment")) return 0;
 return fallback;
}
extern "C" unsigned long long re4_randomizer_config_seed(){return seed;}
extern "C" float re4_randomizer_weapon_power(int,int,float);
extern "C" int re4_randomizer_weapon_capacity(int,int,int);
extern "C" float re4_randomizer_weapon_motion_rate(int,int,int);
extern "C" float re4_randomizer_weapon_shot_frame(int,int,float);
extern "C" float re4_randomizer_weapon_reload_frame(int,int,float);
extern "C" int re4_randomizer_weapon_exclusive_capacity(int,int);
int main(){
 int over255=0, high=0, baseDifferent=0;
 int guns[]={1,2,3,4,5,6,7,8,9,10,11,12,14,15,17,33};
 for(seed=1;seed<=2000;seed++) {
  for(int gun:guns){
   float last=0;
   for(int lv=0;lv<7;lv++){
    float p=re4_randomizer_weapon_power(gun,lv,1.f);
    if(!(p>0 && p<=99.9f && p>=last))return 10;
    last=p;
   }
   for(int reload=0;reload<2;reload++){
    float a=re4_randomizer_weapon_motion_rate(gun,0,reload);
    float b=re4_randomizer_weapon_motion_rate(gun,1,reload);
    if(!(a>0 && b>=a))return 11;
   }
  }
  int cap=re4_randomizer_weapon_capacity(8,6,100);
  int prev=re4_randomizer_weapon_capacity(8,5,28);
  if(!(cap>prev && cap<=999))return 12;
  over255|=cap>255;high|=cap==999;
  baseDifferent|=fabsf(re4_randomizer_weapon_power(2,0,1.f)-1.f)>.01f;
  if(re4_randomizer_weapon_capacity(12,0,20)>=0x1000)return 13;
  if(re4_randomizer_weapon_capacity(12,6,0x8000)!=0x8000)return 14;
  if(re4_randomizer_weapon_capacity(15,6,0x8000)!=0x8000)return 15;
 }
 if(!(over255 && high && baseDifferent))return 16;
 if(re4_randomizer_weapon_exclusive_capacity(8,100)!=re4_randomizer_weapon_capacity(8,6,100))return 23;
 int previous=re4_randomizer_weapon_capacity(8,5,28);
 int exc=re4_randomizer_weapon_exclusive_capacity(8,250);if(exc<=previous||exc>999)return 24;
 if(re4_randomizer_weapon_reload_frame(8,2,30.f)<=0)return 25;
 seed=42;float a=re4_randomizer_weapon_power(8,2,8.f);
 if(a!=re4_randomizer_weapon_power(8,2,8.f))return 17;
 enabled=0;
 if(re4_randomizer_weapon_power(8,2,8.f)!=8.f)return 18;
 if(re4_randomizer_weapon_capacity(8,6,100)!=100)return 19;
 if(re4_randomizer_weapon_motion_rate(8,1,0)!=1.f)return 20;
 enabled=1;toggles=0;
 if(re4_randomizer_weapon_power(8,2,8.f)!=8.f)return 21;
 if(re4_randomizer_weapon_capacity(8,6,100)!=100)return 22;
 puts("2000 seeds: power, speed/reload progression, Striker 999, exclusives and toggles OK");
}
'''
class Progression(unittest.TestCase):
 def test_native_curves(self):
  with tempfile.TemporaryDirectory(dir=os.environ.get("HARNESS_SCRATCH")) as td:
   p=Path(td); (p/"driver.cpp").write_text(DRIVER)
   prefix=os.environ.get("PREFIX", "")
   sysinc=[]
   for inc in (Path(prefix)/"include"/"aarch64-linux-android", Path(prefix)/"include"):
    if inc.is_dir(): sysinc += ["-isystem",str(inc)]
   if (Path(prefix)/"lib").is_dir(): sysinc += ["-L",str(Path(prefix)/"lib")]
   subprocess.run(["clang++","-std=c++17","-Wall","-Wextra","-Werror"]+sysinc+["-I",str(ROOT/"port/whole/runtime"),str(p/"driver.cpp"),str(ROOT/"port/whole/runtime/randomizer_weapons.cpp"),"-lm","-o",str(p/"test")],check=True)
   subprocess.run([str(p/"test")],check=True)
if __name__=="__main__":unittest.main()
