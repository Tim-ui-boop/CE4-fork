#!/usr/bin/env python3
"""Regression checks for crate/barrel key placement (waiting_type 2 dynamic containers).

The crateSupplies table in ItemShuffle must match the USA disc survey exactly:
dynamic breakable-container records only (item IDs 0x1001..0x1005), never a
script-checked room (SceAtItemModelPtr), and it must feed key placement.
"""
import json
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
ITEM = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java"
SURVEY = ROOT.parent / ".harness/analysis/gc_survey.json"

SCRIPTED = {0x101, 0x104, 0x108, 0x118, 0x201, 0x207, 0x209, 0x20B, 0x20D,
            0x20E, 0x222, 0x307, 0x308, 0x316, 0x31C, 0x326}


class CrateSupplyTable(unittest.TestCase):
    def setUp(self):
        self.text = ITEM.read_text()
        block = self.text[self.text.index("crateSupplies(int room)"):]
        block = block[:block.index("\n  }")]
        self.table = {}
        for m in re.finditer(r"case (0x[0-9a-fA-F]+): return new int\[\] \{([^}]*)\}", block):
            self.table[int(m.group(1), 16)] = {
                int(x.strip(), 16) for x in m.group(2).split(",") if x.strip()}

    def test_table_matches_the_disc_survey(self):
        if not SURVEY.exists():
            self.skipTest("gc_survey.json not present")
        survey = json.loads(SURVEY.read_text())
        want = {}
        for key, info in survey.items():
            if "error" in info:
                continue
            room = int(key.split("/r")[1], 16)
            if room in SCRIPTED:
                continue
            areas = {0x80 + it["no"] for it in info.get("items", [])
                     if it["held"] == 2 and (it["ctrl"] & 0xD0) == 0
                     and 0x1001 <= it["id"] <= 0x1005}
            if areas:
                want[room] = areas
        self.assertEqual(self.table, want,
                         "crateSupplies drifted from the disc survey")

    def test_only_dynamic_containers(self):
        if not SURVEY.exists():
            self.skipTest("gc_survey.json not present")
        survey = json.loads(SURVEY.read_text())
        items = {}
        for key, info in survey.items():
            if "error" in info:
                continue
            room = int(key.split("/r")[1], 16)
            items[room] = {0x80 + it["no"]: it for it in info.get("items", [])}
        for room, areas in self.table.items():
            for area in areas:
                it = items.get(room, {}).get(area)
                self.assertIsNotNone(it, "r%03x area 0x%02x missing" % (room, area))
                self.assertIn(it["id"], (0x1001, 0x1002, 0x1003, 0x1004, 0x1005))
                self.assertEqual(it["held"], 2)
                self.assertEqual(it["ctrl"] & 0xD0, 0)

    def test_key_placement_uses_crate_slots(self):
        # Route key placement now uses the any-source tables; every dynamic container is a
        # keyContainers area too, and the old crate helper stays for door-free callers.
        self.assertIn("crateSupplies(room)", self.text)
        self.assertIn("isCrateSlot", self.text)
        self.assertIn("for (int index : keyContainers(room))", self.text)
        self.assertIn("for (int index : keyPickups(room))", self.text)
        self.assertIn("allowedKeyRooms(route, ks, accessible)", self.text)


if __name__ == "__main__":
    unittest.main()
