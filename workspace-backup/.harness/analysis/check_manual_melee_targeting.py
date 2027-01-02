#!/usr/bin/env python3
"""Exercise real em10 manual-melee targeting and native action dispatch."""
import importlib.util
import os
from pathlib import Path
import subprocess

ROOT = Path(".").resolve()
REPO = ROOT / "CE4-fork"
OUT = Path(os.environ["HARNESS_SCRATCH"]) / "manual-melee-targeting"
OUT.mkdir(parents=True, exist_ok=True)

PRE = r'''
#include <math.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
using u8=uint8_t; using u16=uint16_t; using u32=uint32_t; using f32=float;
struct Vec { float x,y,z; };
using Mtx = float[3][4];
struct PlArc { void* ofs[0x400]; };
struct Dmg {
  int flag=0,timer=0;
  void set(int f,int t){flag=f;timer=t;}
  int isDamage(){return flag||timer;}
};
struct MotionWork { struct { unsigned Free; } Seq_old; };
struct Part { Vec world; };
struct cPlayer;
struct cEm {
  int id=0x12; bool alive=true; cEm* next=0; int hp=100; float l_pl=0; int type=0;
  Vec pos{0,0,800},ang{0,0,0}; PlArc* subArc=0; Dmg dmg;
  int r_no_0=0,r_no_1=0,r_no_2=0,r_no_3=0; MotionWork Motion{};
  Vec Catch_at_adj{0,0,0}; struct { int m_flag=0; } atari;
  bool isAlive(){return alive;}
  void setRno(int a,int b,int c,int d){r_no_0=a;r_no_1=b;r_no_2=c;r_no_3=d;}
  void setStatus(int){}
  Part* getPartsPtr(int){static Part p{};return &p;}
};
struct cPlayer {
  int hp=100,r_no_0=0,r_no_1=0,r_no_2=0,r_no_3=0;
  Vec pos{0,0,0},ang{0,0,0}; Dmg dmg; cEm* pEmCatch=0; PlArc* subArc=0;
  int act_check=1;
  int actCheck(){return act_check;}
};
struct Shield { void setFall(int,float){} };
struct FREE_EM10 {
  u32 Be_flg=0; int Timer=0; void* pCore=0; void* pParasite=0; u8 Ganado=1;
  int Claw_rno_l=4,Claw_rno_r=4; Shield* pShield=0; int Seid_csaw=0; u16 Se_tbl[19]{};
};
struct cEm10 : cEm {
  unsigned char free[sizeof(FREE_EM10)];
  void move();
  void setWeaponFall(){}
  void clearFindPL(){}
};
#define EM10_WK(em) ((FREE_EM10*)(((cEm10*)(em))->free))
#define PL_ARC_PTR(arc,no) ((void*)((arc)->ofs[no]))
#define EM_STATUS_IK_OFF 3
#define EFF_EM10 1
#define ESP_CORE_KIND_NONE 0
#define SPF_ACTBTN 8
#define STA_PL_CATCHED 2
#define STA_DIEDEMO 4
#define LIMIT_ANGLE(x) (x)
struct Global { int pl_type=0; } global_work;
static Global* pG=&global_work;
static cPlayer player;
static cPlayer* pPL=&player;
static cEm* pSUB=0;
static PlArc enemy_arc;
static int queued=0,actions=0,whiffs=0,refusals=0,catch_calls=0;
static int sat_blocked=0,eat_blocked=0,spf_blocked=0,sta_blocked=0;
static cEm* routine_target=0;
static void (*routine)(cPlayer*)=0;
static void (*catch_routine)(cPlayer*)=0;
extern "C" int re4_melee_take(void){int k=queued;queued=0;return k;}
void re4_log(const char*,...){ }
int SpfFlagChk(Global*,int){return spf_blocked;}
int StaFlagChk(Global*,int){return sta_blocked;}
int re4_invisible(){return 0;}
float Muku(Vec* from,Vec* to,float angle,float){
  float wanted=atan2f(to->x-from->x,to->z-from->z);
  float d=wanted-angle;
  while(d>3.1415927f)d-=6.2831855f;
  while(d<-3.1415927f)d+=6.2831855f;
  return d;
}
struct Sat {
  int hitCheck(Vec*,Vec*,int,int,int,int){return sat_blocked;}
  float getFloor(Vec*,int,float,float,int){return 0;}
} SatMgr;
struct Eat { int hitCheck(Vec*,Vec*,int,int,int,int){return eat_blocked;} } EatMgr;
struct Manager {
  cEm* head=0;
  cEm* getActiveWork(){return head;}
  cEm* getNext(cEm* p){return p->next;}
} EmMgr;
void plMeleeKick(cPlayer*){}
void plMeleeKick2(cPlayer*){}
void plMeleeShowtay(cPlayer*){}
void plMeleeKneeKick(cPlayer*){}
void plMeleeFS(cPlayer*){}
static void plem10NeckBreak(cPlayer*){}
void SetPlDamage(cEm* em,void (*fn)(cPlayer*)){
  routine=fn;routine_target=em;actions++;player.r_no_0=4;player.r_no_2=0;player.pEmCatch=em;
}
void EmCatchPLSet(cEm* em,float,u32,float,float,float,void (*fn)(cPlayer*)){
  catch_calls++;catch_routine=fn;SetPlDamage(em,fn);
}
int plManualMeleeReady(int kind);
int plManualMelee(int kind,cEm* target);
static void em10ManualMeleeRequest();
void em10MouthPartsReset(cEm10*){}
void MotionSetCore(...){ }
void EstSet(...){ }
void SndStop(...){ }
void SndCall(...){ }
void em10SetDmWaterEff(cEm10*,int){}
int EmCatchMotionMove(cEm*,float,float){return 0;}
int MotionMove(cEm*,int){return 0;}
void em10SetDamageVoice(cEm10*,u16,u16){}
void em10SetPoint(cEm10*){}
void em10HandSet(cEm10*,int){}
void em10SetCrash(cEm10*,float){}
static int failures=0;
static void check(bool good,const char* msg){if(!good){fprintf(stderr,"[FAIL] %s\n",msg);failures++;}}
static cEm10 near_em,far_em;
static cEm other;
static void init_em(cEm10& em,float z){
  memset(&em,0,sizeof(em));
  EM10_WK(&em)->Ganado=1;EM10_WK(&em)->Claw_rno_l=4;EM10_WK(&em)->Claw_rno_r=4;
  em.id=0x12;em.alive=true;em.hp=100;em.type=0;em.pos={0,0,z};em.l_pl=z*z;em.subArc=&enemy_arc;
  for(int i=0;i<0x400;i++)enemy_arc.ofs[i]=(void*)(uintptr_t)i;
}
static void reset(int type=0){
  memset(&player,0,sizeof(player));player.hp=100;player.act_check=1;
  global_work.pl_type=type;pSUB=0;queued=0;actions=0;whiffs=0;refusals=0;catch_calls=0;
  sat_blocked=eat_blocked=spf_blocked=sta_blocked=0;routine=0;routine_target=0;catch_routine=0;
  init_em(near_em,800);init_em(far_em,1200);memset(&other,0,sizeof(other));
  near_em.next=&far_em;far_em.next=0;EmMgr.head=&near_em;
}
static void request(int kind){queued=kind;em10ManualMeleeRequest();}
static void expect_whiff(bool target_required,const char* msg){
  check(queued==0,"rejected request stayed queued");
  if(target_required)check(actions==0 && routine==0,msg);
  else check(actions==1 && routine==plMeleeKick && routine_target==0,msg);
}
'''

