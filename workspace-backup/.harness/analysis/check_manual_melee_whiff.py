#!/usr/bin/env python3
"""Execute real shared manual-melee routines with a small player/engine fixture."""
import importlib.util
import os
from pathlib import Path
import shutil
import subprocess

ROOT = Path(".").resolve()
REPO = ROOT / "CE4-fork"
OUT = Path(os.environ["HARNESS_SCRATCH"]) / "manual-melee-whiff"
OUT.mkdir(parents=True, exist_ok=True)

PRELUDE = r'''
#include <stdint.h>
#include <stdio.h>
#include <string.h>
using u8=uint8_t; using u16=uint16_t; using u32=uint32_t; using f32=float;
struct Vec { float x,y,z; };
using Mtx = float[3][4];
struct PlArc { void* ofs[0x400]; };
struct cEm { PlArc* subArc; Vec pos; int hp; };
struct Dmg { void set(int,int){} bool isDamage(){return false;} };
struct Partner { Dmg dmg; } partner;
static Partner* pSUB=0;
struct MotionWork { float Seq_frame; struct { unsigned Free; } Seq_old; };
struct Part { Vec world; };
struct Weapon { void setTrans(int,int){} };
struct cPlayer {
  PlArc* subArc; PlArc* subArc2; cEm* pEmCatch; Dmg dmg;
  int r_no_0,r_no_1,r_no_2,r_no_3,hp; MotionWork Motion;
  int m_Work0,m_Work1,m_Work2,m_Work3;
  Vec ang,pos; Mtx mat; struct { int m_flag; } atari;
  Weapon* Wep; Part parts[16]; Vec Catch_at_adj;
  Part* getPartsPtr(int no){return &parts[no];}
  void setRightHand(int){} void setLeftHand(int){}
  int actCheck(){return 1;}
};
static cPlayer player;
static cPlayer* pPL=&player;
struct Global { int pl_type; PlArc* pPlayer; } global_work;
static Global* pG=&global_work;
static PlArc player_arc;
static Weapon weapon;
static void (*routine)(cPlayer*)=0;
static int motion_id=0, hit_checks=0;
static PlArc* routine_archive=0;
#define PL_ARC_PTR(arc,no) ((void*)((arc)->ofs[no]))
#define STA_PL_EM_ACTION 1
#define STA_PL_CATCHED 2
#define STA_DIEDEMO 4
#define SPF_ACTBTN 8
#define EFF_EM10 1
#define EFF_PL00 2
#define ESP_CORE_KIND_NONE 0
#define LVADD_CRITICALHIT 9
#define LIMIT_ANGLE(x) (x)
struct KeyState { unsigned on; } Key={0};
void re4_log(const char*,...){ }
void StaFlagOn(Global*,int){}
int StaFlagChk(Global*,int){return 0;}
int SpfFlagChk(Global*,int){return 0;}
int joyKamae(){return 0;}
int Rnd(){return 1;}
void MotionSetCore(cPlayer*,void*,void* data,void*,int,int,int){
  motion_id=(int)(uintptr_t)data; routine_archive=player.subArc;
}
int MotionMove(cPlayer*,int){return 0;}
void EstSet(...){ }
void SndCall(...){ }
void GameAddPoint(int){}
float Muku(Vec*,Vec*,float,float){return 0;}
void PSMTXMultVec(Mtx,Vec* a,Vec* b){*b=*a;}
unsigned PlWepHitCheck3(Vec*,int,float,unsigned){hit_checks++;return 1;}
void SetPlDamage(cEm* em,void (*func)(cPlayer*)){
  routine=func;player.r_no_0=4;player.r_no_2=0;player.pEmCatch=em;
}
void EndPlDamage(){player.r_no_0=0;}
void plMeleeKick(cPlayer*);
void plMeleeKick2(cPlayer*);
void plMeleeShowtay(cPlayer*);
void plMeleeKneeKick(cPlayer*);
int plManualMelee(int,cEm*);
static int failures=0;
static void check(bool good,const char* msg){if(!good){fprintf(stderr,"[FAIL] %s\n",msg);failures++;}}
static void reset_player(int type){
  memset(&player,0,sizeof(player));
  for(int i=0;i<0x400;i++) player_arc.ofs[i]=(void*)(uintptr_t)i;
  global_work.pl_type=type;global_work.pPlayer=&player_arc;
  player.subArc=&player_arc;player.subArc2=&player_arc;
  player.hp=100;player.Wep=&weapon;
  routine=0;motion_id=0;hit_checks=0;routine_archive=0;
}
static void start_hit_checks(void (*fn)(cPlayer*)){
  if(fn==plMeleeKick){player.m_Work0=1;player.m_Work1=0;fn(&player);}
  else if(fn==plMeleeKick2){player.Motion.Seq_old.Free=3;fn(&player);}
  else if(fn==plMeleeShowtay){player.Motion.Seq_frame=13.0f;fn(&player);}
}
static void whiff(int type,int kind,bool accepted,void(*expected)(cPlayer*),int motion,bool direct_hits){
  reset_player(type);
  int result=plManualMelee(kind,0);
  check(result==(accepted?1:0),"whiff acceptance mismatch");
  if(!accepted){check(routine==0 && player.r_no_0==0,"refused whiff changed player state");return;}
  check(routine==expected,"wrong character-native routine selected");
  if(routine){
    routine(&player);
    check(motion_id==motion,"wrong native motion id for requested character/action");
    check(routine_archive==&player_arc,"whiff did not use current player's own archive");
    if(direct_hits){start_hit_checks(routine);check(hit_checks>0,"whiff discarded native hit checks");}
  }
}
int main(){
  whiff(0,1,false,0,0,false);  // 0x29D is outside Leon's pl00 archive (USA disc).
  whiff(0,2,false,0,0,false);
  whiff(2,1,false,0,0,false);  // 0x29D is outside Ada's story-player archive.
  whiff(2,2,true,plMeleeKick,0x25,true);
  whiff(4,1,false,0,0,false);  // 0x29D/0x29E require the enemy melee archive.
  whiff(4,2,false,0,0,false);  // Native KneeKick needs the paired enemy grab/reaction.
  whiff(5,1,false,0,0,false);  // 0x2B4 is outside Wesker's story-player archive.
  whiff(5,2,true,plMeleeKick,0x25,true);
  whiff(3,1,false,0,0,false);
  whiff(3,2,true,plMeleeKick,0x25,true);
  whiff(1,1,false,0,0,false);
  whiff(1,2,false,0,0,false);
  reset_player(0);check(plManualMelee(0,0)==0,"invalid kind accepted");
  reset_player(0);player.hp=0;check(plManualMelee(1,0)==0,"dead player accepted");
  reset_player(0);player.r_no_0=4;check(plManualMelee(1,0)==0,"busy player accepted");
  if(!failures)puts("[OK] Native character dispatch, whiffs, hit checks, null safety and refusal states passed");
  return failures?1:0;
}
'''


