#!/usr/bin/env python3
"""Focused regressions for defects found in the current all-modes audit.

Runs the real Java dealer, and compiles the real patched merchant/drop functions
with small engine-boundary stubs. Run from the workspace root.
"""
import importlib.util
import os
import pathlib
import shutil
import subprocess
import sys

ROOT = pathlib.Path(".").resolve()
REPO = ROOT / "CE4-fork"
APP = REPO / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
WORK = ROOT / ".harness/current-mode-audit"
sys.path.insert(0, str(ROOT / ".harness/analysis"))
import run_all_lists as ral

LOG = """package android.util;
public final class Log {
 public static int i(String t,String m){return 0;}
 public static int e(String t,String m){return 0;}
 public static int e(String t,String m,Throwable x){return 0;}
 public static int w(String t,String m){return 0;}
 public static int d(String t,String m){return 0;}
}
"""

JAVA = r'''
package com.ast.re4decomp;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
public final class CurrentModeAuditHarness {
  static int failures = 0;
  static String read(File f) throws Exception {
    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
  }
  static void check(boolean good, String message) {
    if (!good) { System.out.println("[FAIL] " + message); failures++; }
  }
  static EnemyShuffle.PcSettings briefcaseOnly() {
    EnemyShuffle.PcSettings pc = EnemyShuffle.PcSettings.presetDefault();
    pc.enableMerchant = false;
    pc.enableItems = false;
    pc.enableDoors = false;
    pc.enableWeapons = false;
    return pc;
  }
  static EnemyShuffle.Result deal(File out, File disc, long seed, EnemyShuffle.PcSettings pc) {
    return EnemyShuffle.dealRooms(out, disc, seed,
        EnemyShuffle.DEFAULT_OPTIONS, EnemyShuffle.NEW_DEFAULT_OPTIONS2,
        EnemyShuffle.DEFAULT_RATIOS, pc);
  }
  public static void main(String[] args) throws Exception {
    File out = new File(args[0]);
    File disc = new File(args[1]);
    EnemyShuffle.PcSettings empty = briefcaseOnly();
    empty.briefcase.weaponMask = 0;
    EnemyShuffle.Result result = deal(out, disc, 42L, empty);
    check(!result.ok, "empty briefcase pool reported a successful deal: " + result.message);
    check(!EnemyShuffle.active(out), "empty briefcase pool activated the enemy marker");
    check(!EnemyShuffle.configFile(out).isFile(), "empty briefcase pool wrote active native config");

    // Preflight refusal must preserve the last known-good deal, not partially replace it.
    File previous = new File(args[2]);
    EnemyShuffle.PcSettings valid = briefcaseOnly();
    EnemyShuffle.Result old = deal(previous, disc, 77L, valid);
    check(old.ok, "valid baseline deal failed: " + old.message);
    String before = read(EnemyShuffle.configFile(previous));
    EnemyShuffle.Result rejected = deal(previous, disc, 88L, empty);
    check(!rejected.ok, "invalid replacement deal reported success");
    check(before.equals(read(EnemyShuffle.configFile(previous))),
        "preflight refusal changed the previous valid config");

    // Audit every direct pair in the smallest case. If this ever finds a refusal, the
    // preflight and generator must agree and preserve the previous config.
    EnemyShuffle.PcSettings fixed = briefcaseOnly();
    fixed.briefcase.caseMode = 1;
    for (int a = 0; a < BriefcaseShuffle.WEAPONS.length; a++) {
      for (int b = a + 1; b < BriefcaseShuffle.WEAPONS.length; b++) {
        fixed.briefcase.weaponMask = (1 << a) | (1 << b);
        String invalid = BriefcaseShuffle.validate(fixed.briefcase);
        BriefcaseShuffle.Deal generated = BriefcaseShuffle.generate(99L, fixed.briefcase);
        check((invalid == null) == (generated.error == null),
            "fixed-case preflight/generator disagreement for weapons " + a + "+" + b);
        check(generated.error != null || BriefcaseShuffle.fitsInCase(generated.caseId, generated.items),
            "fixed-case generator accepted a pair that does not fit: " + a + "+" + b);
      }
    }
    if (failures == 0) {
      System.out.println("[OK] Briefcase refusals are honest and preserve the previous valid deal");
    } else {
      throw new AssertionError(failures + " briefcase integration checks failed");
    }
  }
}
'''

