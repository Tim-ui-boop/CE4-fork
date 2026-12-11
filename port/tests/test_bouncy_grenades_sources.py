#!/usr/bin/env python3
"""Regression checks for Bouncy Player Grenades (patch 0293).

The prepared whole tree is the authority for native behavior. Launcher checks
cover the matching immutable settings snapshot and immediate config mirror.
Set RE4_WHOLE_TREE to an existing whole_prepare output for a focused run.
"""
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
PATCH = ROOT / "port/whole/patches/0293-bouncy-grenades.patch"
RUNTIME = ROOT / "port/whole/runtime/bouncy_grenades.cpp"
CMAKE = ROOT / "port/whole/CMakeLists.txt"
JAVA_ENEMY = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java"
JAVA_UI = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/RandomizerUi.java"
README = ROOT / "README.md"


def read_optional(path):
    return path.read_text(encoding="utf-8") if path.is_file() else ""


def section(text, start, end):
    begin = text.index(start)
    return text[begin:text.index(end, begin)]


class BouncyGrenadeSources(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        supplied = os.environ.get("RE4_WHOLE_TREE")
        if supplied:
            cls.tree = Path(supplied).resolve()
            cls.temp = None
        else:
            cls.temp = tempfile.TemporaryDirectory(prefix="ce4-bouncy-grenades-")
            out = Path(cls.temp.name) / "prepared"
            proc = subprocess.run(
                [sys.executable, str(ROOT / "port/tools/whole_prepare.py"), "--out", str(out)],
                capture_output=True, text=True)
            if proc.returncode != 0:
                raise AssertionError(f"whole_prepare failed:\n{proc.stdout}\n{proc.stderr}")
            cls.tree = out / "tree"
        cls.obj = (cls.tree / "src/game/objSubWep.cpp").read_text(encoding="utf-8")
        cls.patch = read_optional(PATCH)
        cls.runtime = read_optional(RUNTIME)
        cls.cmake = CMAKE.read_text(encoding="utf-8")
        cls.enemy = JAVA_ENEMY.read_text(encoding="utf-8")
        cls.ui = JAVA_UI.read_text(encoding="utf-8")
        cls.readme = README.read_text(encoding="utf-8")

    @classmethod
    def tearDownClass(cls):
        if cls.temp is not None:
            cls.temp.cleanup()

    def assert_native_files(self):
        self.assertTrue(PATCH.is_file(), "missing ordered patch 0293-bouncy-grenades.patch")
        self.assertTrue(RUNTIME.is_file(), "missing native runtime/bouncy_grenades.cpp")

    def test_native_default_off_gate_and_registration(self):
        self.assert_native_files()
        self.assertIn('re4_randomizer_config_int("bouncy_grenades", 0)', self.runtime)
        self.assertIn("runtime/bouncy_grenades.cpp", self.cmake)
        self.assertIn('extern "C" int re4_bouncy_grenades_enabled(void);', self.obj)
        self.assertIn('extern "C" int re4_bouncy_grenade_fuse_frames(void);', self.obj)

    def test_native_fuse_seconds_clamped_and_measured_fps(self):
        self.assert_native_files()
        self.assertIn('re4_randomizer_config_int("bouncy_grenade_fuse_seconds", 5)', self.runtime)
        self.assertIn("if (seconds < 1) seconds = 1;", self.runtime)
        self.assertIn("if (seconds > 10) seconds = 10;", self.runtime)
        self.assertIn("pG->Frame_cnt", self.runtime)
        self.assertIn("re4_add_frame_hook", self.runtime)
        self.assertIn("int bouncyFuseFramesAtFps(int seconds, int fps)", self.runtime)
        self.assertIn("if (fps < 15 || fps > 240) fps = 30;", self.runtime)
        self.assertIn("return seconds * fps;", self.runtime)

    def test_native_launch_multiplier_only_player_grenades(self):
        self.assert_native_files()
        init = section(self.obj, "int cSubWep::init(Vec* angS, f32 rx)", "// Throw velocity in world space")
        self.assertIn("if (type <= 2 && re4_bouncy_grenades_enabled())", init)
        self.assertIn("PSVECScale(&spd, &spd, 1.5f);", init)
        speed = section(self.obj, "void setThrowSpeed(Vec* spd, f32 rx)", "// A thrown sub weapon")
        self.assertNotIn("re4_bouncy", speed)

    def test_native_hand_keeps_vanilla_fuse_and_contact_damage(self):
        self.assert_native_files()
        init = section(self.obj, "int cSubWep::init(Vec* angS, f32 rx)", "// Throw velocity in world space")
        timers = section(init, "setThrowSpeed(&spd, rx);", "return 1;")
        hand = section(timers, "case 0:", "case 1:")
        self.assertIn("timer = 45;", hand)
        move = section(self.obj, "void cSubWep::moveNormal()", "// Under water:")
        self.assertIn("if (type == 0 || (type <= 2 && re4_bouncy_grenades_enabled()))", move)
        flight = section(self.obj, "void cSubWep::addSpeed()", "// Reflects the speed")
        self.assertIn("if (type == 0 && re4_bouncy_grenades_enabled())", flight)
        self.assertIn("PlWepHitCheck2(0, &old, &pos, 0x10, 3, 6000.0f);", flight)

    def test_native_bounce_retention_and_floor_rebound(self):
        self.assert_native_files()
        bounce = section(self.obj, "void cSubWep::bounce(Vec* norm)", "// Effect surface type")
        self.assertIn("const bool bouncy = type <= 2 && re4_bouncy_grenades_enabled();", bounce)
        self.assertIn("const f32 rate = bouncy ? 0.98f : 0.5f;", bounce)
        self.assertIn("if (bouncy && norm->y > lim)", bounce)
        self.assertIn("const f32 rebound = len * rate * 0.5f;", bounce)
        self.assertIn("spd.y = rebound;", bounce)

    def test_native_incendiary_flash_ricochet_without_early_destroy(self):
        self.assert_native_files()
        bounce = section(self.obj, "void cSubWep::bounce(Vec* norm)", "// Effect surface type")
        trigger = section(bounce, "if (bouncy && type != 0)", "if (norm->y > lim)")
        self.assertIn("impactSpeed > 25.0f", trigger)
        self.assertIn("explode();", trigger)
        self.assertIn("return;", trigger)
        self.assertNotIn("scrAdjust();", trigger)
        self.assertNotIn("ObjMgr.destroy", trigger)
        self.assertIn("const f32 impactSpeed = -(spd.x * norm->x + spd.y * norm->y + spd.z * norm->z);", bounce)
        self.assertIn("re4_egg_hatch(&pos, type);", self.obj)

    def test_launcher_defaults_snapshot_and_preferences(self):
        self.assertIn("boolean bouncyGrenades = false;", self.enemy)
        self.assertIn("int bouncyGrenadeFuseSeconds = 5;", self.enemy)
        self.assertIn("bouncyGrenades = s.bouncyGrenades;", self.enemy)
        self.assertIn("bouncyGrenadeFuseSeconds = s.bouncyGrenadeFuseSeconds;", self.enemy)
        self.assertIn('randPrefs.getBoolean("pcBouncyGrenades", false)', self.ui)
        self.assertIn('randPrefs.getInt("pcBouncyGrenadeFuseSeconds", 5)', self.ui)
        self.assertIn('.putBoolean("pcBouncyGrenades", pc.bouncyGrenades)', self.ui)
        self.assertIn('.putInt("pcBouncyGrenadeFuseSeconds", pc.bouncyGrenadeFuseSeconds)', self.ui)

    def test_launcher_immediate_mirror_preserves_other_config(self):
        self.assertIn("bouncy_grenades.txt", self.enemy)
        self.assertIn("enabled=", self.enemy)
        self.assertIn("fuse_seconds=", self.enemy)
        mirror = section(self.enemy, "static void setBouncyGrenades", "private static int deleteTree")
        self.assertIn('line.startsWith("bouncy_grenades=")', mirror)
        self.assertIn('line.startsWith("bouncy_grenade_fuse_seconds=")', mirror)
        self.assertIn("sb.append(line).append", mirror)
        generated = section(self.enemy, "static void writeConfigAndSeedLog", "private static int rollExtras")
        self.assertIn('c.append("bouncy_grenades=")', generated)
        self.assertIn('c.append("bouncy_grenade_fuse_seconds=")', generated)

    def test_launcher_controls_bounds_presets_and_turn_off(self):
        self.assertIn("Bouncy Grenades", self.ui)
        self.assertIn("keepBouncyGrenades", self.ui)
        self.assertIn("keepBouncyFuseSeconds", self.ui)
        self.assertIn("if (pc.bouncyGrenadeFuseSeconds > 1)", self.ui)
        self.assertIn("if (pc.bouncyGrenadeFuseSeconds < 10)", self.ui)
        self.assertIn("pc.bouncyGrenades = false;", self.ui)
        self.assertIn("bouncyBox.setChecked(false);", self.ui)
        self.assertIn("savePc.run();", self.ui)

    def test_launcher_documentation_names_repeat_effects_and_test_limit(self):
        self.assertIn("Bouncy Grenades", self.readme)
        self.assertIn("ricochet", self.readme.lower())
        self.assertIn("phone", self.readme.lower())


if __name__ == "__main__":
    unittest.main()
