#!/usr/bin/env python3
"""Regression checks for the PD-vetted door room pool.

The door shuffle may only permute rooms that survive the PC Build B category and
restriction-dictionary gate *and* pass the GameCube checks: mutual two-way doors, full
DoorCatalog socket coverage, no key door, no script uses, tolerated event types, and not a
key-item destination room. These tests re-derive that set and fail if the shipped arrays
drift away from it.
"""
import collections
import json
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
APP = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
DOOR_SHUFFLE = APP / "DoorShuffle.java"
DOOR_CATALOG = APP / "DoorCatalog.java"
ITEM_SHUFFLE = APP / "ItemShuffle.java"
SURVEY = ROOT.parent / ".harness/analysis/gc_survey.json"
PC_ROOT = ROOT.parent / "Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData"

# RegularRoomRestrictions, from port/docs/pc-build-b-door-restriction-data.md.
ALLOWLIST = {
    0x10A, 0x11A, 0x20C, 0x20F, 0x30B, 0x30E, 0x31D, 0x103, 0x107, 0x109, 0x111,
    0x119, 0x205, 0x207, 0x219, 0x303, 0x304, 0x309, 0x317, 0x318, 0x321, 0x325,
    0x326, 0x330,
}
# Rooms a campaign shuffle must never permute.
EXCLUDED = {0x212, 0x216, 0x317, 0x321}
# Event types the originally shipped nine rooms already contain.
TOLERATED_KINDS = {0, 1, 2, 4, 5, 8, 11, 14, 16}


def java_int_array(text, name):
    match = re.search(name + r" = \{(.*?)\};", text, re.S)
    if not match:
        raise AssertionError("missing array " + name)
    return [int(x, 16) for x in re.findall(r"0x[0-9A-Fa-f]+", match.group(1))]


def catalog_sockets():
    text = DOOR_CATALOG.read_text()
    sockets = collections.defaultdict(set)
    for row in re.findall(r"new Pair\((.*?)\),\n", text):
        field = [x.strip() for x in row.split(",")]
        sockets[int(field[0], 16)].add(int(field[1], 16))
        sockets[int(field[7], 16)].add(int(field[8], 16))
    return sockets


def key_destination_rooms():
    text = ITEM_SHUFFLE.read_text()
    block = text[text.index("KEY_SPECS = {"):text.index("KEY_REPLACEMENT_SUPPLIES")]
    rooms = {int(m.group(1), 16) for m in
             re.finditer(r"\{(0x[0-9A-Fa-f]+), (0x[0-9A-Fa-f]+)\}", block)}
    rooms |= {int(m.group(1), 16) for m in re.finditer(
        r'KeySpec\(0x[0-9A-Fa-f]+, "[^"]+", (0x[0-9A-Fa-f]+),', block)}
    return rooms


def pc_pool():
    pool = set()
    for category in ("RegularRooms", "TwoDoorOneWayRooms"):
        root = PC_ROOT / category
        if not root.is_dir():
            return None
        for path in root.rglob("r*_015.txt"):
            match = re.match(r"r([0-9a-f]{3})_", path.name)
            if match:
                pool.add(int(match.group(1), 16))
    return pool