PRELUDE = r'''
#include <stdio.h>
#include <string.h>
#include <stdint.h>
using u8=uint8_t; using s8=int8_t; using u16=uint16_t; using s16=int16_t;
'''

MERCHANT_PRE = PRELUDE + r'''
#define MERCHANT_NUM 1
#define STOCK_MAX 64
#define LEVEL_MAX 32
struct StockEntry { u16 id; s16 num; u8 isNew; u8 pad_5[3]; };
struct LevelEntry { u16 id; u8 lv[4]; u8 isNew; u8 pad_7; };
struct STOCK_INFO { StockEntry e[64]; };
struct LEVEL_INFO { LevelEntry e[32]; };
struct MERCHANT_DATA { STOCK_INFO stock; LEVEL_INFO level; s8 friendship; u8 study_num; s8 reduction_ratio; u8 bonus_flag; };
static int merchant_enabled = 1;
static int full_shop = 0;
static int weapon_progression = 0;
extern "C" int re4_randomizer_weapon_progression() { return weapon_progression; }
extern "C" int re4_randomizer_config_int(const char* key, int fallback) {
  if (!strcmp(key,"merchant")) return merchant_enabled;
  if (!strcmp(key,"merchant_full_shop")) return full_shop;
  if (!strcmp(key,"merchant_replace_stock")) return 1;
  return fallback;
}
extern "C" int re4_randomizer_config_int_idx(const char*,int,int fallback){return fallback;}
extern "C" void re4_log(const char*,...){ }
int itemType(u16){return 1;}
struct Game { int room_id; int game_cnt; int game_mode; } game_value={0x104,0,0};
Game* pG=&game_value;
extern "C" int re4_randomizer_merchant_stock_map(int id) {
  if (id == 0x23) return 0x2C;
  if (id == 0x2C) return 0x23;
  return 0;
}
struct TestLog { void err(int,int,const char*) {} } log_value;
TestLog* pLog = &log_value;
void add_stock(StockEntry* dst, StockEntry* src) { (void)src; dst->num = 1; }
static void clear_stock(MERCHANT_DATA* d) {
  memset(d, 0, sizeof(*d));
  for (int i=0;i<STOCK_MAX;i++) d->stock.e[i].id=0xFFFF;
  for (int i=0;i<LEVEL_MAX;i++) d->level.e[i].id=0xFFFF;
}
'''

MERCHANT_MAIN = r'''
static int failures=0;
static void check(bool good,const char* msg){if(!good){fprintf(stderr,"[FAIL] %s\n",msg);failures++;}}
int main(){
  StockEntry early[]={{0x23,1,0,{0,0,0}},{0xFFFF,0,0,{0,0,0}}};
  StockEntry later[]={{0x2C,1,0,{0,0,0}},{0xFFFF,0,0,{0,0,0}}};
  MERCHANT_DATA data, loaded;
  clear_stock(&data);
  stockDataAdd(&data,early);
  check(data.stock.e[0].id==0x2C,"early stock was not mapped to its replacement");
  stockDataAdd(&data,early);
  check(data.stock.e[0].id==0x2C && data.stock.e[0].num==1,"revisiting drifted or duplicated early stock");
  stockDataAdd(&data,later);
  check(data.stock.e[1].id==0x23,"later merchant table was not mapped");
  check(data.stock.e[0].id!=data.stock.e[1].id,"later table duplicated an earlier replacement");
  loaded=data;
  stockDataAdd(&loaded,early);
  stockDataAdd(&loaded,later);
  check(loaded.stock.e[0].id==0x2C && loaded.stock.e[1].id==0x23,"saved stock remapped/drifted after load");
  merchant_enabled=0;
  clear_stock(&data);
  stockDataAdd(&data,early);
  check(data.stock.e[0].id==0x23,"Merchant OFF changed vanilla stock");
  if(!failures) puts("[OK] Merchant tables map once on ingestion; later/revisit/load/OFF behavior passed");
  return failures?1:0;
}
'''

