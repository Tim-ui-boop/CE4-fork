#!/usr/bin/env python3
"""US area crosswalk regression for DoorParity and the CE4 filtered pool.

DoorParity tables are written in US GameCube door areas (DoorCatalog sockets). A row that
carries a PC event number instead of the US area silently breaks the PC route generator:
the 174 walk filters a room's source doors through OneWayRoomRestrictions, so the r21A row
listing event 14 (a duplicate PC return of r21a:1 -> r21b:0) made every walk entering r21a
dead-end after a handful of rooms. This test pins the crosswalk to the catalog sockets.

  python3 CE4-fork/port/tests/test_door_parity_areas.py
"""
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
APP = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
PARITY = APP / "DoorParity.java"
CATALOG = APP / "DoorCatalog.java"

# Listed US areas that are deliberately not catalog sockets:
# - r318 area 16: PC Regular area with no US socket (the room keeps its one socket r318:0)
# - r225 area 1 and r10B area 6: chapter-end script sources (DoorParity.TRANSITIONS rows)
# - r20D area 27: destination with no US socket (already documented in the table comment)
# - r40E: PC SingleDoorRooms room with no US catalog socket at all
KNOWN = {
    "REGULAR": {(0x318, 16)},
    "SINGLE": {(0x40E, 0)},
    "ONEWAY": {(0x225, 1), (0x10B, 6), (0x20D, 27), (0x324, 0), (0x324, 1)},
}


def table_block(text, name):
    match = re.search(r"\bstatic final int\[\]\[\] %s = \{(.*?)\n  \};" % name, text, re.S)
    if not match:
        raise AssertionError("missing table " + name)
    return match.group(1)


def table_rows(text, name):
    rows = []
    for line in table_block(text, name).splitlines():
        line = re.sub(r"//.*", "", line)
        for m in re.finditer(r"\{([^{}]*)\}", line):
            values = [int(v.strip(), 0) for v in m.group(1).split(",") if v.strip()]
            if values:
                rows.append(values)
    return rows


def catalog_areas(catalog):
    areas = {}
    for m in re.finditer(
            r"new Pair\((0x[0-9a-fA-F]+),\s*(0x[0-9a-fA-F]+),[^,]+,[^,]+,[^,]+,[^,]+,[^,]+,\s*"
            r"(0x[0-9a-fA-F]+),\s*(0x[0-9a-fA-F]+),", catalog):
        room_a, area_a = int(m.group(1), 16), int(m.group(2), 16)
        room_b, area_b = int(m.group(3), 16), int(m.group(4), 16)
        areas.setdefault(room_a, set()).add(area_a)
        areas.setdefault(room_b, set()).add(area_b)
    return areas


