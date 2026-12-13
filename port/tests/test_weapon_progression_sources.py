#!/usr/bin/env python3
"""Static source contracts for the unified weapon progression integration."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class WeaponProgressionSources(unittest.TestCase):
    def test_patch_has_versioned_progression_and_exclusive_path(self):
        patch = (ROOT / "port/whole/patches/0302-unified-weapon-progression.patch").read_text()
        for token in ("weapons_progression", "re4_randomizer_weapon_progression",
                      "re4_randomizer_weapon_exclusive_capacity", "re4_randomizer_weapon_reload_frame",
                      "WeaponId2MaxLevel", "level_ext_tompson", "PlReloadSpeedTbl"):
            self.assertIn(token, patch)

    def test_ui_writes_version_and_independent_stat_switches(self):
        ui = (ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/WeaponStatsShuffle.java").read_text()
        self.assertIn("d.randSpeed = o.randSpeed;", ui)
        self.assertIn("d.randReload = o.randReload;", ui)
        self.assertIn("weapons_progression=2", ui)

    def test_special_triggers_remain_native(self):
        mine = (ROOT / "src/game/emmine.cpp").resolve().read_text()
        self.assertIn("w->Lv = pG->weapon_lv_power", mine)
        self.assertIn("SetMine", mine)


if __name__ == "__main__":
    unittest.main()