MERCHANT_RETAIL_STUBS = r'''
static int retail_eu = 0;
int merchantEu(){ return retail_eu; }
void add_stock_retail(StockEntry* dst, int num) { dst->num = num; }
StockEntry stock_firstaid_retail[]={{0x05,1,0,{0,0,0}},{0xFFFF,0,0,{0,0,0}}};
'''

MERCHANT_RETAIL_MAIN = r'''
static int failures=0;
static void check(bool good,const char* msg){if(!good){fprintf(stderr,"[FAIL] %s\n",msg);failures++;}}
int main(){
  StockEntry early[]={{0x23,1,0,{0,0,0}},{0xFFFF,0,0,{0,0,0}}};
  StockEntry later[]={{0x2C,1,0,{0,0,0}},{0xFFFF,0,0,{0,0,0}}};
  StockEntry vest[]={{0xFE,1,0,{0,0,0}},{0xFFFF,0,0,{0,0,0}}};
  MERCHANT_DATA data;
  check(merchantReplacementId(0x23)==0x2C,"test replacement map is not active");
  clear_stock(&data);
  stockDataAddRetail(&data,early,0);
  check(data.stock.e[0].id==0x2C,"retail stock was not mapped to its replacement");
  stockDataAddRetail(&data,early,0);
  check(data.stock.e[0].id==0x2C && data.stock.e[0].num==1 && data.stock.e[1].id==0xFFFF,
        "retail revisit drifted or duplicated stock");
  stockDataAddRetail(&data,later,0);
  check(data.stock.e[1].id==0x23,"later retail table was not mapped");
  merchant_enabled=0;
  clear_stock(&data);
  stockDataAddRetail(&data,early,0);
  check(data.stock.e[0].id==0x23,"Merchant OFF changed retail stock");
  merchant_enabled=1;
  retail_eu=1;
  pG->game_mode=6;
  clear_stock(&data);
  stockDataAddRetail(&data,vest,0);
  check(data.stock.e[0].id==0xFFFF,"European Professional vest exclusion was lost");
  if(!failures) puts("[OK] Retail tables map once; revisit/OFF/vest behavior passed");
  return failures?1:0;
}
'''

DROP_PRE = PRELUDE + r'''
struct Vec { float x,y,z; };
struct Game { int room_id; } game_value;
Game* pG=&game_value;
struct cEm {
  u16 Item_id; int Item_num; unsigned int be_flag; int Item_flg; int Auto_item_flg;
  Vec pos; Vec ang; int id; int type; int emset_no; s8 itemFlag;
};
static unsigned short selected_id=0, selected_num=5;
static int selected_result=1;
static int created=0, vanilla_rolls=0;
static u16 created_id=0xFFFF;
// Capture is disabled in this drop-behavior test; supply its current hook boundary.
extern "C" int re4_capture_on(){return 0;}
extern "C" void re4_capture_drop(int,int,int,int,int,int,float,float,float,int){}
extern "C" int re4_randomizer_enemy_drop(int,int,int,int,unsigned short* id,unsigned short* num){
  *id=selected_id; *num=selected_num; return selected_result;
}
int SceAtItemFlgCk(int,int){return 0;}
void SceAtItemFlgOn(int,int){}
int SceAtCheckSystemItemSet(u16,int*,int*,Vec*,Vec*){return 1;}
int TrolleyItemSetCk(Vec*,u16,int){return 0;}
int BullItemSetCk(Vec*,u16,int){return 0;}
void SceAtCancelItemAt(cEm*){}
void SceAtCreateItemAt(Vec* pos,u16 id,int num,s8 a,int b,int c,int d){
  (void)pos;(void)num;(void)a;(void)b;(void)c;(void)d; created++;created_id=id;
}
void RandomItemSet(cEm*){vanilla_rolls++;}
'''