class DoorParityAreas(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.parity = PARITY.read_text()
        cls.areas = catalog_areas(CATALOG.read_text())
        assert len(cls.areas) == 103, len(cls.areas)

    def check_rows(self, table, split_oneway=False):
        unknown = []
        for row in table_rows(self.parity, table):
            room = row[0]
            listed = []
            oneway_source = False
            for value in row[1:]:
                if split_oneway and value == -1:
                    oneway_source = True
                    continue
                listed.append((value, oneway_source))
            sockets = self.areas.get(room)
            for area, _source in listed:
                if (room, area) in KNOWN[table]:
                    continue
                if sockets is None or area not in sockets:
                    unknown.append("r%03x:%d" % (room, area))
        self.assertEqual([], unknown, "%s areas missing from the US catalog: %s" % (table, unknown))

    def test_regular_areas_are_catalog_sockets(self):
        self.check_rows("REGULAR")

    def test_single_areas_are_catalog_sockets(self):
        self.check_rows("SINGLE")

    def test_oneway_areas_are_catalog_sockets(self):
        self.check_rows("ONEWAY", split_oneway=True)

    def test_r21a_source_is_us_area_1(self):
        rows = {row[0]: row for row in table_rows(self.parity, "ONEWAY")}
        row = rows[0x21A]
        dash = row.index(-1)
        self.assertEqual([0], row[1:dash])
        self.assertEqual([1], row[dash + 1:],
                         "On the US disc r21a leaves through r21a:1 -> r21b:0; PC lists event 14 "
                         "(a duplicate return of the same door)")

    def test_key_locked_and_held_sockets_exist(self):
        sockets = {(room, area) for room, areas in self.areas.items() for area in areas}
        for table in ("KEY_LOCKED", "IGNORED_SOURCE", "NO_RETURN"):
            for row in table_rows(self.parity, table):
                entry = (row[0], row[1])
                sockets.add(entry)
        self.assertIn((0x101, 25), sockets)
        for row in table_rows(self.parity, "KEY_LOCKED"):
            self.assertIn((row[0], row[1]), sockets, "KEY_LOCKED row %s" % row)

    def test_us_single_rows(self):
        pc_single = {row[0] for row in table_rows(self.parity, "SINGLE")}
        us_single = {row[0]: row[1] for row in table_rows(self.parity, "US_SINGLE")}
        for room, area in us_single.items():
            self.assertNotIn(room, pc_single, "US_SINGLE overlaps PC SingleDoorRooms r%03x" % room)
            self.assertIn(area, self.areas[room], "US_SINGLE area r%03x:%d" % (room, area))
        leaves = {room for room, areas in self.areas.items() if len(areas) == 1}
        uncovered = sorted(leaves - pc_single - set(us_single))
        self.assertEqual([0x332], uncovered,
                         "every catalog leaf needs a single-door row except the Sadler bypass "
                         "core r332, whose socket pair is held vanilla")
        for room in leaves - pc_single:
            area = min(self.areas[room])
            if room == 0x332:
                continue
            self.assertEqual(area, us_single[room],
                             "US_SINGLE row matches the room's only socket r%03x" % room)

    def test_us_single_count(self):
        self.assertEqual(12, len(table_rows(self.parity, "US_SINGLE")))

    def test_filtered_pool_drops_r112_r10e_single_rows(self):
        # PC's SingleDoorRestrictions rows for r112 and r10e do not describe the US room
        # (owner-confirmed 2026-12-26): r112 is an ordinary two-door corridor (r112:0 ->
        # r111:25 night village, r112:1 -> r118:3 church) and r10e has two real doorways
        # (quarry r10e:0 -> r109:3 / night r10e:1 -> r119:6 are one physical door, plus the
        # lake socket r10e:2 -> r10c:2). The filtered pool treats both as unlisted rooms with
        # every US socket usable and mirrors r10e:1 when r10e:0 moves.
        self.assertEqual(sorted(self.areas[0x112]), [0, 1])
        self.assertEqual(sorted(self.areas[0x10E]), [0, 1, 2])
        body = self.parity.split("static int filteredSingleArea(int room)", 1)[1]
        body = body.split("\n  }", 1)[0]
        self.assertIn("if (room == 0x112 || room == 0x10E) return -1;", body)
        listed = self.parity.split(
            "private static boolean listedFor(int room, boolean filtered)", 1)[1]
        listed = listed.split("\n  }", 1)[0]
        self.assertIn("if (filtered && (room == 0x112 || room == 0x10E)) return false;", listed)
        app = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
        state = (app / "DoorState.java").read_text()
        self.assertIn("room.singleDoor = DoorParity.filteredSingleArea(id) >= 0;", state)
        self.assertIn(
            "usSingles ? DoorParity.filteredSingleArea(room) : DoorParity.singleArea(room)", state)
        route = (app / "PcDoorRoute.java").read_text()
        self.assertIn("state.markBlocked(nightQuarry)", route)
        self.assertIn("deal.mirrors.add(new DoorShuffle.Mirror(", route)


if __name__ == "__main__":
    unittest.main()
