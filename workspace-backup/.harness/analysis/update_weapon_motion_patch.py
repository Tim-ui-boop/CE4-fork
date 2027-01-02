#!/usr/bin/env python3
"""Rebuild only the three focused weapon-motion sections of patch 0265."""
from pathlib import Path
import os
import re
import shutil
import subprocess

ROOT = Path(".").resolve()
REPO = ROOT / "CE4-fork"
SCRATCH = Path(os.environ["HARNESS_SCRATCH"])
BEFORE = SCRATCH / "weapon-motion-before/tree"
AFTER = SCRATCH / "weapon-motion-after"
ORIGINAL = SCRATCH / "weapon-motion-original"
PATCH = REPO / "port/whole/patches/0288-true-weapon-stats-and-gameplay.patch"
TARGETS = [
    "src/game/objWep.cpp",
    "src/wep/pl_rifle.cpp",
    "src/wep/pl_shotgun.cpp",
]

for directory in (AFTER, ORIGINAL):
    assert directory.parent == SCRATCH
    if directory.exists():
        shutil.rmtree(directory)
shutil.copytree(BEFORE, AFTER)
ORIGINAL.mkdir()

patch_text = PATCH.read_text()
parts = re.split(r"(?m)(?=^--- a/)", patch_text)
sections = {}
for part in parts[1:]:
    relative = part.splitlines()[0].removeprefix("--- a/")
    sections[relative] = part

# Recover each file's pre-0265 form by reversing only its existing section.
for relative in TARGETS:
    target = ORIGINAL / relative
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(BEFORE / relative, target)
    section_file = SCRATCH / ("reverse-" + target.name + ".patch")
    section_file.write_text(sections[relative])
    subprocess.run(
        ["patch", "-R", "-p1", "--silent", "-d", str(ORIGINAL), "-i", str(section_file)],
        check=True,
    )

# The held model can reset its speed inside moveFire/moveReload. Select the rate
# after that virtual initialization but before this frame's motion advance.
path = AFTER / "src/game/objWep.cpp"
text = path.read_text()
rate_block = """    if (r_no_0 == S_FIRE || r_no_0 == S_RELOAD) {
        Motion.Seq_speed = re4_randomizer_weapon_motion_rate(
            pG->weapon_no, r_no_0 == S_RELOAD ? pG->weapon_lv_reload : pG->weapon_lv_speed,
            r_no_0 == S_RELOAD);
    } else {
        Motion.Seq_speed = 1.0f;
    }
"""
assert text.count(rate_block) == 1
text = text.replace(rate_block, "", 1)
anchor = """    case 5:
        moveDrop();
        break;
    }
    moveAll();
"""
assert text.count(anchor) == 1
text = text.replace(
    anchor,
    """    case 5:
        moveDrop();
        break;
    }
""" + rate_block + "    moveAll();\n",
    1,
)
path.write_text(text)

# The Striker alone draws at 1.4x. Its ready routine owns that speed and already
# restores 1.0 on every exit, so the generic non-fire/reload reset must skip it.
path = AFTER / "src/wep/pl_shotgun.cpp"
text = path.read_text()
old = """    } else {
        pl->Motion.Seq_speed = 1.0f;
    }
}

static void wep07_r2_ready"""
new = """    } else if (pG->weapon_no != 8 || pl->r_no_2 != 0) {
        pl->Motion.Seq_speed = 1.0f;
    }
}

static void wep07_r2_ready"""
assert text.count(old) == 1
path.write_text(text.replace(old, new, 1))

# m_Work4 advances once per game frame, unlike Motion.Seq_frame. Convert the
# vanilla animation-frame thresholds to real frames using the same selected rate.
path = AFTER / "src/wep/pl_rifle.cpp"
text = path.read_text()
start = text.index("static void wep09_r3_fire10(cPlayer* pl)\n{")
end = text.index("static void wep09_r3_fire20(cPlayer* pl)\n{", start)
old_function = text[start:end]
new_function = """static void wep09_r3_fire10(cPlayer* pl)
{
    cPlWep* w;
    f32 motionRate;
    f32 shotFrame;
    f32 releaseFrame;

    pl->motionMove();
    pl->m_Work4 = pl->m_Work4 + 1;   // reference store: the pG load stays below it
    w = pl->Wep;
    motionRate = re4_randomizer_weapon_motion_rate(pG->weapon_no, pG->weapon_lv_speed, 0);
    shotFrame = PlShotFrameTbl[pG->weapon_no][pG->weapon_lv_speed] / motionRate;
    releaseFrame = 10.0f / motionRate;
    if ((f32) pl->m_Work4 > shotFrame) {
        if (pG->weapon_no != 9 || w->m_pWep->bulletNum() == 0) {
            pl->setRno(0, 6, 1, 0);
            pl->m_Work4 = (int) ceilf(releaseFrame);
        } else {
            pl->r_no_3 = 2;
        }
    } else if (pG->weapon_no != 9 && (f32) pl->m_Work4 > releaseFrame && joyKamae() == 0) {
        pl->setRno(0, 6, 3, 0);
        pl->m_Work0 = 0;
    }
}

// fire step 2 (bolt-action): leave the scope (saveScopeParam so it can be restored), show the
// scope glass again and start the bolt-cycle motion 0x1B; the weapon object plays its own (mode 2).
"""
path.write_text(text[:start] + new_function + text[end:])
assert "pl->m_Work4 > (u8) PlShotFrameTbl" in old_function

# Replace complete file sections so all hunk counts and context come from diff.
new_sections = {}
for relative in TARGETS:
    result = subprocess.run(
        [
            "diff", "-u", "--label", "a/" + relative, "--label", "b/" + relative,
            str(ORIGINAL / relative), str(AFTER / relative),
        ],
        capture_output=True,
        text=True,
    )
    if result.returncode != 1:
        raise RuntimeError(f"expected one changed diff for {relative}: {result.stderr}")
    new_sections[relative] = result.stdout

output = [parts[0]]
for part in parts[1:]:
    relative = part.splitlines()[0].removeprefix("--- a/")
    output.append(new_sections.get(relative, part))
result_text = "".join(output)
result_text = re.sub(r"(?m)^\+[ \t]+$", "+", result_text)
PATCH.write_text(result_text)
print("Updated objWep, rifle, and shotgun sections in patch 0265")