MERCHANT_FULL_MAIN = r'''
int main(){
  MERCHANT_DATA& data=merchantData[0];
  clear_stock(&data);
  full_shop=1;
  merchantApplyRandomizerConfig();
  if(data.stock.e[0].id!=0x2C){
    fprintf(stderr,"[FAIL] Full Shop + Replace Stock left the vanilla handgun unmapped (%04x)\n",data.stock.e[0].id);
    return 1;
  }
  merchantApplyRandomizerConfig();
  if(data.stock.e[0].id!=0x2C || data.stock.e[0].num!=1 || data.stock.e[1].id!=0xFFFF){
    fprintf(stderr,"[FAIL] Full Shop revisit restocked, drifted or duplicated stock\n");
    return 1;
  }
  clear_stock(&data);
  StockEntry generated[]={{0x23,1,0,{0,0,0}},{0xFFFF,0,0,{0,0,0}}};
  stockDataAddOnce(&data,generated);
  if(data.stock.e[0].id!=0x23){
    fprintf(stderr,"[FAIL] Generated bonus stock was incorrectly remapped\n");
    return 1;
  }
  puts("[OK] Full Shop maps vanilla tables once; generated bonus items stay direct");
  clear_stock(&data);
  merchant_enabled=0;
  weapon_progression=1;
  merchantApplyRandomizerConfig();
  merchantApplyRandomizerConfig();
  if(data.stock.e[0].id!=0xFFFF || data.level.e[0].id!=0x34 ||
     data.level.e[1].id!=0x37 || data.level.e[2].id!=0xFFFF ||
     data.level.e[0].lv[3]!=7 || data.level.e[1].lv[3]!=7) {
    fprintf(stderr,"[FAIL] Progression bonus tune entries missing or duplicated, or stock changed\n");
    return 1;
  }
  puts("[OK] Weapon progression unlocks bonus tune entries without changing stock");
  return 0;
}
'''

DROP_MAIN = r'''
int main(){
  cEm em{};
  em.Item_id=0; // vanilla's request for the random-drop branch, not the generated output id
  em.ang.y=1.0f;
  EmSetDropItem(&em);
  if(created!=1 || created_id!=0 || vanilla_rolls!=0){
    fprintf(stderr,"[FAIL] generated magnum ammo id 0 was discarded (created=%d id=%04x vanilla=%d)\n",created,created_id,vanilla_rolls);
    return 1;
  }
  puts("[OK] Generated magnum ammunition reaches the real drop call site");
  em.be_flag=0;created=0;vanilla_rolls=0;selected_result=-1;
  EmSetDropItem(&em);
  if(created!=0 || vanilla_rolls!=0){
    fprintf(stderr,"[FAIL] declined randomized drop was not suppressed (created=%d vanilla=%d)\n",created,vanilla_rolls);
    return 1;
  }
  em.be_flag=0;created=0;vanilla_rolls=0;selected_result=0;
  EmSetDropItem(&em);
  if(created!=0 || vanilla_rolls!=1){
    fprintf(stderr,"[FAIL] ineligible/enemy-drops-OFF did not preserve vanilla behavior (created=%d vanilla=%d)\n",created,vanilla_rolls);
    return 1;
  }
  puts("[OK] Drop suppression and vanilla fallback are distinct");
  return 0;
}
'''


CACHE_COMMON = r'''
#include "re4_runtime.h"
#include <fcntl.h>
#include <stdio.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
static char cache_dir[512];
extern "C" const char* re4_data_dir(void) { return cache_dir; }
extern "C" void re4_log(const char*, ...) {}
static void path_for(char* out, int n, const char* name) {
  snprintf(out,n,"%s/randomizer/%s",cache_dir,name);
}
static void write_same_size(const char* name, const char* text, long ns) {
  char path[512]; path_for(path,sizeof(path),name);
  FILE* f=fopen(path,"wb"); if(!f){fprintf(stderr,"cannot write %s\n",path);return;}
  fwrite(text,1,strlen(text),f); fclose(f);
  struct timespec ts[2];
  ts[0].tv_sec=123456; ts[0].tv_nsec=ns;
  ts[1].tv_sec=123456; ts[1].tv_nsec=ns;
  if(utimensat(AT_FDCWD,path,ts,0)!=0){perror("utimensat");}
}
'''

CONFIG_CACHE = CACHE_COMMON + r'''
int main(int argc,char**argv){
  (void)argc;snprintf(cache_dir,sizeof(cache_dir),"%s",argv[1]);
  write_same_size("config.txt","seed=42\nweapons=1\n",100);
  unsigned long long first=re4_randomizer_config_seed();
  write_same_size("config.txt","seed=43\nweapons=1\n",200);
  unsigned long long second=re4_randomizer_config_seed();
  if(first!=42 || second!=43){fprintf(stderr,"[FAIL] same-size config rewrite stayed cached (%llu -> %llu)\n",first,second);return 1;}
  puts("[OK] Config reload observes same-size changes within one timestamp second");
  return 0;
}
'''

