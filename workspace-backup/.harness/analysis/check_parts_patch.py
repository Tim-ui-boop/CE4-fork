"""Test: patch 0259 doubles the model-info/parts pools while a dealt list is active.

    python3 .harness/analysis/check_parts_patch.py

RED while the patch does not exist or prepared game.cpp keeps the vanilla-only doubling condition.
GREEN when both pools double for the debug-memory flag OR a randomizer marker, and no other pool
(EmMgr/ObjMgr) is changed.
"""
import os
import pathlib
import subprocess
import sys

WS = pathlib.Path(".").resolve()
REPO = WS / "CE4-fork"
PATCH = REPO / "port/whole/patches/0282-randomizer-parts-pool.patch"
OUT = pathlib.Path(os.environ.get("HARNESS_SCRATCH", "/data/local/tmp/androidharness-scratch")) / "partsprep"

problems = []
if not PATCH.is_file():
    problems.append("patch 0259 is missing")
else:
    body = PATCH.read_text()
    if "re4_randomizer_enemy_active" not in body:
        problems.append("patch does not use the randomizer marker")
    if "CONS_R_NPARTS" not in body or "CONS_R_NMODELINFO" not in body:
        problems.append("patch does not cover both model-info and parts pools")
    if "CONS_R_NEM" in body or "CONS_R_NOBJ" in body:
        problems.append("patch must not change the enemy/object pools")
    import shutil
    if OUT.exists():
        shutil.rmtree(OUT)
    # The workspace lives on case-insensitive storage (src/tools vs src/Tools), so prepare must
    # run from the case-sensitive clone, with this new patch copied into it first.
    case = pathlib.Path(os.environ.get("HARNESS_SCRATCH", "/data/local/tmp/androidharness-scratch")) / "ce4case"
    target = case / "port/whole/patches" / PATCH.name
    shutil.copy2(PATCH, target)
    proc = subprocess.run([sys.executable, "port/tools/whole_prepare.py", "--out", str(OUT)],
                          cwd=case, capture_output=True, text=True)
    if proc.returncode:
        problems.append("whole_prepare failed: " + proc.stderr[-600:])
    else:
        src = (OUT / "tree/src/game/game.cpp").read_text(errors="replace")
        if src.count("DbgFlagChk(pG, DBG_APP_USE_DBMEM) || re4_randomizer_enemy_active()") != 2:
            problems.append("prepared game.cpp does not size both pools for the marker")
        if src.count("n *= re4_randomizer_enemy_active() ? 4 : 2;") != 2:
            problems.append("randomizer pool multiplier is not 4x")
        if "re4_randomizer_enemy_active(void)" not in src:
            problems.append("prepared game.cpp lacks the extern declaration")
        # The vanilla condition must still work when the marker is absent.
        if src.count("if (DbgFlagChk(pG, DBG_APP_USE_DBMEM)) {") < 2:
            problems.append("other pools lost their original condition")

for p in problems:
    print("FAIL:", p)
print("RESULT:", "parts pool patch is in place" if not problems else "PROBLEMS FOUND")
sys.exit(0 if not problems else 1)
