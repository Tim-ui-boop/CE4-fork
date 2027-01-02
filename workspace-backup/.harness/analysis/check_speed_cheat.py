"""Static wiring check for the Leon movement-speed cheat.

    python3 .harness/analysis/check_speed_cheat.py

Only the English strings file is required; the player asked to skip other locales.
"""
import pathlib
import sys

REPO = pathlib.Path("CE4-fork")
APP = REPO / "port/android-decomp/app/src/main"
core_api = (REPO / "port/whole/runtime/core_api.cpp").read_text()
cheats = (REPO / "port/whole/runtime/cheats.cpp").read_text()
runtime_h = (REPO / "port/whole/runtime/re4_runtime.h").read_text()
patch = (REPO / "port/whole/patches/0278-leon-speed-move-only.patch")
menu = (APP / "java/com/ast/re4decomp/CoreMenu.java").read_text()
activity = (APP / "java/com/ast/re4decomp/CoreActivity.java").read_text()
strings = (APP / "res/values/strings_ingame.xml").read_text()

problems = []


def need(ok, what):
    if not ok:
        problems.append(what)


need("what > 14" in core_api or "what <= 14" in core_api,
     "core_api.cpp must accept cheat actions 11..14")
need("case 11:" in cheats or "what >= 11" in cheats, "cheats.cpp needs action 11")
need("case 14:" in cheats or "what <= 14" in cheats, "cheats.cpp needs action 14")
need("gSpeedLevel" in cheats, "cheats.cpp needs an atomic speed level")
need("DBG_KAIOUKEN" in cheats and "PlKaiou" in cheats, "cheats.cpp must drive the built-in speed mode")
need("applySpeed(" in cheats, "cheats.cpp must re-apply the speed level every frame")
need("re4_speed_set_level" in cheats and "re4_speed_set_level" in runtime_h
     and "re4_speed_set_level" in core_api,
     "speed actions must take the direct setter path, not the one-frame cheat queue")
apply_body = cheats.split("void applySpeed()", 1)[-1].split("void apply(int wanted)", 1)[0]
need("pl_type != 0 && !standIn()" in apply_body, "applySpeed must be Leon-only")
need(patch.is_file(), "the generated movement-only patch is missing")
if patch.is_file():
    guard = patch.read_text()
    need("r_no_0 == 0" in guard and "r_no_1 <= 5" in guard,
         "the patch must restrict repeats to walk/back/run/turn states (r_no_1 <= 5)")
need("leonSpeedChanged" in menu and "selector(" in menu,
     "CoreMenu needs a 4-step speed selector")
need("LEON_SPEED_LEVEL" in activity and "cheatAction(11 +" in activity,
     "CoreActivity must store and send the speed level")
need("RE4_LEON_SPEED" not in activity, "the no-op RE4_LEON_SPEED startup skip must be removed")
for key in ("ingame_cheat_speed", "ingame_speed_off", "ingame_speed_2x",
            "ingame_speed_3x", "ingame_speed_4x", "ingame_cheat_speed_help"):
    need('name="%s"' % key in strings, "English strings need %s" % key)

if problems:
    print("speed cheat wiring INCOMPLETE:")
    for p in problems:
        print(" -", p)
    sys.exit(1)
print("speed cheat wiring OK")