SIDECAR_CACHE = CACHE_COMMON + r'''
extern "C" int re4_randomizer_config_int(const char* key,int fallback){
  if(!strcmp(key,"items") || !strcmp(key,"doors")) return 1;
  return fallback;
}
extern "C" int re4_randomizer_config_int_idx(const char*,int,int fallback){return fallback;}
extern "C" unsigned long long re4_randomizer_config_seed(void){return 42;}
int main(int argc,char**argv){
  (void)argc;snprintf(cache_dir,sizeof(cache_dir),"%s",argv[1]);
  int failures=0;
  unsigned short id=0xFFFF,num=0;unsigned char mark=0,eff=0;
  write_same_size("items.txt","ITA 100 01 05 1\n",100);
  re4_randomizer_item_override(0x100,0,0,1,0,0,&mark,&id,&num,&eff);
  unsigned short first_item=id;
  id=0xFFFF;mark=0;
  write_same_size("items.txt","ITA 100 01 06 1\n",200);
  re4_randomizer_item_override(0x100,0,0,1,0,0,&mark,&id,&num,&eff);
  if(first_item!=5 || id!=6){fprintf(stderr,"[FAIL] same-size item sidecar rewrite stayed cached (%04x -> %04x)\n",first_item,id);failures++;}

  unsigned char stage=0,room=0,part=0;float x=0,y=0,z=0,ang=0;
  const char* a="100 01 01 02 0 1.00 2.00 3.00 4.00000\n";
  const char* b="100 01 01 03 0 1.00 2.00 3.00 4.00000\n";
  write_same_size("doors.txt",a,300);
  re4_randomizer_door_override(0x100,1,&stage,&room,&part,&x,&y,&z,&ang);
  unsigned char first_room=room;
  write_same_size("doors.txt",b,400);
  re4_randomizer_door_override(0x100,1,&stage,&room,&part,&x,&y,&z,&ang);
  if(first_room!=2 || room!=3){fprintf(stderr,"[FAIL] same-size door sidecar rewrite stayed cached (%u -> %u)\n",first_room,room);failures++;}
  if(!failures)puts("[OK] Item/door sidecars observe same-size changes within one timestamp second");
  return failures?1:0;
}
'''


DROP_RATE = r'''
#include "re4_runtime.h"
#include <stdio.h>
#include <string.h>
static char drop_dir[512];
static int drop_pct=0, items_enabled=1, enemy_drops_enabled=1;
static unsigned long long drop_seed=42;
extern "C" const char* re4_data_dir(void){return drop_dir;}
extern "C" void re4_log(const char*,...){ }
extern "C" int re4_randomizer_config_int(const char* key,int fallback){
  if(!strcmp(key,"items"))return items_enabled;
  if(!strcmp(key,"items_enemy_drops"))return enemy_drops_enabled;
  if(!strcmp(key,"items_enemy_drop_pct"))return drop_pct;
  return fallback;
}
extern "C" int re4_randomizer_config_int_idx(const char*,int,int fallback){return fallback;}
extern "C" unsigned long long re4_randomizer_config_seed(void){return drop_seed;}
static int failures=0;
static void check(bool good,const char* msg){if(!good){fprintf(stderr,"[FAIL] %s\n",msg);failures++;}}
int main(int argc,char**argv){
  (void)argc;snprintf(drop_dir,sizeof(drop_dir),"%s",argv[1]);
  unsigned short id=0,num=0;
  check(re4_randomizer_enemy_drop(0x100,0x12,0,1,&id,&num)==-1,
        "0% ordinary drop chance did not request suppression");
  drop_pct=100;
  check(re4_randomizer_enemy_drop(0x100,0x12,0,1,&id,&num)==1,
        "100% ordinary drop chance did not generate a drop");
  items_enabled=0;
  check(re4_randomizer_enemy_drop(0x100,0x12,0,1,&id,&num)==0,
        "Items OFF did not preserve vanilla drop logic");
  items_enabled=1;enemy_drops_enabled=0;
  check(re4_randomizer_enemy_drop(0x100,0x12,0,1,&id,&num)==0,
        "Enemy Drops OFF did not preserve vanilla drop logic");
  enemy_drops_enabled=1;
  check(re4_randomizer_enemy_drop(0x100,0x18,0,1,&id,&num)==0,
        "Excluded enemy did not preserve vanilla drop logic");
  int positive=0,suppressed=0;drop_pct=65;
  for(drop_seed=1;drop_seed<=200;drop_seed++){
    int result=re4_randomizer_enemy_drop(0x100,0x12,0,1,&id,&num);
    if(result==1)positive++;else if(result==-1)suppressed++;
    else{check(false,"ordinary randomized roll returned vanilla fallback");break;}
  }
  check(positive>0 && suppressed>0,"65% rolls did not produce both outcomes");
  drop_pct=0;
  char items_path[512];snprintf(items_path,sizeof(items_path),"%s/randomizer/items.txt",drop_dir);
  FILE* f=fopen(items_path,"wb");
  if(!f){check(false,"could not create explicit key-drop fixture");}
  else{fputs("DROP 100 02 3b 1\n",f);fclose(f);}
  id=0;num=0;
  check(re4_randomizer_enemy_drop(0x100,0x12,0,2,&id,&num)==1 && id==0x3B,
        "0% ordinary drops suppressed an explicit key-item override");
  if(!failures)puts("[OK] Drop percentage, suppression, fallback and explicit-key behavior passed");
  return failures?1:0;
}
'''


