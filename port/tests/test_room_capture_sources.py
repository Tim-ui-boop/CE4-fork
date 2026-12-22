#!/usr/bin/env python3
"""Regression checks for the read-only Room Capture recorder (patch 0292).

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


class RoomCaptureSources(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        supplied = os.environ.get("RE4_WHOLE_TREE")
        if supplied:
            cls.tree = Path(supplied).resolve()
            cls.temp = None
            return
        cls.temp = tempfile.TemporaryDirectory(prefix="ce4-room-capture-")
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

    def test_patch_hooks_are_observe_only(self):
        # Every hook site must only call a re4_capture_* function and never write
        # game state. The patch's only assignments are the new locals it introduces
        # to report prices (`cap_before`/`cap_price`, also in Merchant::buyup);
        # no game field may be assigned on a capture line.
        for relative in ("src/game/sce_com.cpp", "src/game/em_set.cpp",
                         "src/game/stage.cpp", "src/game/em_sub.cpp",
                         "src/game/sce_at.cpp", "src/game/merchant.cpp",
                         "src/game/objSubWep.cpp", "src/Sscrn/ss_shop.cpp"):
            text = (self.tree / relative).read_text()
            for lineno, line in enumerate(text.splitlines(), 1):
                if "re4_capture_buy(" in line and "extern" not in line:
                    # The buy hook: the only legal write is the new local above.
                    self.assertIn("cap_before = (int) pG->peseta", line)
                    continue
                if "re4_capture_sell(" in line and "extern" not in line:
                    # The buyup hook: the only legal writes are the new locals above.
                    self.assertIn("*pocket += cap_price", line)
                    self.assertIn("cap_before = *pocket", line)
                    continue
                if "re4_capture_" in line and "extern" not in line:
                    self.assertNotIn("=", line.split("re4_capture_")[0],
                                     f"{relative}:{lineno} writes before capture call: {line}")

    def test_count_gate_records_matched_and_counted(self):
        body = section(self.tree, "src/game/sce_com.cpp",
                       "int SceCountEmAlive(int em_id, int em_id_end)",
                       "// Destroys every living enemy")
        self.assertIn("matched++", body)
        self.assertIn("re4_capture_count_alive(em_id, em_id_end, matched, cnt)", body)
        self.assertIn("return cnt;", body)

    def test_door_records_destination_after_override(self):
        body = section(self.tree, "src/game/sce_at.cpp",
                       "int sceAtFunc_door(SCE_AT_DATA* w, cModel* pModel)",
                       "// Type 2 handler")
        override = body.index("re4_randomizer_door_override")
        record = body.index("re4_capture_door", override)
        self.assertLess(override, record)
        # The recorded destination is the fields after the override, not the vanilla door.
        self.assertIn("pG->Stage_next", body[record:record + 400])

    def test_item_setup_records_before_randomizer_overrides(self):
        body = section(self.tree, "src/game/sce_at.cpp",
                       "void sceAtSetItem(SCE_AT_ITEM* w)",
                       "/* PORT (patch 0195)")
        self.assertIn("re4_capture_item_setup", body)
        self.assertLess(body.index("re4_capture_item_setup"),
                        body.index("re4_randomizer_item_override"))
        # The dealt item is recorded again after the override (crate keys, PC loot,
        # crest rewards, bonus ammo), with the disc item kept for the comparison.
        override = body.index("re4_randomizer_item_override")
        self.assertIn("re4_capture_item_final", body[override:])
        self.assertLess(body.index("cap_item_id ="), override)
        self.assertIn("cap_item_id, cap_item_num", body[override:])

    def test_door_records_vanilla_and_dealt_destination(self):
        body = section(self.tree, "src/game/sce_at.cpp",
                       "int sceAtFunc_door(SCE_AT_DATA* w, cModel* pModel)",
                       "// Type 2 handler")
        override = body.index("re4_randomizer_door_override")
        record = body.index("re4_capture_door", override)
        # The vanilla destination is saved before the override and passed beside it.
        self.assertIn("cap_van_stage = (int) pG->Stage_next", body[:override])
        self.assertIn("cap_van_stage, cap_van_room, cap_van_part", body[record:])

    def test_platform_library_hooks_must_stay_in_main(self):
        # libre4_platform (enemy_sound.cpp, randomizer_weapons.cpp) is linked below
        # libre4_main, which owns the recorder. A capture call there fails to link on CI.
        for name in ("randomizer_weapons.cpp", "enemy_sound.cpp"):
            text = (ROOT / "port/whole/runtime" / name).read_text()
            self.assertNotIn("re4_capture_", text, name)
        recorder = (ROOT / "port/whole/runtime/room_capture.cpp").read_text()
        self.assertNotIn("re4_capture_weapon", recorder)
        self.assertNotIn("re4_capture_sound", recorder)
        cmake = (ROOT / "port/whole/CMakeLists.txt").read_text()
        self.assertLess(cmake.index("add_library(re4_main SHARED"),
                        cmake.index("target_link_libraries(re4_main PUBLIC re4_platform"))

    def test_new_features_report_to_the_journal(self):
        egg = (ROOT / "port/whole/runtime/egg_hatch.cpp").read_text()
        self.assertIn("re4_capture_egg(", egg)
        self.assertIn("re4_capture_egg_dynamite(", egg)
        self.assertIn('"enemies"', egg)
        self.assertIn('"dynamite"', egg)
        grenade = (self.tree / "src/game/objSubWep.cpp").read_text()
        self.assertIn("re4_capture_grenade_init(", grenade)
        self.assertIn("re4_capture_grenade_impact(", grenade)
        self.assertIn("re4_capture_grenade_fuse(", grenade)

    def test_header_copies_config_and_sidecars(self):
        recorder = (ROOT / "port/whole/runtime/room_capture.cpp").read_text()
        self.assertIn("dumpConfigFile", recorder)
        self.assertIn("randomizer/config.txt", recorder)
        self.assertIn('emitf("CFG %s", p)', recorder)
        self.assertIn('emitf("SIDE %s size %lld mtime %lld"', recorder)
        self.assertIn('emitf("SIDE enemies/active seed %s"', recorder)
        self.assertIn('emitf("PLAYER r%03x pl_type %u stand_in %d leon_costume %d weapon_no 0x%02x"',
                      recorder)
        self.assertIn('emitf("ITEM-FIN r%03x', recorder)
        self.assertIn('emitf("DOOR r%03x area 0x%02x key %d locked %d ashley_blocked %d vanilla s%d',
                      recorder)
        self.assertIn('emitf("EGG hatch r%03x', recorder)
        self.assertIn('emitf("GRENADE throw r%03x', recorder)
        # Merchant peseta change lines keep the run's currency trace.

    def test_merchant_snapshots_and_transactions(self):
        merch = (self.tree / "src/game/merchant.cpp").read_text()
        self.assertIn("re4_capture_merchant_init", merch)
        self.assertGreaterEqual(merch.count("re4_capture_merchant_stock("), 3)
        self.assertIn("re4_capture_sell(", merch)
        shop = (self.tree / "src/Sscrn/ss_shop.cpp").read_text()
        self.assertIn("re4_capture_buy(", shop)
        # Tune-ups are reported from the Sscrn shop module at the existing log site.
        self.assertIn("re4_capture_tune(", shop)

    def test_recorder_is_registered_and_off_by_default(self):
        cmake = (ROOT / "port/whole/CMakeLists.txt").read_text()
        self.assertIn("runtime/room_capture.cpp", cmake)
        recorder = (ROOT / "port/whole/runtime/room_capture.cpp").read_text()
        self.assertIn('re4_randomizer_config_int("capture", 0)', recorder)
        self.assertIn("randomizer-capture.txt", recorder)
        header = (ROOT / "port/whole/runtime/re4_runtime.h").read_text()
        self.assertIn("re4_capture_on", header)


if __name__ == "__main__":
    unittest.main()
