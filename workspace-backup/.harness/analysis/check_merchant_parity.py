#!/usr/bin/env python3
"""RED/GREEN regression checks for merchant category prices and per-shop stock."""
import os
import pathlib
import subprocess

P = pathlib.Path
ROOT = P(".").resolve()
REPO = ROOT / "CE4-fork"
APP = REPO / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
RT = REPO / "port/whole/runtime"
SCRATCH = P(os.environ["HARNESS_SCRATCH"]) / "merchant_parity_test"
SCRATCH.mkdir(parents=True, exist_ok=True)
(SCRATCH / "randomizer").mkdir(exist_ok=True)

DRIVER = r'''
#include "re4_runtime.h"
#include <stdio.h>
#include <string.h>
static char g_dir[512];
extern "C" const char* re4_data_dir(void) { return g_dir; }
extern "C" void re4_log(const char*, ...) {}
extern "C" int re4_randomizer_merchant_resale(int,int,int) __attribute__((weak));
static int failures = 0;
static void check(int ok, const char* message) { if (!ok) { fprintf(stderr,"[FAIL] %s\n",message); failures++; } }
static void cfg(const char* text) {
    char path[512]; snprintf(path,sizeof(path),"%s/randomizer/config.txt",g_dir);
    FILE* f=fopen(path,"wb"); if(!f){failures++;return;} fwrite(text,1,strlen(text),f); fclose(f);
    re4_randomizer_config_reload();
}
static void band(int item,int salt,int lo,int hi,const char* name,int mode) {
    int changed=0;
    for(int seed=1;seed<=80;seed++) {
        char b[512]; snprintf(b,sizeof(b),"seed=%d\nmerchant=1\nmerchant_price_weapons=1\nmerchant_price_cases=1\nmerchant_price_items=1\nmerchant_price_upgrades=1\nmerchant_weapon_price_mode=%d\nmerchant_case_price_mode=%d\nmerchant_item_price_mode=%d\nmerchant_upgrade_price_mode=%d\n",seed,mode,mode,mode,mode);
        cfg(b);
        int base=(salt==2)?30000:20000;
        int v=re4_randomizer_merchant_scale(base,item,salt);
        if(v<lo||v>hi||v%100!=0){fprintf(stderr,"[FAIL] %s seed=%d value=%d outside %d..%d\n",name,seed,v,lo,hi);failures++;return;}
        if(v!=base)changed=1;
    }
    check(changed,name);
}
int main(int argc,char**argv){
    (void)argc; snprintf(g_dir,sizeof(g_dir),"%s",argv[1]);
    band(0x23,1,1000,40000,"weapon low absolute band",0);
    band(0x7D,1,1000,40000,"case low absolute band",0);
    band(0x06,1,100,8000,"supply low absolute band",0);
    band(0x23,2,1000,20000,"upgrade low absolute band",0);
    cfg("seed=42\nmerchant=1\nmerchant_weapon_price_mode=1\nmerchant_case_price_mode=1\nmerchant_item_price_mode=1\nmerchant_upgrade_price_mode=1\n");
    band(0x23,1,1000,75000,"weapon normal absolute band",1);
    band(0x7D,1,1000,80000,"case normal absolute band",1);
    band(0x06,1,100,15000,"supply normal absolute band",1);
    cfg("seed=42\nmerchant=1\nmerchant_upgrade_price_mode=3\n");
    check(re4_randomizer_merchant_scale(30000,0x23,2)==25000,"fixed upgrade 25000");
    cfg("seed=42\nmerchant=1\nmerchant_upgrade_price_mode=4\n");
    check(re4_randomizer_merchant_scale(30000,0x23,2)==50000,"fixed upgrade 50000");
    cfg("seed=42\nmerchant=1\nmerchant_weapon_price_mode=0\nmerchant_price_weapons=0\n");
    check(re4_randomizer_merchant_scale(20000,0x23,1)==20000,"disabled weapon category keeps vanilla");
    if(!re4_randomizer_merchant_resale) check(0,"native resale function missing");
    else {
        cfg("seed=42\nmerchant=1\nmerchant_weapon_price_mode=0\nmerchant_price_weapons=1\n");
        int purchase=re4_randomizer_merchant_scale(20000,0x23,1);
        int expected=(10000*purchase/20000+50)/100*100;
        check(re4_randomizer_merchant_resale(10000,0x23,20000)==expected,"resale follows seeded purchase price");
        cfg("seed=42\nmerchant=0\n");
        check(re4_randomizer_merchant_resale(10000,0x23,20000)==10000,"merchant OFF preserves resale");
    }
    if(!failures)printf("[OK] Native merchant absolute price/resale checks passed\n");
    return failures?1:0;
}
'''
(SCRATCH / "driver.cpp").write_text(DRIVER)
exe = SCRATCH / "merchant_native"
prefix = os.environ.get("PREFIX", "")
sr = []
for sub in [("include", "aarch64-linux-android"), ("include",)]:
    p = P(prefix, *sub)
    if p.exists(): sr += ["-isystem", str(p)]
if P(prefix, "lib").exists():
    sr += ["-L", str(P(prefix, "lib"))]
subprocess.run(["clang++","-std=c++17","-Wall","-Wextra","-Werror"]+sr+[
    "-I",str(RT),str(SCRATCH/"driver.cpp"),str(RT/"randomizer_config.cpp"),"-o",str(exe)],check=True)
result = subprocess.run([str(exe),str(SCRATCH)])
failed = result.returncode != 0

java = (APP / "MerchantShuffle.java").read_text()
for token in ("weaponPriceMode", "casePriceMode", "itemPriceMode", "upgradePriceMode",
              "newStockChance", "roomStock", "merchant_room_stock_"):
    if token not in java:
        print("[FAIL] Merchant Java missing " + token)
        failed = True
patch = (REPO / "port/whole/patches/0285-true-merchant-randomizer.patch").read_text()
for token in ("re4_randomizer_merchant_resale", "merchant_room_stock_"):
    if token not in patch:
        print("[FAIL] Merchant patch missing " + token)
        failed = True
if not failed:
    print("ALL MERCHANT PARITY CHECKS PASSED")
raise SystemExit(1 if failed else 0)