def apply_patch(source_rel, patch_name, destination):
    source = REPO / source_rel
    target = destination / source_rel
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source, target)
    subprocess.run(["patch", "-s", "-p1", "-d", str(destination), "-i",
                    str(REPO / "port/whole/patches" / patch_name)], check=True)
    return target.read_text()


def between(text, start, end):
    a = text.index(start)
    b = text.index(end, a)
    return text[a:b]


def compile_and_run(name, source, extra_sources=()):
    cpp = WORK / (name + ".cpp")
    exec_dir = pathlib.Path(os.environ["HARNESS_SCRATCH"]) / "current-mode-audit"
    exec_dir.mkdir(parents=True, exist_ok=True)
    run_dir = exec_dir / (name + "-data")
    (run_dir / "randomizer").mkdir(parents=True, exist_ok=True)
    exe = exec_dir / name
    cpp.write_text(source)
    prefix = pathlib.Path(os.environ.get("PREFIX", ""))
    includes = []
    for sub in [("include", "aarch64-linux-android"), ("include",)]:
        path = prefix.joinpath(*sub)
        if path.exists():
            includes += ["-isystem", str(path)]
    libs = ["-L", str(prefix / "lib")] if (prefix / "lib").exists() else []
    subprocess.run(["clang++", "-std=c++17", "-Wall", "-Wextra", "-Werror"]
                   + includes + libs + ["-I", str(REPO / "port/whole/runtime")]
                   + [str(cpp)] + [str(p) for p in extra_sources] + ["-o", str(exe)], check=True)
    subprocess.run([str(exe), str(run_dir)], check=True)