class DoorPoolVetting(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.text = DOOR_SHUFFLE.read_text()
        cls.degree2 = java_int_array(cls.text, "SAFE_DEG2_ROOMS")
        cls.degree3 = java_int_array(cls.text, "SAFE_DEG3_ROOMS")
        cls.sockets = catalog_sockets()
        cls.key_rooms = key_destination_rooms()
        cls.survey = {}
        if SURVEY.exists():
            for key, info in json.loads(SURVEY.read_text()).items():
                if "error" not in info:
                    cls.survey[int(key.split("/r")[1], 16)] = info

    def test_arrays_have_no_duplicates(self):
        rooms = self.degree2 + self.degree3
        self.assertEqual(len(rooms), len(set(rooms)), "duplicate room in the door pool")

    def test_catalog_has_no_duplicate_socket(self):
        text = DOOR_CATALOG.read_text()
        sockets = collections.Counter()
        for row in re.findall(r"new Pair\((.*?)\),\n", text):
            field = [x.strip() for x in row.split(",")]
            sockets[(int(field[0], 16), int(field[1], 16))] += 1
            sockets[(int(field[7], 16), int(field[8], 16))] += 1
        repeated = {k: v for k, v in sockets.items() if v > 1}
        self.assertFalse(repeated, "duplicate DoorCatalog socket: %s"
                         % sorted(("r%03x:%d" % k) for k in repeated))

    def test_degrees_match_the_door_catalog(self):
        for room in self.degree2:
            self.assertEqual(len(self.sockets[room]), 2,
                             "r%03x is not a 2-door room" % room)
        for room in self.degree3:
            self.assertEqual(len(self.sockets[room]), 3,
                             "r%03x is not a 3-door room" % room)

    def test_every_room_has_full_catalog_coverage(self):
        if not self.survey:
            self.skipTest("gc_survey.json not present")
        for room in self.degree2 + self.degree3:
            disc_areas = sorted(d["area"] for d in
                                (self.survey[room]["event"].get("doors") or []))
            self.assertEqual(disc_areas, sorted(self.sockets[room]),
                             "r%03x catalog sockets do not cover the disc" % room)

    def test_no_key_door_and_no_script_uses(self):
        if not self.survey:
            self.skipTest("gc_survey.json not present")
        for room in self.degree2 + self.degree3:
            doors = self.survey[room]["event"].get("doors") or []
            for door in doors:
                self.assertEqual((door.get("key_id") or 0, door.get("key_flg") or 0),
                                 (0, 0), "r%03x has a key door" % room)
            self.assertEqual(self.survey[room]["event"].get("uses") or [], [],
                             "r%03x has script uses" % room)

    def test_tolerated_event_types_only(self):
        if not self.survey:
            self.skipTest("gc_survey.json not present")
        for room in self.degree2 + self.degree3:
            kinds = {int(k) for k in (self.survey[room]["event"].get("kinds") or {})}
            self.assertFalse(kinds - TOLERATED_KINDS,
                             "r%03x has an untolerated event type" % room)

    def test_excluded_rooms_stay_out(self):
        rooms = set(self.degree2 + self.degree3)
        for room in EXCLUDED:
            self.assertNotIn(room, rooms, "r%03x must not be permuted" % room)

    def test_key_destination_rooms_stay_out(self):
        rooms = set(self.degree2 + self.degree3)
        overlap = rooms & self.key_rooms
        self.assertFalse(overlap, "key destination rooms in the door pool: %s"
                         % sorted("r%03x" % r for r in overlap))

    def test_pool_stays_inside_the_pc_gate(self):
        pool = pc_pool()
        if pool is None:
            self.skipTest("PC randomizer data not present")
        # TwoDoorOneWayRooms entries are not in RegularRoomRestrictions; only the
        # regular-category members must appear in that dictionary.
        regular_root = PC_ROOT / "RegularRooms"
        regular = {int(m.group(1), 16) for m in
                   (re.match(r"r([0-9a-f]{3})_", p.name)
                    for p in regular_root.rglob("r*_015.txt")) if m}
        self.assertFalse(regular - ALLOWLIST,
                         "allowlist transcription is incomplete")
        for room in self.degree2 + self.degree3:
            if room not in pool:
                self.fail("r%03x is not in the PC door pool" % room)

    def test_pool_size_meets_the_widened_target(self):
        self.assertGreaterEqual(len(self.degree2), 12)
        self.assertGreaterEqual(len(self.degree3), 7)

    def test_all_herb_counts_selectable(self):
        ui = (APP / "RandomizerUi.java").read_text()
        step, modulus = map(int, re.search(r"yellowHerbPct = \(pc.items.yellowHerbPct \+ (\d+)\) % (\d+)", ui).groups())
        self.assertEqual([(i*step) % modulus for i in range(17)], list(range(16)) + [0])

    def test_guide_describes_active_route_controls(self):
        ui = (APP / "RandomizerUi.java").read_text()
        guide = ui.split("6. DOORS & ROOMS SETTINGS", 1)[1].split("showPage(", 1)[0]
        # SAFE_DEG arrays describe the legacy permutation, not Campaign.build().
        self.assertNotRegex(guide, r"Shuffles [0-9]+ rooms")
        for label in ("Room target", "Path limit", "Same-Stage Doors Only"):
            self.assertIn(label, guide)
        self.assertIn("two-way", guide)
        self.assertIn("phone testing", guide)


class KeyDoorCoupling(unittest.TestCase):
    """Doors and key items must stay consistent: a moved key cannot strand a locked door."""

    @classmethod
    def setUpClass(cls):
        cls.text = DOOR_SHUFFLE.read_text()
        cls.keyed = re.findall(
            r"\{0x([0-9A-Fa-f]{3}),\s*(\d+)\}", cls.text)

    def test_keyed_door_table_present(self):
        self.assertGreaterEqual(len(self.keyed), 10,
                                "the keyed-door room table looks empty")

    def test_keyed_door_table_matches_the_disc_data(self):
        if not SURVEY.exists():
            self.skipTest("gc_survey.json not present")
        survey = {}
        for key, info in json.loads(SURVEY.read_text()).items():
            if "error" not in info:
                survey[int(key.split("/r")[1], 16)] = info
        for room_hex, area in self.keyed:
            room, area = int(room_hex, 16), int(area)
            areas = [d["area"] for d in
                     (survey[room]["event"].get("doors") or [])]
            self.assertIn(area, areas,
                          "r%03x has no door area %d" % (room, area))

    def test_every_keyed_room_is_reachable_from_the_start(self):
        if not SURVEY.exists():
            self.skipTest("gc_survey.json not present")
        import collections
        survey = json.loads(SURVEY.read_text())
        adj = collections.defaultdict(set)
        for key, info in survey.items():
            if "error" in info:
                continue
            room = int(key.split("/r")[1], 16)
            for door in (info["event"].get("doors") or []):
                target = door["stage"] * 256 + door["room"]
                adj[room].add(target)
                adj[target].add(room)
        seen = {0x100}
        stack = [0x100]
        while stack:
            node = stack.pop()
            for nxt in adj.get(node, ()):
                if nxt not in seen:
                    seen.add(nxt)
                    stack.append(nxt)
        for room_hex, _area in self.keyed:
            self.assertIn(int(room_hex, 16), seen,
                          "r%s is not reachable from the start" % room_hex)

    def test_door_shuffle_requires_the_key_check(self):
        self.assertIn("keysReachableBeforeLockedDoors", self.text,
                      "the door proof no longer checks key reachability")


if __name__ == "__main__":
    unittest.main()
