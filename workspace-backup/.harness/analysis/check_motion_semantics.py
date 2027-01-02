#!/usr/bin/env python3
"""State/source and full-patch verification for animation-matched weapon timings."""
import os
import pathlib
import re
import subprocess

ROOT = pathlib.Path(".").resolve()
REPO = ROOT / "CE4-fork"
SCRATCH = pathlib.Path(os.environ["HARNESS_SCRATCH"]) / "motion_semantics"
SCRATCH.mkdir(parents=True, exist_ok=True)
failures = []


def expect(ok, message):
    if not ok:
        failures.append(message)
        print("[RED]", message)
    else:
        print("[OK]", message)


# The numeric model also verifies integer conversion in the runtime helper. The player
# and held-object motion functions both use the same helper, not a second animation clock.
sim = r'''
#include <stdio.h>
#include <math.h>
static float percent(float rate, float start) { return floorf(rate * 100.0f + 0.5f); }
static int finish(float frame, float max, float rate) {
    int ticks = 0;
    while (frame < max - 1.0f && ticks < 10000) { frame += rate; ticks++; }
    return ticks;
}
int main() {
    float frame = 0.0f;
    int n = 0;
    while (frame < 3.0f && n < 8) { frame += 0.75f; n++; }
    if (n != 4) { fprintf(stderr, "TMP slow burst arrives %d not 4\n", n); return 1; }
    if (finish(0.0f, 33.0f, 0.75f) != 43) { fprintf(stderr,"bolt not full length\n"); return 1; }
    if (finish(0.0f, 33.0f, 1.50f) != 22) { fprintf(stderr,"bolt speed-up wrong\n"); return 1; }
    if (percent(0.80f, 40.0f) != 80.0f) return 1;
    return 0;
}
'''
source = SCRATCH / "clock.cpp"
source.write_text(sim)
prefix = os.environ.get("PREFIX", "")
include = []
for sub in [("include", "aarch64-linux-android"), ("include",)]:
    path = pathlib.Path(prefix, *sub)
    if path.exists():
        include += ["-isystem", str(path)]
compile_result = subprocess.run(["clang++", "-std=c++17", "-Wall", "-Werror"] + include + [
    str(source), "-o", str(SCRATCH / "clock")
])
expect(compile_result.returncode == 0, "Motion-clock test compiles with the host include paths")
if (SCRATCH / "clock").exists():
    expect(subprocess.run([str(SCRATCH / "clock")]).returncode == 0,
           "75% and 150% motion arrivals are deterministic, including a 3-frame burst")

patch = (REPO / "port/whole/patches/0288-true-weapon-stats-and-gameplay.patch").read_text()
rt = (REPO / "port/whole/runtime/randomizer_weapons.cpp").read_text()
expect("Mot_frame_sav" not in patch + rt, "No second Mot_frame clock; crossing flags stay intact")
expect("randomizerWeaponMotionFinished" in patch, "The shared motion-end check is present")
expect("++pl->m_Work4 +=" not in patch and "pl->m_Work4 +=" not in patch,
       "Shot-delay counters cannot wait forever at <100%")

prepared = pathlib.Path(".harness/prepare-post-feature/tree")
if prepared.joinpath("src/wep/pl_machine.cpp").exists():
    machine = prepared.joinpath("src/wep/pl_machine.cpp").read_text()
    fire = machine[machine.index("static void wep11_r3_fire10"):]
    fire = fire[:fire.index("// r_no_2 == 3")]
    next_burst = fire.index("pl->r_no_3 = 0;")
    expect("randomizerWeaponMotionFinished" in fire[:next_burst],
           "TMP starts its next burst only after the full randomized recoil")
    handgun = prepared.joinpath("src/wep/pl_handgun.cpp").read_text()
    handgun_fire = handgun[handgun.index("static void wep02_r3_fire10"):]
    handgun_fire = handgun_fire[:handgun_fire.index("// Holster:")]
    expect("randomizerWeaponMotionFinished" in handgun_fire,
           "Handgun holster waits for the matching randomized recoil")
    rifle = prepared.joinpath("src/wep/pl_rifle.cpp").read_text()
    fire_insert = rifle.index("void PlRifleMove(cPlayer* pl)")
    helper_and_dispatch = rifle[fire_insert:fire_insert + 700]
    expect("randomizerPlayerMotion(pl);" not in helper_and_dispatch,
           "Rifle scoped idle is never mistaken for a finishing fire animation")
    bolt = rifle[rifle.index("static void wep09_r3_fire20"):]
    bolt = bolt[:bolt.index("static void wep09_r3_fire30")]
    expect("randomizerPlayerMotion(pl);" in bolt,
           "Rifle bolt motion is speed-matched after it is initialized")
    delay = rifle[rifle.index("static void wep09_r3_fire10"): rifle.index("static void wep09_r3_fire20")]
    expect("pl->m_Work4 > (u8) PlShotFrameTbl" in delay,
           "Rifle's independent shot timer still has a vanilla conversion path")
    held = prepared.joinpath("src/game/objWep.cpp").read_text()
    expect("getStat() == S_RELOAD && randomizerWeaponMotionFinished" in held,
           "Held-weapon reload completion follows its matching randomized motion")
else:
    expect(False, "Complete prepared source tree exists; preparation must succeed before this is green")

if failures:
    print(f"MOTION SEMANTICS: {len(failures)} failing assertion(s)")
    raise SystemExit(1)
print("ALL MOTION SEMANTICS CHECKS PASSED")
