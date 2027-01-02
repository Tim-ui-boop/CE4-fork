#!/usr/bin/env python3
"""Generate the deliberately small, opt-in experimental weapon-motion hunks.

No state-transition changes. When weapons_motion_experiment is OFF (the default),
the native helper returns 1.0 and player/held-model animation timing stays vanilla.
When enabled, existing shot-frame behavior remains and the selected fire/reload
animations also run at the chosen 75-150% speed. This needs phone playtesting.
"""
from pathlib import Path
import os
import shutil
import subprocess

scratch = Path(os.environ["HARNESS_SCRATCH"])
base = scratch / "ce4prepare2/tree"
before = scratch / "motion-before"
after = scratch / "motion-after"
for directory in (before, after):
    assert directory.parent == scratch and directory.name in {"motion-before", "motion-after"}
    if directory.exists():
        shutil.rmtree(directory)
    shutil.copytree(base, directory)

helper = '''extern "C" float re4_randomizer_weapon_motion_rate(int wep_no, int lv, int is_reload);
static void randomizerPlayerMotion(cPlayer* pl)
{
    if (pl->r_no_2 == 2 || pl->r_no_2 == 4) {
        int lv = pl->r_no_2 == 4 ? pG->weapon_lv_reload : pG->weapon_lv_speed;
        pl->Motion.Seq_speed = re4_randomizer_weapon_motion_rate(
            pG->weapon_no, lv, pl->r_no_2 == 4);
    } else {
        pl->Motion.Seq_speed = 1.0f;
    }
}
'''

for name, anchor, function in (
    ("pl_handgun.cpp", "static void wep02_r2_ready", "PlHandgunMove"),
    ("pl_machine.cpp", "static void wep11_r2_ready", "PlMachineMove"),
    ("pl_rifle.cpp", "static void wep09_r2_ready", "PlRifleMove"),
    ("pl_shotgun.cpp", "static void wep07_r2_ready", "PlShotgunMove"),
):
    path = after / "src/wep" / name
    text = path.read_text()
    assert anchor in text, name
    text = text.replace(anchor, helper + "\n" + anchor, 1)
    marker = "void " + function + "(cPlayer* pl)\n{\n"
    assert marker in text, name
    text = text.replace(marker, marker + "    randomizerPlayerMotion(pl);\n", 1)
    path.write_text(text)

path = after / "src/game/objWep.cpp"
text = path.read_text()
include = '#include "em_sub.h"\n'
assert include in text
text = text.replace(include, include + 'extern "C" float re4_randomizer_weapon_motion_rate(int wep_no, int lv, int is_reload);\n', 1)
marker = "void cObjWep::move()\n{\n"
assert marker in text
addition = '''    if (r_no_0 == S_FIRE || r_no_0 == S_RELOAD) {
        Motion.Seq_speed = re4_randomizer_weapon_motion_rate(
            pG->weapon_no, r_no_0 == S_RELOAD ? pG->weapon_lv_reload : pG->weapon_lv_speed,
            r_no_0 == S_RELOAD);
    } else {
        Motion.Seq_speed = 1.0f;
    }
'''
text = text.replace(marker, marker + addition, 1)
path.write_text(text)

patch = []
for rel in ["src/game/objWep.cpp", "src/wep/pl_handgun.cpp", "src/wep/pl_machine.cpp", "src/wep/pl_rifle.cpp", "src/wep/pl_shotgun.cpp"]:
    result = subprocess.run([
        "diff", "-u", "--label", "a/" + rel, "--label", "b/" + rel,
        str(before / rel), str(after / rel)
    ], capture_output=True, text=True)
    if result.returncode == 1:
        patch.append(result.stdout)
    elif result.returncode != 0:
        raise RuntimeError(result.stderr)
(scratch / "motion-hunks.patch").write_text("".join(patch))
print("Generated the five minimal opt-in experimental motion hunks")