def main():
    if WORK.exists():
        shutil.rmtree(WORK)
    (WORK / "java/android/util").mkdir(parents=True)
    (WORK / "java/com/ast/re4decomp").mkdir(parents=True)
    (WORK / "java/android/util/Log.java").write_text(LOG)
    names = ["EnemyRooms.java", "EnemySoundPlanner.java", "BriefcaseShuffle.java", "MerchantShuffle.java",
             "WeaponStatsShuffle.java", "ItemShuffle.java", "DoorCatalog.java",
             "DoorShuffle.java", "DoorParity.java", "DoorAnchors.java", "DoorProof.java", "DoorState.java", "PcDoorRoute.java", "EnemyShuffle.java"]
    for name in names:
        shutil.copy2(APP / name, WORK / "java/com/ast/re4decomp" / name)
    harness = WORK / "java/com/ast/re4decomp/CurrentModeAuditHarness.java"
    harness.write_text(JAVA)
    classes = WORK / "classes"
    classes.mkdir()
    subprocess.run(["javac", "-d", str(classes)] + [str(p) for p in (WORK / "java").rglob("*.java")], check=True)
    disc = pathlib.Path(ral.extract())
    subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.CurrentModeAuditHarness",
                    str(WORK / "empty"), str(disc), str(WORK / "previous")], check=True)

    # Prepare the real source chain once; patch 0262 depends on the earlier retail patch.
    supplied_tree = os.environ.get("RE4_AUDIT_TREE")
    if supplied_tree:
        prepared = pathlib.Path(supplied_tree)
    else:
        spec = importlib.util.spec_from_file_location("audit_whole_prepare", REPO / "port/tools/whole_prepare.py")
        whole_prepare = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(whole_prepare)
        prepared = whole_prepare.prepare(WORK / "prepared")
    native_failures = 0
    merchant = (prepared / "src/game/merchant.cpp").read_text()
    stock_fn = between(merchant, "void stockDataAdd(MERCHANT_DATA*", "\n// Empties the tune")
    replacement_helper = between(merchant, "static u16 merchantReplacementId(u16 id)\n{", "static void stockDataAddOnce")
    try:
        compile_and_run("merchant_stock", MERCHANT_PRE + "\n" + replacement_helper + stock_fn + "\n" + MERCHANT_MAIN)
    except subprocess.CalledProcessError:
        native_failures += 1

    retail_fn = between(merchant, "static void stockDataAddRetail", "\n// levelDataAdd of the retail discs")
    try:
        compile_and_run("merchant_retail_stock", MERCHANT_PRE + "\n" + MERCHANT_RETAIL_STUBS
                        + "\n" + replacement_helper + "\n" + retail_fn + "\n" + MERCHANT_RETAIL_MAIN)
    except subprocess.CalledProcessError:
        native_failures += 1

    apply_fn = between(merchant, "static void merchantApplyRandomizerConfig", "\n// Room entry")
    helper_start = "static u16 merchantReplacementId(u16 id)\n{" if "static u16 merchantReplacementId(u16 id)\n{" in merchant else "static void stockDataAddOnce"
    shop_helpers = between(merchant, helper_start, "\n// Room entry")
    array_defs = []
    import re
    for name in sorted(set(re.findall(r"\bstock_[A-Za-z0-9_]+", apply_fn))):
        first = "0x23" if name == "stock_r104" else "0xFFFF"
        array_defs.append(f"StockEntry {name}[]={{{{ {first},1,0,{{0,0,0}} }},{{0xFFFF,0,0,{{0,0,0}}}}}};")
    for name in sorted(set(re.findall(r"\blevel_[A-Za-z0-9_]+", apply_fn))):
        array_defs.append(f"LevelEntry {name}[]={{{{0xFFFF,{{0,0,0,0}},0,0}}}};")
    try:
        compile_and_run("merchant_full_shop", MERCHANT_PRE + "\n" + "\n".join(array_defs)
                        + "\nstatic MERCHANT_DATA merchantData[MERCHANT_NUM];\n"
                        + shop_helpers + "\n" + MERCHANT_FULL_MAIN)
    except subprocess.CalledProcessError:
        native_failures += 1

    drops = (prepared / "src/game/em_sub.cpp").read_text()
    drop_fn = between(drops, "void EmSetDropItem(cEm*", "\n// Reserve the enemy's item drop")
    try:
        compile_and_run("magnum_drop", DROP_PRE + "\n" + drop_fn + "\n" + DROP_MAIN)
    except subprocess.CalledProcessError:
        native_failures += 1

    runtime = REPO / "port/whole/runtime"
    try:
        compile_and_run("drop_rate", DROP_RATE, [runtime / "randomizer_items.cpp"])
    except subprocess.CalledProcessError:
        native_failures += 1
    try:
        compile_and_run("config_cache", CONFIG_CACHE, [runtime / "randomizer_config.cpp"])
    except subprocess.CalledProcessError:
        native_failures += 1
    try:
        compile_and_run("sidecar_cache", SIDECAR_CACHE,
                        [runtime / "randomizer_items.cpp", runtime / "randomizer_doors.cpp"])
    except subprocess.CalledProcessError:
        native_failures += 1
    if native_failures:
        raise SystemExit(1)
    print("ALL CURRENT-MODE AUDIT REGRESSIONS PASSED")


if __name__ == "__main__":
    main()