POST = r'''
static void test_nearest_and_rejections(){
  reset();request(1);
  check(routine_target==&near_em && routine==plMeleeKick,"nearest valid target did not win");
  check(queued==0 && actions==1,"valid tap was not consumed exactly once");
  request(1);check(actions==1,"empty queue repeated the last action");

  reset();near_em.hp=0;request(1);
  check(routine_target==&far_em,"dead nearest target was not skipped");
  reset();near_em.alive=false;request(1);
  check(routine_target==&far_em,"inactive nearest target was not skipped");
  reset();near_em.pos.z=-800;request(1);
  check(routine_target==&far_em,"behind target was not skipped");
  reset();near_em.pos.y=701;request(1);
  check(routine_target==&far_em,"height-invalid target was not skipped");
  reset();near_em.l_pl=2250001.0f;near_em.pos.z=1500.01f;far_em.hp=0;request(1);
  expect_whiff(true,"too-far target-only Strike did not refuse");
  reset();sat_blocked=1;far_em.hp=0;request(1);
  expect_whiff(true,"blocked target-only Strike did not refuse");
  reset(4);eat_blocked=1;far_em.hp=0;request(2);
  check(queued==0 && actions==0 && routine==0,"Krauser FS blocked-line request did not refuse the target-only Knee grab");
  reset();far_em.hp=0;near_em.dmg.set(0,10);request(1);
  expect_whiff(true,"already-damaged target did not refuse the target-only Strike");
  const int engaged[]={0x10,0x14,0x15};
  for(int state:engaged){
    reset();far_em.hp=0;near_em.r_no_0=2;near_em.r_no_1=state;request(1);
    check(actions==0 && routine==0,"engaged melee reaction was accepted as a new target");
  }
  const int eliteTypes[]={10,13,2,0x16};
  for(int elite:eliteTypes){
    reset();near_em.type=elite;request(1);
    check(routine_target==&near_em,"shared em10 elite model type was rejected by the manual prompt-only restriction");
  }
  reset();near_em.type=10;request(2);
  check(routine==plMeleeFS && routine_target==&near_em,"elite Suplex reaction was rejected by the manual prompt-only restriction");
  reset();far_em.hp=0;near_em.id=0x2C;request(1);
  check(actions==0 && routine==0,"unsupported model id reached melee");
  reset();near_em.id=0x1B;request(1);
  check(routine_target==&near_em,"shared em1b Ganado/Garrador family was rejected by id");
  reset();near_em.id=0x20;request(1);
  check(routine_target==&near_em,"shared em20 military/elite Ganado was rejected by id");
  reset();far_em.hp=0;near_em.id=0x18;request(1);
  check(actions==0 && routine==0,"Trader was incorrectly accepted as a melee target");
  reset(0);far_em.hp=0;near_em.l_pl=1000001.0f;near_em.pos.z=1000.01f;request(2);
  expect_whiff(true,"out-of-range Leon Grapple did not refuse");
  reset(2);far_em.hp=0;near_em.pos.z=-800;request(2);
  expect_whiff(false,"Ada's safe leg kick did not whiff after target rejection");
}

static void test_character_dispatch(){
  reset(0);request(1);check(routine==plMeleeKick && routine_target==&near_em,"Leon Strike routine mismatch");
  reset(2);request(1);check(routine==plMeleeKick,"Ada Strike routine mismatch");
  reset(4);request(1);check(routine==plMeleeKick2,"Krauser Strike routine mismatch");
  reset(5);request(1);check(routine==plMeleeShowtay,"Wesker Strike routine mismatch");

  reset(0);EM10_WK(&near_em)->Ganado=1;request(2);
  check(routine==plMeleeFS && near_em.r_no_0==2 && near_em.r_no_1==0x10,"Leon Ganado-family Grapple was not native Suplex");
  reset(0);EM10_WK(&near_em)->Ganado=0;request(2);
  check(routine==plMeleeKick && player.r_no_3==1 && near_em.r_no_0==0,"Leon non-Suplex family did not use Side Kick");
  reset(4);request(2);
  check(routine==plMeleeKneeKick && near_em.r_no_0==2 && near_em.r_no_1==0x14,"Krauser Grapple was not native Knee strike");
  reset(2);request(2);check(routine==plMeleeKick && player.r_no_3==1,"Ada Grapple routine mismatch");
  reset(3);request(2);check(routine==plMeleeKick && player.r_no_3==1,"HUNK Grapple routine mismatch");
  reset(5);request(2);check(routine==plMeleeKick && player.r_no_3==1,"Wesker Grapple routine mismatch");
  reset(1);request(1);check(queued==0 && actions==0,"Ashley accepted a melee action");
}

static void test_hunk_neckbreaker(){
  reset(3);request(1);
  check(actions==0 && routine==0,"HUNK Neckbreaker incorrectly started a shared kick");
  check(near_em.r_no_0==2 && near_em.r_no_1==0x15,"HUNK target did not enter Dm_NeckBreak");
  check(near_em.hp==100,"HUNK target died before the native reaction");
  em10_R1_Dm_NeckBreak(&near_em);
  check(catch_calls==1 && catch_routine==plem10NeckBreak,"native reaction did not install plem10NeckBreak");
  check(routine==plem10NeckBreak && near_em.hp==0,"HUNK Neckbreaker player/enemy sequence mismatch");

  int dummy=0;
  for(int mode=0;mode<4;mode++){
    reset(3);
    if(mode==0)EM10_WK(&near_em)->pCore=&dummy;
    if(mode==1)EM10_WK(&near_em)->pParasite=&dummy;
    if(mode==2)EM10_WK(&near_em)->Be_flg=0x80;
    if(mode==3)EM10_WK(&near_em)->Be_flg=0x40000000;
    request(1);
    check(queued==0 && actions==0 && near_em.r_no_0==0,"HUNK received Neckbreaker despite a native restriction");
  }
  reset(3);EM10_WK(&near_em)->pParasite=&dummy;request(2);
  check(routine==plMeleeKick && near_em.r_no_0==0,"HUNK parasite restriction incorrectly blocked his leg kick");
  reset(0);request(1);
  check(catch_routine!=plem10NeckBreak && near_em.r_no_1!=0x15,"HUNK Neckbreaker leaked to Leon");
}

static void test_player_refusal_and_move_entry(){
  reset();player.hp=0;request(1);check(queued==0 && actions==0,"dead player request was not consumed/rejected");
  reset();player.r_no_0=4;request(1);check(queued==0 && actions==0,"busy player request was not consumed/rejected");
  reset();player.act_check=0;request(1);check(queued==0 && actions==0,"action-ineligible player was accepted");
  reset();spf_blocked=1;request(1);check(queued==0 && actions==0,"event/cutscene request was accepted");
  reset();sta_blocked=1;request(1);check(queued==0 && actions==0,"caught/dead player request was accepted");

  reset();queued=1;near_em.move();
  check(queued==0 && actions==1 && routine_target==&near_em,"cEm10::move did not consume the queued request");
  near_em.move();check(actions==1,"cEm10::move repeated a consumed tap");
  reset(3);far_em.hp=0;near_em.pos.z=-800;request(1);
  check(queued==0 && actions==0,"rejected HUNK tap became pending or changed player state");
  request(1);check(actions==0,"rejected HUNK tap repeated later");
}

int main(){
  test_nearest_and_rejections();
  test_character_dispatch();
  test_hunk_neckbreaker();
  test_player_refusal_and_move_entry();
  if(!failures)puts("[OK] em10 nearest targeting, one-shot consumption and native character actions passed");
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


def extract(text, start, end):
    a = text.index(start)
    return text[a:text.index(end, a)]


def main():
    tree = prepare()
    em = (tree / "src/em10/em10.cpp").read_text()
    pl = (tree / "src/game/pl_sub.cpp").read_text()
    shared = extract(pl, "int plManualMeleeReady(int kind)", "// Shows / hides the weapon hand model")
    kick = extract(em, "static void em10KickAction(cEm10* em)\n{", "// Action button callback of the prompt on a kneeling Ganado")
    knee = extract(em, "static void em10KneeDownAction(cEm10* em)\n{", "// Player routine of the roundhouse kick")
    fs = extract(em, "static void em10FSAction(cEm10* em)\n{", "// Player routine of the suplex")
    targeting = extract(em, "// Manual melee targeting.", "// End manual melee targeting.")
    kick_line = extract(em, "#define EM10_KICK_LINE", "// Offers the melee action button")
    neck = extract(em, "static void em10_R1_Dm_NeckBreak(cEm10* em)\n{", "// R0 2 / R1 == 0x12 Dm_Showtay")
    move_start = em.index("void cEm10::move()\n{")
    move_end = em.index("    if (r_no_0)", move_start)
    move = em[move_start:move_end] + "  (void)w;(void)dist;(void)m;(void)v;\n}\n"
    source = OUT / "targeting.cpp"
    source.write_text(PRE + shared + kick + knee + fs + kick_line + targeting + neck + move + POST)
    exe = OUT / "targeting"
    prefix = Path(os.environ.get("PREFIX", ""))
    includes = []
    for rel in [("include", "aarch64-linux-android"), ("include",)]:
        path = prefix.joinpath(*rel)
        if path.exists():
            includes += ["-isystem", str(path)]
    libs = ["-L", str(prefix / "lib")] if (prefix / "lib").exists() else []
    subprocess.run(["clang++", "-std=c++17", "-Wall", "-Wextra", "-Werror"]
                   + includes + libs + [str(source), "-o", str(exe)], check=True)
    subprocess.run([str(exe)], check=True)
    print("ALL MANUAL-MELEE TARGETING CHECKS PASSED")


if __name__ == "__main__":
    main()