def prepare():
    supplied = os.environ.get("RE4_MELEE_TREE")
    if supplied:
        return Path(supplied)
    spec = importlib.util.spec_from_file_location("whole_prepare_melee", REPO / "port/tools/whole_prepare.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module.prepare(ROOT / ".harness/manual-melee-prepared")


def main():
    tree = prepare()
    text = (tree / "src/game/pl_sub.cpp").read_text()
    start = text.index("// Manual Strike/Grapple support.")
    end = text.index("// Shows / hides the weapon hand model", start)
    block = text[start:end]
    source = OUT / "whiff.cpp"
    source.write_text(PRELUDE + "\n" + block)
    exe = OUT / "whiff"
    prefix = Path(os.environ.get("PREFIX", ""))
    includes = []
    for rel in [("include", "aarch64-linux-android"), ("include",)]:
        path = prefix.joinpath(*rel)
        if path.exists(): includes += ["-isystem", str(path)]
    libs = ["-L", str(prefix / "lib")] if (prefix / "lib").exists() else []
    subprocess.run(["clang++", "-std=c++17", "-Wall", "-Wextra", "-Werror"]
                   + includes + libs + [str(source), "-o", str(exe)], check=True)
    subprocess.run([str(exe)], check=True)
    print("ALL MANUAL-MELEE WHIFF CHECKS PASSED")


if __name__ == "__main__":
    main()
