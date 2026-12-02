#!/usr/bin/env python3
"""Regression checks for optional weapon fire/reload animation synchronization.

Set RE4_WHOLE_TREE to an existing whole_prepare output tree for a fast focused run.
Without it, the test prepares the real patched sources in a temporary directory.
"""
import importlib.util
import os
from pathlib import Path
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


def section(tree, relative, start, end):
    text = (tree / relative).read_text()
    begin = text.index(start)
    return text[begin:text.index(end, begin)]


class WeaponMotionSources(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        supplied = os.environ.get("RE4_WHOLE_TREE")
        if supplied:
            cls.tree = Path(supplied).resolve()
            cls.temp = None
            return
        cls.temp = tempfile.TemporaryDirectory(prefix="ce4-weapon-motion-")
        spec = importlib.util.spec_from_file_location(
            "whole_prepare", ROOT / "port/tools/whole_prepare.py"
        )
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        cls.tree = module.prepare(Path(cls.temp.name) / "prepared")

    @classmethod
    def tearDownClass(cls):
        if cls.temp is not None:
            cls.temp.cleanup()

    def test_striker_draw_keeps_vanilla_speed(self):
        helper = section(
            self.tree,
            "src/wep/pl_shotgun.cpp",
            "static void randomizerPlayerMotion(cPlayer* pl)",
            "static void wep07_r2_ready",
        )
        self.assertIn(
            "else if (pG->weapon_no != 8 || pl->r_no_2 != 0)",
            helper,
            "the generic 1.0 reset must not overwrite the Striker's 1.4x draw",
        )
        ready = section(
            self.tree,
            "src/wep/pl_shotgun.cpp",
            "static void wep07_r3_ready00(cPlayer* pl)\n{",
            "static void wep07_r3_ready10(cPlayer* pl)\n{",
        )
        self.assertIn("pl->Motion.Seq_speed = 1.4f;", ready)

    def test_held_model_rate_follows_virtual_motion_start(self):
        move = section(
            self.tree,
            "src/game/objWep.cpp",
            "void cObjWep::move()",
            "void cObjWep::setDisp(int level, int onoff)",
        )
        dispatch = move.index("switch (r_no_0)")
        advance = move.index("moveAll();")
        rate = move.index("re4_randomizer_weapon_motion_rate")
        self.assertGreater(
            rate,
            dispatch,
            "a weapon's moveFire/moveReload may reset Seq_speed while initializing",
        )
        self.assertLess(rate, advance, "the selected rate must apply to this frame's advance")
        sniper = section(
            self.tree,
            "src/wep09/objSniper.cpp",
            "void cObjSniper::moveFire()\n{",
            "void cObjSniper::setCartridge()",
        )
        self.assertIn("Motion.Seq_speed = 1.0f;", sniper)

    def test_rifle_shot_delay_uses_scaled_real_frames(self):
        fire = section(
            self.tree,
            "src/wep/pl_rifle.cpp",
            "static void wep09_r3_fire10(cPlayer* pl)\n{",
            "static void wep09_r3_fire20(cPlayer* pl)\n{",
        )
        self.assertIn("re4_randomizer_weapon_motion_rate", fire)
        self.assertIn("shotFrame", fire)
        self.assertIn("releaseFrame", fire)
        self.assertIn("/ motionRate", fire)
        self.assertIn("ceilf(releaseFrame)", fire)
        self.assertNotIn(
            "pl->m_Work4 > (u8) PlShotFrameTbl",
            fire,
            "an ordinary frame counter cannot follow a scaled animation directly",
        )
        self.assertNotIn("pl->m_Work4 > 10", fire)
        self.assertNotIn("pl->m_Work4 = 10;", fire)


if __name__ == "__main__":
    unittest.main()
