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
                         "src/Sscrn/ss_shop.cpp"):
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
