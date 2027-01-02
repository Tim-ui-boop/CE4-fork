#!/usr/bin/env python3
"""Exercise the real cEmMgr::move empty-room melee fallback."""
import os
from pathlib import Path
import subprocess

ROOT = Path(".").resolve()
TREE = Path(os.environ.get("RE4_MELEE_TREE", ROOT / ".harness/manual-melee-prepared/tree"))
OUT = Path(os.environ["HARNESS_SCRATCH"]) / "manual-melee-empty-room"
OUT.mkdir(parents=True, exist_ok=True)
text = (TREE / "src/game/em.cpp").read_text()
start = text.index("void cEmMgr::move()")
end = text.index("\n// Releases a character work", start)
move = text[start:end]

PRE = r'''
#include <stdio.h>
#define SPF_EM 1
#define SPF_SUBCHAR 2
struct Global {} *pG;
int spf_em=0;
int SpfFlagChk(Global*,int flag){return flag==SPF_EM?spf_em:0;}
struct cEm { int id; bool alive; cEm* next; bool isAlive(){return alive;} };
static cEm* pSUB=0;
void emMove(cEm*){}
int queued=0,dispatched=0,last_kind=0,last_target=-1;
extern "C" int re4_melee_take(void){int k=queued;queued=0;return k;}
void re4_log(const char*,...){ }
int plManualMelee(int kind,cEm* target){dispatched++;last_kind=kind;last_target=target?1:0;return 1;}
class cEmMgr {
public:
  cEm* head=0;
  void dieCheck(){}
  void RouteCk(){}
  void applyFuncAll(void(*)(cEm*)){}
  cEm* getActiveWork(){return head;}
  cEm* getNext(cEm* p){return p->next;}
  void move();
};
'''
POST = r'''
static int failures=0;
static void check(bool good,const char* msg){if(!good){fprintf(stderr,"[FAIL] %s\n",msg);failures++;}}
static void reset(cEmMgr& m){m.head=0;queued=0;dispatched=0;last_kind=0;last_target=-1;spf_em=0;}
int main(){
  cEmMgr m;
  reset(m);queued=1;m.move();
  check(dispatched==1 && last_kind==1 && last_target==0,"empty room did not whiff Strike");
  m.move();check(dispatched==1,"one tap repeated in an empty room");
  reset(m);queued=2;m.move();
  check(dispatched==1 && last_kind==2 && last_target==0,"empty room did not whiff Grapple");
  cEm other{0x2C,true,0};reset(m);m.head=&other;queued=1;m.move();
  check(dispatched==1 && queued==0,"unsupported enemy blocked empty-room fallback");
  cEm ganado{0x12,true,0};reset(m);m.head=&ganado;queued=1;m.move();
  check(dispatched==0 && queued==1,"Ganado room consumed request before em10 targeting");
  reset(m);m.head=&ganado;queued=1;spf_em=1;m.move();
  check(dispatched==0 && queued==0,"enemy-stopping cutscene left a live-Ganado tap pending");
  m.move();check(dispatched==0 && queued==0,"cutscene tap fired on a later enemy-stopped frame");
  spf_em=0;m.move();check(dispatched==0 && queued==0,"cutscene tap fired after the cutscene");
  reset(m);queued=1;spf_em=1;m.move();
  check(dispatched==0 && queued==0,"enemy-stopping cutscene whiffed instead of refusing");
  ganado.alive=false;reset(m);m.head=&ganado;queued=1;m.move();
  check(dispatched==1 && queued==0,"dead Ganado blocked fallback");
  reset(m);m.move();check(dispatched==0,"empty queue caused a melee action");
  if(!failures)puts("[OK] Empty-room whiffs consume once; Ganado rooms reserve targeting for em10");
  return failures?1:0;
}
'''
source = OUT / "empty_room.cpp"
source.write_text(PRE + "\n" + move + POST)
exe = OUT / "empty_room"
prefix = Path(os.environ.get("PREFIX", ""))
incs = []
for rel in [("include", "aarch64-linux-android"), ("include",)]:
    p = prefix.joinpath(*rel)
    if p.exists(): incs += ["-isystem", str(p)]
libs = ["-L", str(prefix / "lib")] if (prefix / "lib").exists() else []
subprocess.run(["clang++", "-std=c++17", "-Wall", "-Wextra", "-Werror"] + incs + libs
               + [str(source), "-o", str(exe)], check=True)
subprocess.run([str(exe)], check=True)
print("ALL EMPTY-ROOM MELEE CHECKS PASSED")
