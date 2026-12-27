#!/usr/bin/env python3
"""Regression checks for any-source route key placement (owner rule 2026-12-27).

With Doors & Rooms on a key item may use ANY obtainable item source inside the per-key
allowed rooms: loose pickups, shoot-down/dropped items, breakable containers and (when
enemy key drops are allowed) enemy-held items. keyPickups/keyContainers in ItemShuffle
must match the USA disc survey + decomp script references exactly, and the route key
loop must feed them from the allowed room set.
"""
import json
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
ITEM = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java"
SURVEY = ROOT.parent / ".harness/analysis/gc_survey.json"

RESERVED = {
    0x100: {0x81}, 0x104: {0x8F, 0x90}, 0x105: {0x8E}, 0x10C: {0x80},
    0x10F: {0x81, 0x84, 0x89}, 0x11D: {0x80}, 0x11E: {0x8F}, 0x11F: {0x80},
    0x201: {0x80}, 0x203: {0x8A}, 0x206: {0x82}, 0x209: {0x82, 0x8B},
    0x20B: {0x80, 0x81}, 0x20D: {0x80, 0x82, 0x8B}, 0x20E: {0x80, 0x85, 0x89},
    0x212: {0x81}, 0x216: {0x80}, 0x219: {0x84}, 0x21A: {0x80}, 0x21B: {0x80},
    0x222: {0x80}, 0x223: {0x80}, 0x305: {0x84, 0x85}, 0x307: {0x80},
    0x309: {0x80, 0x83}, 0x31C: {0x80, 0x81}, 0x327: {0x8E},
}
EXCLUDED_IDS = {
    0x3B, 0x3C, 0x8B, 0xA7, 0xA3, 0x6F, 0x6E, 0x7B, 0x82, 0x8D, 0x83, 0x74,
    0xA4, 0xA5, 0x69, 0x3A, 0x1D, 0x0F, 0x39, 0x1E, 0x1F,
    0xC3, 0x84, 0x85, 0x86, 0x87, 0x88, 0x8C, 0x3D, 0xC4, 0x80,
    0x89, 0x8A, 0xA2, 0x92,
}


def java_table(text, name):
    block = text[text.index("static int[] %s(int room)" % name):]
    block = block[:block.index("\n  }")]
    table = {}
    for m in re.finditer(r"case (0x[0-9a-fA-F]+): return new int\[\] \{([^}]*)\}", block):
        table[int(m.group(1), 16)] = {
            int(x.strip(), 16) for x in m.group(2).split(",") if x.strip()}
    return table


def scripted_areas():
    out = {}
    pattern = re.compile(r"SceAtItemModelPtr\(\s*(0[xX][0-9a-fA-F]+|\d+)\s*\)")
    for path in sorted((ROOT / "src").glob("st*/r*.cpp")):
        room = int(path.stem[1:], 16)
        for m in pattern.finditer(path.read_text(errors="ignore")):
            out.setdefault(room, set()).add(int(m.group(1), 0))
    return out


def survey_items():
    data = json.loads(SURVEY.read_text())
    rooms = {}
    for key, info in data.items():
        if "error" in info:
            continue
        stage, rn = key.split("/")
        room = (int(stage[2:]) << 8) | int(rn[1:], 16)
        rooms[room] = info.get("items", [])
    return rooms


class KeySourceTables(unittest.TestCase):
    def setUp(self):
        self.text = ITEM.read_text()
        self.pickups = java_table(self.text, "keyPickups")
        self.containers = java_table(self.text, "keyContainers")
        if not SURVEY.exists():
            self.skipTest("gc_survey.json not present")
        self.rooms = survey_items()
        self.scripted = scripted_areas()

    def test_tables_match_the_disc_survey(self):
        pickups, containers = {}, {}
        for room, items in self.rooms.items():
            if not 0x100 <= room <= 0x33F:
                continue
            banned = RESERVED.get(room, set()) | self.scripted.get(room, set())
            for it in items:
                area = 0x80 | it["no"]
                if area in banned or it["id"] == 0 or it["id"] in EXCLUDED_IDS:
                    continue
                if it["held"] == 0:
                    pickups.setdefault(room, set()).add(area)
                elif it["held"] == 2:
                    containers.setdefault(room, set()).add(area)
        self.assertEqual(self.pickups, pickups)
        self.assertEqual(self.containers, containers)

    def test_tables_exclude_reserved_scripted_and_progression(self):
        for table in (self.pickups, self.containers):
            for room, areas in table.items():
                self.assertTrue(0x100 <= room <= 0x33F, "extra-mode room r%03x" % room)
                for area in areas:
                    self.assertNotIn(area, RESERVED.get(room, set()),
                                     "reserved r%03x:0x%02x" % (room, area))
                    self.assertNotIn(area, self.scripted.get(room, set()),
                                     "scripted r%03x:0x%02x" % (room, area))
                    rec = [it for it in self.rooms[room] if (0x80 | it["no"]) == area]
                    self.assertEqual(len(rec), 1)
                    self.assertNotEqual(rec[0]["id"], 0)
                    self.assertNotIn(rec[0]["id"], EXCLUDED_IDS)

    def test_every_crate_and_floor_supply_is_a_key_source(self):
        crates = java_table(self.text, "crateSupplies")
        block = self.text[self.text.index("floorSupplies(int room)"):]
        block = block[:block.index("\n  }")]
        floors = {}
        for m in re.finditer(r"case (0x[0-9a-fA-F]+): return new int\[\] \{([^}]*)\}", block):
            floors[int(m.group(1), 16)] = {
                int(x.strip(), 16) for x in m.group(2).split(",") if x.strip()}
        for room, areas in crates.items():
            if room > 0x33F:
                continue
            self.assertLessEqual(areas, self.containers.get(room, set()),
                                 "crate r%03x missing from keyContainers" % room)
        for room, areas in floors.items():
            self.assertLessEqual(areas, self.pickups.get(room, set()),
                                 "floor r%03x missing from keyPickups" % room)

    def test_route_key_loop_uses_all_sources_and_enemy_rooms(self):
        # Owner rule: the only room restriction is the key's accessible set (rooms reachable
        # before its own door/puzzle); there are no per-key room lists or use-room pins.
        self.assertNotIn("allowedKeyRooms", self.text)
        self.assertIn("Set<Integer> allowed = accessible;", self.text)
        self.assertIn("case 0x8B: accessible = route.beforeGate(0x11E, 1); break;", self.text)
        self.assertIn("case 0x7B: accessible = route.beforePuzzle(0x21A); break;", self.text)
        self.assertIn("for (int index : keyPickups(room))", self.text)
        self.assertIn("for (int index : keyContainers(room))", self.text)
        # Enemy-held keys draw from the allowed room set, not fixed carrier lists.
        self.assertIn("for (int room : allowed) enemyRooms[ni++] = room;", self.text)
        # The ESL scan keeps every eligible room, not only the bonus pass rooms.
        self.assertIn("Route key placement may use any allowed room", self.text)
        self.assertIn("for (int room : BONUS_ROOMS)", self.text)
        # Use-room pins from the earlier PC 269 reading must stay removed.
        self.assertNotIn("allowed.add(0x203)", self.text)
        self.assertNotIn("allowed.add(0x11E)", self.text)


if __name__ == "__main__":
    unittest.main()
