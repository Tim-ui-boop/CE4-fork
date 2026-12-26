#!/usr/bin/env python3
"""Source and PC-package regression for the stage-1 door state model.

The Java fixtures in port/tests/DoorStateHarness.java exercise the runtime behaviour; this
check guards the PC evidence the model was built from and the facts that must stay in it:
the Return/ no-return socket table, reserved key doors staying linkable, and pool rooms
being allowed to stay untouched.
"""
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
APP = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
DOOR_STATE = APP / "DoorState.java"
DOOR_PARITY = APP / "DoorParity.java"
PC_ROOT = ROOT.parent / "Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData"

EXPECTED_PC_NO_RETURN = {
    (0x10B, 6), (0x10E, 4), (0x10E, 5), (0x214, 8), (0x215, 2), (0x217, 7),
    (0x21D, 12), (0x221, 0), (0x311, 14), (0x312, 0), (0x312, 1), (0x318, 1),
    (0x324, 2), (0x324, 3), (0x326, 0), (0x331, 2),
}
# Three of the 16 PC events are stale duplicate template triggers: PC events r21d:12,
# r221:0 and r326:0 share destinations with linkable events 24/27/7, whose US areas are
# 12/0/0. The other four have no US door socket. These nine are the US sockets.
EXPECTED_US_NO_RETURN = {
    (0x10B, 6), (0x10E, 4), (0x10E, 5), (0x214, 8), (0x215, 2), (0x217, 7),
    (0x312, 0), (0x312, 1), (0x331, 2),
}


def java_table(text, name):
    match = re.search(r"\b%s\s*=\s*\{(.*?)\n\s*\};" % re.escape(name), text, re.S)
    if not match:
        raise AssertionError("missing Java table " + name)
    return {(int(a, 16), int(b)) for a, b in re.findall(r"\{(0x[0-9A-Fa-f]+),\s*(\d+)\}", match.group(1))}


def pc_pool_and_returns():
    pool = {}
    for folder, recursive in (("RegularRooms", False), ("SingleDoorRooms", True),
                              ("SecondaryOnlyOneWayRooms", True),
                              ("TwoDoorOneWayRooms", True)):
        pattern = "**/r*_01[56].txt" if recursive else "r*_01[56].txt"
        for path in sorted((PC_ROOT / folder).glob(pattern)):
            room = int(re.match(r"r([0-9a-f]{3})_", path.name).group(1), 16)
            pool.setdefault(room, path)
    returns = set()
    for path in (PC_ROOT / "Return").glob("r*_*_return.txt"):
        m = re.match(r"r([0-9a-f]{3})_(\d+)_return\.txt", path.name)
        if m:
            returns.add((int(m.group(1), 16), int(m.group(2))))
    return pool, returns


def pc_pool_doors(path):
    text = path.read_text(errors="replace")
    events = {}
    for m in re.finditer(r"(?ms)^# Event (\d+)\s*$(.*?)(?=^# Event |\Z)", text):
        if "Door Way (Room Change)" in m.group(2):
            events[int(m.group(1))] = m.group(2)
    return events


class DoorStateSourceTest(unittest.TestCase):
    def setUp(self):
        self.state = DOOR_STATE.read_text()
        self.parity = DOOR_PARITY.read_text()

    def test_us_no_return_table(self):
        self.assertEqual(java_table(self.parity, "NO_RETURN"), EXPECTED_US_NO_RETURN)
        for room, area in EXPECTED_US_NO_RETURN:
            self.assertIn((room, area), EXPECTED_PC_NO_RETURN)

    def test_pc_no_return_evidence(self):
        if not PC_ROOT.exists():
            self.skipTest("PC Build B package not present")
        pool, returns = pc_pool_and_returns()
        self.assertEqual(len(pool), 80)
        missing = set()
        for room, path in sorted(pool.items()):
            for event in pc_pool_doors(path):
                if (room, event) not in returns:
                    missing.add((room, event))
        self.assertEqual(missing, EXPECTED_PC_NO_RETURN)
        # Linkable US sockets that share a destination with a stale PC duplicate event.
        for room, area in ((0x21D, 12), (0x221, 0), (0x326, 0)):
            self.assertNotIn((room, area), EXPECTED_US_NO_RETURN)

    def test_selector_contract_in_source(self):
        self.assertIn("List<Door> candidates = new ArrayList<>();", self.state)
        self.assertIn("if (door == exclude) continue;", self.state)
        self.assertIn("if (candidates.isEmpty()) return null;", self.state)
        self.assertIn("random.nextInt(candidates.size())", self.state)
        self.assertIn("room.oneWay && room.oneWayRecord", self.state)
        self.assertIn("if (restricted && (allowed == null || allowed.length == 0)) return null;",
                      self.state)

    def test_link_writer_and_bookkeeping(self):
        self.assertIn("createTwoWayLink", self.state)
        self.assertIn("static boolean pathLinkAllowed", self.state)
        self.assertIn("static boolean cleanupLinkAllowed", self.state)
        self.assertIn("static boolean drawSource", self.state)
        self.assertIn("DoorParity.noReturn(source.room, source.area)", self.state)
        self.assertIn("DoorParity.noReturn(destination.room, destination.area)", self.state)
        self.assertIn("DoorParity.returnBypass(destination.room, destination.area)", self.state)
        self.assertIn("markUsed", self.state)
        self.assertIn("markBlocked", self.state)
        self.assertIn("final List<Door> available", self.state)
        self.assertIn("final List<Door> used", self.state)
        self.assertIn("final List<Door> blocked", self.state)
        # The link primitive must not reject reserved key doors; only the draw helper does.
        link_section = self.state.split(
            "boolean createTwoWayLink(Door source, Door destination)", 1)[1]
        link_section = link_section.split("void markUsed", 1)[0]
        self.assertNotIn("KEY_LOCKED", link_section)
        source_body = self.parity.split("static boolean pcSource(int room, int area, boolean filtered)", 1)[1]
        source_body = source_body.split("\n  }", 1)[0]
        cleanup_body = self.parity.split(
            "static boolean pcCleanupSource(int room, int area, boolean filtered)", 1)[1]
        cleanup_body = cleanup_body.split("\n  }", 1)[0]
        self.assertIn("KEY_LOCKED", source_body)
        self.assertIn("IGNORED_SOURCE", cleanup_body)
        self.assertNotIn("KEY_LOCKED", cleanup_body)

    def test_pool_rooms_may_stay_untouched(self):
        self.assertIn("pool rooms may stay untouched", self.state)
        self.assertIn("changedDoors()", self.state)
        self.assertNotIn("every room must", self.state.lower())
        # Catalog construction must not mutate destinations or force every room into a deal.
        from_catalog = self.state.split("static DoorState fromCatalog()", 1)[1].split("static DoorState empty()", 1)[0]
        self.assertNotIn("createTwoWayLink", from_catalog)
        self.assertNotIn("markUsed", from_catalog)

    def test_dependency_cleanup_contract(self):
        self.assertIn("applyDependencyCleanup", self.state)
        self.assertIn("main.contains(dependency.requiredRoom)", self.state)
        self.assertIn("reserved.contains(dependency.requiredRoom)", self.state)
        self.assertIn("!main.contains(dependency.dependentRoom)", self.state)
        self.assertIn('identifier.split(":", -1)', self.state)
        self.assertIn("Integer.parseInt(parts[1].trim())", self.state)
        self.assertIn("result.malformedIdentifiers++", self.state)
        self.assertIn("room.available.clear();", self.state)
        self.assertIn("result.sparedReservedRooms++", self.state)
        self.assertIn("result.prunedRooms++", self.state)
        cleanup = self.state.split("CleanupResult applyDependencyCleanup", 1)[1]
        cleanup = cleanup.split("static final class MandatoryOptions", 1)[0]
        self.assertNotIn("blocked.add", cleanup)
        self.assertNotIn("used.add", cleanup)

    def test_mandatory_straight_paths_contract(self):
        self.assertIn("createMandatoryStraightPaths", self.state)
        for marker in ("directLinks", "abandonedNoStart", "abandonedNoAuxDoor",
                       "abandonedNoFinalDoor", "destinationsSkipped", "segmentLinks",
                       "stoppedForNoReservedDoors"):
            self.assertIn(marker, self.state)
        self.assertIn("Math.min(segmentRooms.size(), maxPathLength)", self.state)
        self.assertIn("branchLow + options.random.nextInt(branchHigh + 1 - branchLow)", self.state)
        self.assertIn("selectEligibleDoor(finalRoom, finalLinkDoor, true, options.random)", self.state)
        self.assertIn("createTwoWayLink(finalLinkDoor, destDoor)", self.state)
        self.assertIn("createTwoWayLink(previousDoor, auxDoor)", self.state)
        self.assertIn("createTwoWayLink(previousDoor, entryDoor)", self.state)

    def test_stage3_pc_tables(self):
        # PC 187 DooSwapper static constructor: _roomDependencies and GuaranteedEndRoomIds.
        dependencies = re.search(
            r"ROOM_DEPENDENCIES\s*=\s*\{(.*?)\n\s*\};", self.parity, re.S).group(1)
        self.assertEqual(
            {(int(a, 16), int(b, 16)) for a, b in
             re.findall(r"\{(0x[0-9A-Fa-f]+),\s*(0x[0-9A-Fa-f]+)\}", dependencies)},
            {(0x210, 0x201), (0x306, 0x303), (0x221, 0x220), (0x214, 0x217)})
        guaranteed = re.search(
            r"GUARANTEED_END_ROOMS\s*=\s*\{([^}]*)\}", self.parity).group(1)
        self.assertEqual({int(x, 16) for x in re.findall(r"0x[0-9A-Fa-f]+", guaranteed)},
                         {0x10D})
        # SecondaryShuffleRestrictions is a copy of RegularRoomRestrictions in Build B.
        self.assertEqual(len(re.findall(r"\{0x[0-9A-F]+,", java_table_source(self.parity, "REGULAR"))),
                         24)
        self.assertIn("static int[] regularAreas(int room)", self.parity)
        self.assertIn("static int singleArea(int room)", self.parity)
        self.assertIn("static boolean hasKeyLocked(int room)", self.parity)

    def test_stage3_shuffled_path_contract(self):
        self.assertIn("ShuffledResult createShuffledPath(ShuffledOptions options)", self.state)
        for marker in ("eligibleRoomCount", "targetPathLength", "protectedCriticalRooms",
                       "forcedAnchors", "selectedEndRoom", "mainPathLinks",
                       "destinationSkippedMissingDoor", "destinationSkippedNoDoor",
                       "anchorRecoveryLinks", "anchorRecoveryMissingDoor",
                       "failedNoAvailableDoor", "lastRemainingRoom", "quarantinedDependents",
                       "requiredLinks", "requiredSkippedNoDestination",
                       "failedRequiredSourceRoom", "failedFinalRoomDoor",
                       "failedEndRoomDoor", "quarantinedTerminusDoors",
                       "quarantinedHardcodedDoors"):
            self.assertIn(marker, self.state)
        for marker in (
                "int protect = Math.min(2, critical.size());",
                "if (target > 1)",
                "if (protectedSecondaryPathRooms.contains(0x201))",
                "endCandidates.add(0x11F);",
                "endCandidates.add(0x212);",
                "endCandidates.add(0x210);",
                "DoorParity.regularAreas(current.id)",
                "DoorParity.oneWaySourceAreas(current.id)",
                "availablePathRooms.remove(destIndex);",
                "availablePathRooms.remove(nextRoom);",
                "createTwoWayLink(sourceDoor, anchorDoor);",
                "createTwoWayLink(sourceDoor, destDoor);",
                "createTwoWayLink(finalDoor, endDoor);",
                "requiredRooms = pcOrderByRandom(requiredRooms, random);",
                "result.cleanup = applyDependencyCleanup(",
                "for (HardcodedPath hardcoded : options.hardcodedPaths)"):
            self.assertIn(marker, self.state)
        # In Build B the static HardcodedPaths map is empty and has no writer.
        self.assertIn("final List<HardcodedPath> hardcodedPaths = new ArrayList<>();",
                      self.state)
        # Source filtering follows the PC restriction dictionaries, not the older
        # pcSource/pcCleanupSource draw helpers.
        stage3 = self.state.split("ShuffledResult createShuffledPath", 1)[1]
        stage3 = stage3.split("static final class SecondaryOptions", 1)[0]
        self.assertNotIn("pcSource(", stage3)
        self.assertNotIn("pcCleanupSource(", stage3)
        # The closing-loop flag local 0x3d is initialised to zero and never written; the
        # established-map block is unreachable and the branch always picks a terminus.
        self.assertIn("closing-loop", self.state)
        self.assertIn("unreachable", self.state)

    def test_stage3_secondary_paths_contract(self):
        self.assertIn("SecondaryResult createSecondaryPaths(SecondaryOptions options)", self.state)
        for marker in ("reservedDoorPoolSize", "excludedBySecondaryPass", "excludedByOneWayPass",
                       "blockedDependentRooms", "branchBudget", "branchesAttempted",
                       "branchesCompleted", "exclusiveTerminusUsed",
                       "selectedExclusiveTerminus", "intermediateLinks",
                       "singleDoorBudget", "cleanupPriorityLinks",
                       "cleanupSingleDoorLinks", "cleanupPairLinks", "cleanupSelfLinks",
                       "MandatoryResult mandatory"):
            self.assertIn(marker, self.state)
        for marker in (
                "int maxSegment = options.mainPathLength <= 14 ? 4 : Integer.MAX_VALUE;",
                "blockAllDoors(dependent);",
                "if (r201 != null && r201.used.isEmpty()) guaranteedEndRoomIds.add(0x210);",
                "if (r220 != null && r220.used.isEmpty()) guaranteedEndRoomIds.add(0x221);",
                "int sourceTerminiMin = Math.min(availableSourceDoors.size(), termini.size());",
                "int deduction = options.enableAssignmentLeon ? 2 : 1;",
                "int branchBudget = Math.min(options.maxStraightPaths - deduction, sourceTerminiMin);",
                "if (branchIndex == 0 && hasExclusive) {",
                "if (termini.isEmpty() && !hasExclusive) break;",
                "singleAreaFor(terminusRoom.id)",
                "result.mandatory = createMandatoryStraightPaths(mandatory);",
                "if (!options.allowMoreLoops) singleDoorBudget /= 3;",
                "createTwoWayLink(door1, door2);",
                "if (cleanupPool.size() == 1) {",
                "createTwoWayLink(leftover, leftover);",
                "createTwoWayLink(previousDoor, entry);"):
            self.assertIn(marker, self.state)
        # The cleanup pool only looks at rooms with a used trigger in their trigger list.
        cleanup = self.state.split("List<Door> cleanupPool = new ArrayList<>();", 1)[1]
        cleanup = cleanup.split("if (exclusiveRoom != null && !exclusiveRoom.available.isEmpty())",
                                1)[0]
        self.assertIn("roomHasUsedTrigger(room)", cleanup)
        self.assertNotIn("pcDestination", cleanup)
        self.assertNotIn("DoorParity.pcCleanupSource", cleanup)


def java_table_source(text, name):
    match = re.search(r"\b%s\s*=\s*\{(.*?)\n\s*\};" % re.escape(name), text, re.S)
    if not match:
        raise AssertionError("missing Java table " + name)
    return match.group(1)


if __name__ == "__main__":
    unittest.main()
